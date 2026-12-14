package com.skadiproject.outbreak;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Лимиты зомби (S3.8): не больше maxZombiesPerPlayer на игрока и
 * maxZombiesPerWorld на мир. Пока простой счётчик, без Безумия.
 *
 * <p>Точка блокировки — FinalizeSpawnEvent (натуральный спавн, спавнеры,
 * осады и т.д.): setSpawnCancelled(true) запрещает вход моба в мир и на
 * фазе генерации чанков (WorldGenRegion), и через builtinMobSpawnBlocker.
 * Замена из очереди (MobReplacementHandler) проверяет лимит перед спавном
 * сама: замена — не «новый» зомби, но при переполнении откладывается, а не
 * теряется.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class ZombieCapHandler {

    /** Лимит на игрока: текущее значение задаётся командой /outbreak cap. */
    /**
     * S30.7: командный лимит живёт только как отдельное значение; если он не
     * задан, действует конфиг. Раньше поле стартовало со значением 100 и
     * перекрывало конфиг, поэтому {@code /outbreak cap 10} при конфиге 1000
     * давал не 10, а 100 — «спавнится больше указанного», а {@code cap 100}
     * при конфиге 300 давал меньше.
     */
    static volatile int perPlayerCap = 0;

    /**
     * Кэш счётчика зомби в мире: полный обход всех сущностей на каждый
     * спавн слишком дорог. Кэш живёт один тик и обновляется в конце тика.
     */
    private static long lastCountTick = -1;
    private static ServerLevel lastCountLevel;
    private static int cachedWorldCount;
    private static final Set<Mob> joinsSinceCount = new HashSet<>();

    public static void setPerPlayerCap(int cap) {
        perPlayerCap = Math.max(0, cap);
    }

    public static int getPerPlayerCap() {
        return perPlayerCap;
    }

    /**
     * S28.2: сброс кэша подсчёта и лимита к значению конфига. Вызывается при
     * старте и остановке сервера: {@code perPlayerCap} — состояние прошлого
     * мира (его меняет {@code /outbreak cap}).
     */
    public static void resetForTests() {
        invalidateWorldCount();
        cachedWorldCount = 0;
        // 0 = «команда не задавала»: действует значение конфига
        perPlayerCap = 0;
    }

    /**
     * Число зомби в измерении (кэшируется на тик).
     */
    static int worldCount(ServerLevel level) {
        long tick = level.getGameTime();
        if (level != lastCountLevel || tick != lastCountTick) {
            lastCountLevel = level;
            lastCountTick = tick;
            cachedWorldCount = countInWorld(level);
        } else {
            for (Mob mob : joinsSinceCount) {
                if (level.getEntity(mob.getId()) == mob && !ModelGallery.isGallery(mob)) {
                    cachedWorldCount++;
                }
            }
        }
        joinsSinceCount.clear();
        return cachedWorldCount;
    }

    static void invalidateWorldCount() {
        lastCountLevel = null;
        lastCountTick = -1;
        joinsSinceCount.clear();
    }

    /**
     * Зомби мода, подлежащие лимиту (наш InfectedZombie и зомби-жители,
     * которые остаются в мире). Ванильные зомби к моменту проверки уже
     * заменены, но считаем и их на случай отключённой замены.
     */
    static boolean isCapped(EntityType<?> type) {
        return type == Outbreak.INFECTED_ZOMBIE.get()
                || type == EntityType.ZOMBIE
                || type == EntityType.ZOMBIE_VILLAGER
                || type == EntityType.DROWNED
                || type == EntityType.HUSK
                || type == EntityType.ZOMBIFIED_PIGLIN;
    }

    /**
     * Число зомби, приходящихся на игрока: зомби в радиусе 128 блоков
     * (дальше мобы от игрока не тикают и не представляют угрозы).
     */
    public static int countNearPlayer(ServerLevel level, net.minecraft.world.entity.player.Player player) {
        double radius = ZombieDensityController.COUNT_RADIUS;
        AABB area = new AABB(player.position(), player.position()).inflate(radius);
        return level.getEntitiesOfClass(Mob.class, area, mob -> isCapped(mob.getType())
                && !ModelGallery.isGallery(mob) && mob.distanceToSqr(player) <= radius * radius).size();
    }

    /**
     * Общее число зомби в измерении; с ограничивающей коробкой — только в ней.
     */
    public static int countInWorld(ServerLevel level) {
        return countInWorld(level, null);
    }

    public static int countInWorld(ServerLevel level, @org.jetbrains.annotations.Nullable net.minecraft.world.phys.AABB box) {
        int count = 0;
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof Mob mob && isCapped(mob.getType())
                    && !ModelGallery.isGallery(mob)
                    && (box == null || box.contains(mob.position()))) {
                count++;
            }
        }
        return count;
    }

    /**
     * true, когда хоть один лимит превышен для позиции этого моба.
     */
    static boolean capExceeded(ServerLevel level, Mob mob) {
        return capReached(level, mob.getX(), mob.getY(), mob.getZ(), mob.getType());
    }

    /**
     * true, когда хоть один лимит превышен для позиции. Вариант без сущности:
     * вызывается из EntityJoinLevelEvent до того, как моб вошёл в мир.
     */
    static boolean capReached(ServerLevel level, double x, double y, double z) {
        return capReached(level, x, y, z, null);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onZombieJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)
                || !isCapped(mob.getType())) {
            return;
        }
        var spawnType = mob.getSpawnType();
        if (usesSpawnLimits(level) && !event.loadedFromDisk() && spawnType != null && isCappedSpawnType(spawnType)
                && (capExceeded(level, mob) || ZombieDensityController.ordinaryTargetReached(level))) {
            event.setCanceled(true);
            logThrottled("Cap: rejected zombie {} ({}) at {}", mob.getType(), spawnType, mob.blockPosition());
            return;
        }
        if (level == lastCountLevel && level.getGameTime() == lastCountTick) {
            joinsSinceCount.add(mob);
        }
    }

    private static boolean usesSpawnLimits(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD && WaveState.get(level).getWave() >= 1;
    }

    private static boolean capReached(ServerLevel level, double x, double y, double z,
            @org.jetbrains.annotations.Nullable EntityType<?> type) {
        if (type != null && !isCapped(type)) {
            return false;
        }
        // 0 = без лимита (PLAN.md 5.2.2)
        int worldLimit = Config.MAX_ZOMBIES_PER_WORLD.get();
        if (worldLimit > 0 && worldCount(level) >= worldLimit) {
            return true;
        }
        int perPlayer = ZombieLimits.perPlayer();
        if (perPlayer <= 0) {
            return false;
        }
        double r2 = ZombieDensityController.COUNT_RADIUS * ZombieDensityController.COUNT_RADIUS;
        for (var player : level.players()) {
            double dx = player.getX() - x;
            double dy = player.getY() - y;
            double dz = player.getZ() - z;
            // Лимит игрока считается только для зомби рядом с ним
            if (dx * dx + dy * dy + dz * dz <= r2
                    && countNearPlayer(level, player) >= perPlayer) {
                return true;
            }
        }
        return false;
    }

    /**
     * S30.7 (вторая итерация): чистая проверка «лимит превышен» по готовым
     * числам. Вынесена, чтобы её проверяли тесты без глобального конфига и
     * без игрока в {@code level.players()} (мок-игрок туда не попадает).
     */
    static boolean exceeds(ServerLevel level, int worldCount, double x, double y, double z,
            @org.jetbrains.annotations.Nullable EntityType<?> type) {
        return exceeds(level, worldCount, 0, x, y, z, type);
    }

    /**
     * Чистая проверка «лимит превышен» с явным числом зомби у игрока — для
     * тестов: мок-игрок не попадает в {@code level.players()}, поэтому
     * подсчёт у игрока нужно передать снаружи.
     *
     * @param nearPlayerCount число зомби вокруг игрока (0 для проверки мира)
     */
    static boolean exceeds(ServerLevel level, int worldCount, int nearPlayerCount,
            double x, double y, double z,
            @org.jetbrains.annotations.Nullable EntityType<?> type) {
        if (type != null && !isCapped(type)) {
            return false;
        }
        // 0 = без лимита (PLAN.md 5.2.2)
        int worldLimit = Config.MAX_ZOMBIES_PER_WORLD.get();
        if (worldLimit > 0 && worldCount >= worldLimit) {
            return true;
        }
        int perPlayer = ZombieLimits.perPlayer();
        if (perPlayer <= 0) {
            return false;
        }
        return nearPlayerCount >= perPlayer;
    }

    /**
     * Источники спавна, подпадающие под лимит: натуральный спавн, спавнеры,
     * генерация чанков, патрули, осады и прочая «эпидемийная» масса.
     * Командные и игровые спавны (/summon, яйцо призыва, ведро) лимитом
     * не ограничиваются — иначе невозможно ничего заспавнить для проверки.
     */
    static boolean isCappedSpawnType(net.minecraft.world.entity.MobSpawnType type) {
        return switch (type) {
            case NATURAL, CHUNK_GENERATION, SPAWNER, STRUCTURE, PATROL, REINFORCEMENT,
                    EVENT, JOCKEY, BREEDING, TRIGGERED, DISPENSER -> true;
            default -> false; // COMMAND, SPAWN_EGG, BUCKET, MOB_SUMMONED, CONVERSION, TRIAL_SPAWNER
        };
    }

    /**
     * Натуральный спавн и спавнеры: при превышении лимита моб не входит в мир.
     *
     * <p>Так работает {@code /outbreak cap} и {@code maxZombiesPerPlayer}:
     * спавн ванильного монстра отменяется до того, как его увидит замена,
     * поэтому ни ванильный моб, ни лишний зомби в мир не попадают. Раньше
     * (S30.7, первая итерация) отмена была убрана целиком — тогда лимит
     * перестал работать совсем, и зомби спавнились без ограничений.
     */
    @SubscribeEvent
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // Только Верхний мир и только на волне 1+ (до начала волн мир живёт как ваниль)
        if (!usesSpawnLimits(level)) {
            return;
        }
        if (!(mob instanceof Enemy || mob instanceof ZombieVillager)) {
            return;
        }
        // Лимит не применяется к командным/яичным спавнам
        if (!isCappedSpawnType(event.getSpawnType())) {
            return;
        }
        if (capExceeded(level, mob)
                || (isCapped(mob.getType()) && ZombieDensityController.ordinaryTargetReached(level))) {
            event.setSpawnCancelled(true);
            // Лог не чаще раза в секунду: при эпидемии отмены идут потоком
            logThrottled("Cap: cancelled spawn of {} ({}) at ({}, {}, {})",
                    mob.getType(), event.getSpawnType(), mob.getX(), mob.getY(), mob.getZ());
        }
    }

    private static final long LOG_INTERVAL_TICKS = 20;
    private static long lastCapLogTick = -1;

    /**
     * DEBUG-лог с ограничением частоты: не чаще раза в LOG_INTERVAL_TICKS.
     */
    private static void logThrottled(String message, Object... args) {
        if (!Config.DEBUG.get()) {
            return;
        }
        MinecraftServer server = net.neoforged.neoforge.server.ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return;
        }
        long tick = server.overworld() != null ? server.overworld().getGameTime() : 0;
        if (tick != lastCapLogTick) {
            lastCapLogTick = tick;
            Outbreak.LOGGER.info("[Outbreak] " + message, args);
        }
    }

    /**
     * Лог неуспешных замен из-за лимита (для MobReplacementHandler).
     */
    public static void logDeferred(double x, double y, double z) {
        logThrottled("Cap: deferred replacement at ({}, {}, {})", x, y, z);
    }

    /**
     * Пересчёт кэша счётчика зомби раз в тик (вместо полного обхода
     * на каждый проверяемый спавн).
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel overworld = event.getServer().overworld();
        if (overworld != null) {
            invalidateWorldCount();
        }
    }
}
