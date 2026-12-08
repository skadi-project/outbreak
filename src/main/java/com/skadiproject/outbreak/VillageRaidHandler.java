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
import net.minecraft.tags.PoiTypeTags;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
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
 * ({@code home}) и колокол ({@code meeting}) через {@code PoiManager}.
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

    // ------------------------------------------------------------------
    // Поиск деревень (POI)
    // ------------------------------------------------------------------

    /**
     * Ближайшая деревня к точке: POI-точки категории {@code village}
     * (кровати/колокол) в радиусе {@code radius} от pos.
     *
     * @return центр деревни (первая найденная POI-точка) или null
     */
    public static BlockPos findNearestVillage(ServerLevel level, BlockPos pos, int radius) {
        var poiManager = level.getPoiManager();
        return poiManager.getInSquare(
                        holder -> holder.is(PoiTypeTags.VILLAGE), pos, radius,
                        net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY)
                .min((a, b) -> {
                    double da = a.getPos().distSqr(pos);
                    double db = b.getPos().distSqr(pos);
                    return Double.compare(da, db);
                })
                .map(r -> new BlockPos(r.getPos()))
                .orElse(null);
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
     * деревни с игроком рядом начинается рейд (один на ночь на деревню).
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

        long night = nightKey(level);
        if (lastRaidNight == night) return; // рейд этой ночи уже был
        lastRaidNight = night;

        int size = raidSizeFor(wave);
        // S30.3: 0 = без лимита
        int worldBudget = ZombieLimits.remainingInWorld(level);
        if (worldBudget <= 0) return;
        size = ZombieLimits.boundedBy(size, worldBudget);

        Random random = new Random();
        boolean anyRaid = false;
        int raided = 0;
        for (ServerPlayer player : level.players()) {
            BlockPos village = findNearestVillage(level, player.blockPosition(), playerVillageRadius());
            if (village == null) continue;
            // S30.7: рейд уважает и лимит игрока из /outbreak cap
            int forPlayer = ZombieLimits.remainingForPlayer(level, player);
            int raidSize = ZombieLimits.boundedBy(size,
                    Math.min(worldBudget - raided, forPlayer));
            if (raidSize <= 0) continue;
            spawnRaid(level, village, raidSize, wave, random);
            raided += raidSize;
            anyRaid = true;
            announce(player, village);
            infectUnprotectedVillagers(level, village);
        }
        if (anyRaid) {
            Outbreak.LOGGER.info("[Outbreak] Village raids executed (night {}, wave {})", night, wave);
        }
    }

    /**
     * Кольцо зомби вокруг деревни на поверхности, цель — ближайший игрок
     * или житель. Образец — NightCrowdHandler/SupplyDropHandler.
     */
    private static int spawnRaid(ServerLevel level, BlockPos village, int count, int wave, Random random) {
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
            // Цель: ближайший игрок или житель деревни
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
     * discard + ZombieVillager (механика S3.4 в MobReplacementHandler
     * работает на EntityJoinLevelEvent — здесь прямое превращение).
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
    }
}
