package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/**
 * Ночные рейды на деревни (S10.1, PLAN.md раздел 9: «на деревни с игроком
 * рядом идёт ночной рейд зомби»): если волна >= 1 и рядом с деревней есть
 * игрок, ночью на неё идёт рейд — зомби спавнятся по кольцу вокруг деревни
 * и атакуют. Жители, не защищённые игроком (не рядом с игроком), заражаются
 * (превращаются в зомби-жителей через механику S3.4).
 *
 * <p>Деревня определяется по POI (points of interest): кровати
 * ({@code home}), колокол ({@code meeting}) и рабочие блоки через
 * {@code PoiManager}, но только там, где рядом есть живые жители
 * (S59.1: безлюдная база с кроватями и колоколом целью не считается).
 * Рейд — одна ночь на волну (защита от повторов флагом ночи).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class VillageRaidHandler {

    private VillageRaidHandler() {
    }

    /** Ночь последнего рейда (один рейд на ночь). */
    private static long lastRaidNight = -1;

    /** Проверка ночи не каждый тик (правило 6). */
    private static long lastCheckTick = -1;

    // ------------------------------------------------------------------
    // Гейты (тестируемые)
    // ------------------------------------------------------------------

    /** Волна, с которой возможны рейды (конфиг). */
    public static int raidStartWave() {
        return Config.VILLAGE_RAID_START_WAVE.get();
    }

    /** Радиус обнаружения деревни от игрока (конфиг). */
    public static int playerVillageRadius() {
        return Config.VILLAGE_RAID_PLAYER_RADIUS.get();
    }

    /** Радиус защиты жителей игроком (конфиг). */
    public static int protectRadius() {
        return Config.VILLAGE_RAID_PROTECT_RADIUS.get();
    }

    /** Число зомби рейда: base + perWave * (волна - 1), не больше бюджета. */
    public static int raidSizeFor(int wave) {
        int size = Config.VILLAGE_RAID_BASE.get()
                + Math.max(0, wave - raidStartWave()) * Config.VILLAGE_RAID_PER_WAVE.get();
        // S30.3: предел формулы убран; 0 в конфиге = без ограничения
        return Math.max(1, ZombieLimits.boundedBy(size, ZombieLimits.perWorldBudget()));
    }

    /** Ночь ли сейчас (как у ночной толпы). */
    public static boolean isNight(ServerLevel level) {
        long time = level.getDayTime() % 24000L;
        return time >= 13000L && time < 22500L;
    }

    /** Ключ ночи: день, чьей ночью идёт рейд. */
    public static long nightKey(ServerLevel level) {
        return level.getDayTime() / 24000L;
    }

    /** Рейды включены (конфиг). */
    public static boolean raidsEnabled() {
        return Config.VILLAGE_RAIDS_ENABLED.get();
    }

    /** Пропускать модовый рейд у деревни с активным ванильным рейдом разбойников (S72.1, конфиг). */
    public static boolean villageRaidSkipDuringVanillaRaid() {
        return Config.VILLAGE_RAID_SKIP_DURING_VANILLA_RAID.get();
    }

    /** Анонсировать рейд титулом/звуком/чатом (S72.1, конфиг; по умолчанию — сюжетная замашка включена). */
    public static boolean villageRaidAnnounce() {
        return Config.VILLAGE_RAID_ANNOUNCE.get();
    }

    /** Требовать игрока рядом с деревней для начала рейда (S72.1, конфиг; по умолчанию старое поведение). */
    public static boolean villageRaidRequirePlayerNear() {
        return Config.VILLAGE_RAID_REQUIRE_PLAYER_NEAR.get();
    }

    /** Активен ли ванильный рейд разбойников у позиции (S72.1): рейдер-участник
     *  текущего рейда в радиусе деревни. Без Raids-итератора (API 1.21.1
     *  не даёт публичного обхода рейдов) — по сущности в радиусе (частота
     *  уже ограничена гейтом раз в секунду, радиус 128 — правило 6). */
    public static boolean vanillaRaidActiveAt(ServerLevel level, BlockPos pos) {
        var box = AABB.ofSize(new net.minecraft.world.phys.Vec3(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5),
                128.0, 64.0, 128.0);
        for (Raider raider : level.getEntitiesOfClass(Raider.class, box, r -> true)) {
            if (raider.getCurrentRaid() != null) {
                return true;
            }
        }
        return false;
    }

    // S73.1: шлем зомби пути заражённой деревни (предмет/шанс из конфига)
    public static boolean villageInfectedHelmetEnabled() {
        return Config.VILLAGE_INFECTED_HELMET_ENABLED.get();
    }

    public static double villageInfectedHelmetChance() {
        return Config.VILLAGE_INFECTED_HELMET_CHANCE.get();
    }

    public static ItemStack villageInfectedHelmetStack() {
        return Config.villageInfectedHelmetItem();
    }

    // ------------------------------------------------------------------
    // Поиск деревень (POI)
    // ------------------------------------------------------------------

    /**
     * Ближайшая деревня к точке: POI-точки категории {@code village}
     * (кровати/колокол/рабочие блоки) в радиусе {@code radius} от pos,
     * у которых рядом есть живые жители.
     *
     * <p>S59.1 (PLANv1_4_2 раздел 4): одни лишь блоки интереса не
     * доказательство присутствия жителей — безлюдная база игрока с
     * кроватями, рабочими блоками и колоколом не цель рейда. Кандидаты
     * просматриваются от ближайшего, не больше
     * {@code villageRaidMaxCandidates} (правило 6: поиск ограничен).
     *
     * @return центр деревни (первая POI-точка с жителями рядом) или null
     */
    public static BlockPos findNearestVillage(ServerLevel level, BlockPos pos, int radius) {
        return findNearestVillage(level, pos, radius, true);
    }

    /**
     * То же, что {@link #findNearestVillage(ServerLevel, BlockPos, int)}, но
     * с возможностью выключить проверку живых жителей:
     * {@code requireVillagers=false} — старый вид «только POI» (нужен в
     * тестах, чтобы показать, что база видна как POI, но не выбирается).
     */
    public static BlockPos findNearestVillage(ServerLevel level, BlockPos pos, int radius,
            boolean requireVillagers) {
        var poiManager = level.getPoiManager();
        var candidates = poiManager.getInSquare(
                        holder -> holder.is(PoiTypeTags.VILLAGE), pos, radius,
                        net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY)
                .map(r -> new BlockPos(r.getPos()))
                .sorted((a, b) -> Double.compare(a.distSqr(pos), b.distSqr(pos)))
                .limit(Math.max(1, Config.VILLAGE_RAID_MAX_CANDIDATES.get()))
                .toList();
        for (BlockPos candidate : candidates) {
            if (!requireVillagers || hasLivingVillagersNearby(level, candidate)) {
                return candidate;
            }
        }
        return null;
    }

    /**
     * Живые жители рядом (S59.1): хотя бы один {@code Villager} в радиусе
     * {@code villageRaidVillagerRadius} от точки. Зомби-житель
     * ({@code ZombieVillager}) живым жителем не считается.
     */
    public static boolean hasLivingVillagersNearby(ServerLevel level, BlockPos pos) {
        int r = Config.VILLAGE_RAID_VILLAGER_RADIUS.get();
        return !level.getEntitiesOfClass(Villager.class,
                AABB.ofSize(new net.minecraft.world.phys.Vec3(
                        pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5),
                        r * 2.0, r * 2.0, r * 2.0)).isEmpty();
    }

    /**
     * Есть ли рядом с деревней игрок (в радиусе обнаружения).
     */
    public static boolean playerNearVillage(ServerLevel level, BlockPos village, int radius) {
        for (Player p : level.players()) {
            if (p.blockPosition().distSqr(village) <= (long) radius * radius) {
                return true;
            }
        }
        return false;
    }

    /**
     * Житель защищён игроком: игрок в радиусе защиты от жителя.
     */
    public static boolean villagerProtected(Villager villager, ServerLevel level) {
        int r = protectRadius();
        for (Player p : level.players()) {
            if (p.blockPosition().distSqr(villager.blockPosition()) <= (long) r * r) {
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Ночной тик: рейды
    // ------------------------------------------------------------------

    /**
     * Тик сервера: раз в секунду, ночью, волна от пороговой — для каждой
     * деревни с игроком рядом начинается рейд (один на ночь на деревню,
     * S72.1: флаг ночи по деревне, а не глобальный; при активном ванильном
     * рейде разбойников у деревни модовый рейд не стартует; анонс по
     * villageRaidAnnounce, игрок рядом по villageRaidRequirePlayerNear).
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null) return;
        if (!raidsEnabled()) return;
        long now = level.getGameTime();
        if (lastCheckTick > 0 && now - lastCheckTick < 20L) return;
        lastCheckTick = now;

        if (!isNight(level)) return;
        int wave = WaveState.get(level).getWave();
        if (wave < raidStartWave()) return;

        int size = raidSizeFor(wave);
        // S30.3: 0 = без лимита
        int worldBudget = ZombieLimits.remainingInWorld(level);
        if (worldBudget <= 0) return;

        int searchRadius = villageRaidRequirePlayerNear() ? playerVillageRadius() : Math.max(playerVillageRadius(), 512);
        Random random = new Random();
        boolean anyRaid = false;
        int raided = 0;
        // Деревни-кандидаты: уникальные по ключу (один рейд за ночь на деревню)
        Map<String, BlockPos> villages = new LinkedHashMap<>();
        for (ServerPlayer player : level.players()) {
            BlockPos village = findNearestVillage(level, player.blockPosition(), searchRadius);
            if (village == null) continue;
            villages.putIfAbsent(villageClusterKey(village), village);
        }
        if (villages.isEmpty()) return;
        for (var entry : villages.entrySet()) {
            String key = entry.getKey();
            BlockPos village = entry.getValue();
            long night = nightKey(level);
            if (lastRaidNightByVillage.getOrDefault(key, -1L) == night) continue; // рейд этой ночи в этой деревне уже был
            if (villageRaidSkipDuringVanillaRaid() && vanillaRaidActiveAt(level, village)) {
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.info("[Outbreak] Village raid skipped (vanilla raid active) at {}", village.toShortString());
                }
                continue; // ванильный рейд разбойников не трогаем: модовый рейд не стартует поверх него
            }
            // S30.7: рейд уважает и лимит игрока из /outbreak cap
            int forPlayer = ZombieLimits.remainingForPlayer(level, nearestPlayerTo(level, village));
            int raidSize = ZombieLimits.boundedBy(size, Math.max(0, Math.min(worldBudget - raided, forPlayer)));
            if (raidSize <= 0) continue;
            int spawned = spawnRaid(level, village, raidSize, wave, random);
            if (spawned <= 0) continue;
            lastRaidNightByVillage.put(key, night);
            raided += spawned;
            anyRaid = true;
            if (villageRaidAnnounce()) {
                announce(nearestPlayerTo(level, village), village);
            }
            infectUnprotectedVillagers(level, village);
        }
        if (anyRaid) {
            Outbreak.LOGGER.info("[Outbreak] Village raids executed (night {}, wave {})", nightKey(level), wave);
        }
    }

    /** S72.1/S76.2-fix: ключ ДЕРЕВНИ — не отдельной POI-точки, а POI-кластера (сетка 64).
        POI одной деревни (кровать/колокол/рабочий блок разбросаны до ~48-56 блоков) дают один ключ:
        одна деревня за ночь — один рейд (debug.txt: 4 POI одного села → 4 рейда за ночь 0).
        Разные деревни — разные ключи (редкая большая деревня на границе 64-сетки может дать второй
        кластер — крайний случай принят как допущение; журнал «Решения и допущения»). Y не учитывается. */
    static String villageClusterKey(BlockPos pos) {
        long x = pos.getX(), z = pos.getZ();
        long cx = x >= 0 ? x / 64 : (x - 63) / 64;
        long cz = z >= 0 ? z / 64 : (z - 63) / 64;
        return cx + "," + cz;
    }

    /** Ближайший игрок к точке (якорь рейда/анонса; null при пустом списке — рейд не начинается). */
    private static ServerPlayer nearestPlayerTo(ServerLevel level, BlockPos pos) {
        ServerPlayer best = null;
        double bestDist = Double.MAX_VALUE;
        for (ServerPlayer p : level.players()) {
            double d = p.blockPosition().distSqr(pos);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    /** Ночь последнего рейда по ключу деревни (S72.1: один рейд за ночь на деревню). */
    private static final Map<String, Long> lastRaidNightByVillage = new HashMap<>();

    /**
     * Кольцо зомби вокруг деревни на поверхности, цель — ближайший игрок
     * или житель. Образец — NightCrowdHandler/SupplyDropHandler.
     *
     * <p>Видна GameTest-проверкам S59.2: ночной тик вызывает именно эту
     * функцию, тест прогоняет её же на выбранной цели (путь выбора цели
     * тест не обходит).
     */
    static int spawnRaid(ServerLevel level, BlockPos village, int count, int wave, Random random) {
        if (villageRaidSkipDuringVanillaRaid() && vanillaRaidActiveAt(level, village)) {
            return 0; // S72.1: деревня с активным ванильным рейдом — модовый рейд не стартует
        }
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / Math.max(1, count) + random.nextDouble() * 0.3;
            double radius = 18.0 + random.nextDouble() * 14.0;
            double x = village.getX() + 0.5 + Math.cos(angle) * radius;
            double z = village.getZ() + 0.5 + Math.sin(angle) * radius;
            int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) Math.floor(x), (int) Math.floor(z));
            var zombie = new InfectedZombie(level);
            zombie.moveTo(x, y, z, 0.0F, 0.0F);
            zombie.setOrigin(MobOrigins.ZOMBIE);
            zombie.setVariantId(ZombieVariants.BASE_ID);
            ZombieSkillManager.applySkills(zombie, wave);
            // S73.1: зомби ночного рейда на деревню — шлем от солнца (шанс/предмет из конфига)
            if (villageInfectedHelmetEnabled() && random.nextDouble() < villageInfectedHelmetChance()
                    && !villageInfectedHelmetStack().isEmpty()) {
                zombie.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, villageInfectedHelmetStack());
            }
            var target = nearestVillagerOrPlayer(level, village);
            if (target != null) {
                zombie.setTarget(target);
            }
            level.addFreshEntity(zombie);
            spawned++;
        }
        return spawned;
    }

    /**
     * Ближайшая живая цель для зомби рейда: игрок или житель.
     */
    private static net.minecraft.world.entity.LivingEntity nearestVillagerOrPlayer(ServerLevel level, BlockPos village) {
        net.minecraft.world.entity.LivingEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (Player p : level.players()) {
            double d = p.blockPosition().distSqr(village);
            if (d < bestDist) {
                bestDist = d;
                best = p;
            }
        }
        for (Villager v : level.getEntitiesOfClass(Villager.class,
                AABB.ofSize(new net.minecraft.world.phys.Vec3(village.getX(), village.getY(), village.getZ()),
                        playerVillageRadius() * 2.0, 64.0, playerVillageRadius() * 2.0))) {
            double d = v.blockPosition().distSqr(village);
            if (d < bestDist) {
                bestDist = d;
                best = v;
            }
        }
        return best;
    }

    /**
     * Заражение незащищённых жителей деревни (PLAN: «жители, которых не
     * защитили, заражаются»): житель превращается в зомби-жителя через
     * отложенную замену в MobReplacementHandler.
     */
    private static void infectUnprotectedVillagers(ServerLevel level, BlockPos village) {
        int radius = playerVillageRadius();
        var villagers = level.getEntitiesOfClass(Villager.class,
                AABB.ofSize(new net.minecraft.world.phys.Vec3(village.getX(), village.getY(), village.getZ()),
                        radius * 2.0, 64.0, radius * 2.0));
        for (Villager v : villagers) {
            if (villagerProtected(v, level)) continue;
            convertToZombieVillager(level, v);
        }
    }

    /**
     * Прямое превращение жителя в зомби-жителя с сохранением профессии
     * (через очередь замен MobReplacementHandler — тот же механизм, что
     * и при обычной замене мобов S3.4).
     */
    private static void convertToZombieVillager(ServerLevel level, Villager villager) {
        MobReplacementHandler.forceInfect(villager, level);
    }

    private static void announce(ServerPlayer player, BlockPos village) {
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(
                10, 70, 20));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                Component.translatable("event.outbreak.village_raid.subtitle")));
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(
                Component.translatable("event.outbreak.village_raid.title")));
        OutbreakSounds.playForPlayer(OutbreakSounds.VILLAGE_RAID, player,
                SoundSource.HOSTILE, 64.0F, 0.7F);
        player.sendSystemMessage(Component.literal(
                "§4[Outbreak]§c Рейд на деревню! Координаты: §e"
                        + village.getX() + ", " + village.getY() + ", " + village.getZ()
                        + "§c. Жители рядом с тобой защищены."));
    }

    // ------------------------------------------------------------------
    // Тесты
    // ------------------------------------------------------------------

    /** Сброс (GameTest). */
    public static void resetForTests() {
        lastRaidNight = -1;
        lastCheckTick = -1;
        lastRaidNightByVillage.clear();
    }

    /** Последняя ночь рейда, записанная для деревни (GameTest/отладка; null при отсутствии). */
    public static Long lastRaidNightForTests(String villageKey) {
        return lastRaidNightByVillage.get(villageKey);
    }
}
