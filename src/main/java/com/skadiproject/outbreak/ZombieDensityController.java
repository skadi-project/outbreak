package com.skadiproject.outbreak;

import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * S30.4: контроллер плотности зомби ({@code PLAN.md} 1.2.1, 5.3.2–5.3.3).
 *
 * <p>Одна цель на Верхний мир учитывает волну, прожитые дни и число игроков.
 * Пополнение распределяется между игроками и ограничено размером пачки, cap и TPS.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class ZombieDensityController {

    /** Насколько часто опрашиваем плотность (раз в секунду — правило 6). */
    private static final int CHECK_INTERVAL_TICKS = 20;
    /** Радиус, в котором считаем зомби вокруг игрока (как лимит на игрока). */
    public static final double COUNT_RADIUS = 128.0;
    /** Внутренний радиус, ближе которого не спавним (чтобы не падали на голову). */
    private static final double MIN_SPAWN_RADIUS = 12.0;
    /** Внешний радиус кольца спавна. */
    private static final double MAX_SPAWN_RADIUS = 40.0;
    /** Сколько попыток найти место на одного зомби. */
    private static final int PLACEMENT_ATTEMPTS = 6;

    private static long lastCheckTick = -1;
    private static int nextPlayerIndex;
    /** Мягкая пауза активна (TPS ниже порога). */
    private static boolean throttled = false;
    /** Последний измеренный TPS (для тестов и /outbreak cap). */
    private static double lastTps = 20.0;

    private ZombieDensityController() {
    }

    static int nighttimeTarget(int wave, int day, int playerCount, int base, int perWave) {
        if (wave <= 0 || playerCount <= 0) {
            return 0;
        }
        int elapsedDays = Math.max(0, day) % WaveState.DAYS_PER_WAVE;
        long perPlayer = base + (wave - 1L) * perWave
                + (long) elapsedDays * perWave / WaveState.DAYS_PER_WAVE;
        return (int) Math.min(Integer.MAX_VALUE, Math.min(Integer.MAX_VALUE, perPlayer) * playerCount);
    }

    static int nighttimeTarget(int wave, int day, int playerCount) {
        return nighttimeTarget(wave, day, playerCount, Config.DENSITY_WAVE_START.get(),
                Config.DENSITY_WAVE_INCREMENT.get());
    }

    static int targetForTime(ServerLevel level, int wave, int day, int playerCount) {
        int nightTarget = nighttimeTarget(wave, day, playerCount);
        return NightCrowdHandler.isNight(level)
                ? nightTarget
                : daytimeTarget(nightTarget, Config.DENSITY_DAY_MULTIPLIER.get());
    }

    static List<ServerPlayer> participants(ServerLevel level) {
        return level.players().stream().filter(ZombieDensityController::participates).toList();
    }

    private static boolean participates(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator();
    }

    static boolean ordinaryTargetReached(ServerLevel level) {
        if (level.dimension() != Level.OVERWORLD || level.players().isEmpty()) {
            return false;
        }
        WaveState state = WaveState.get(level);
        if (state.getWave() < 1) {
            return false;
        }
        int count = 0;
        for (ServerPlayer player : level.players()) {
            if (participates(player)) {
                count++;
            }
        }
        return count > 0 && ZombieCapHandler.worldCount(level)
                >= targetForTime(level, state.getWave(), state.getDay(), count);
    }

    static int daytimeTarget(int nightTarget, double multiplier) {
        return (int) Math.ceil(nightTarget * multiplier);
    }

    /** Мягкая пауза: рост остановлен из-за низкого TPS. */
    public static boolean isThrottled() {
        return throttled;
    }

    /** Разрешён ли рост зомби сейчас (пауза снята и режим не запрещает). */
    public static boolean growthAllowed() {
        return !throttled;
    }

    /** Последний измеренный TPS (для тестов). */
    public static double lastTps() {
        return lastTps;
    }

    /** Сброс состояния (старт/остановка сервера, тесты). */
    public static void resetForTests() {
        lastCheckTick = -1;
        nextPlayerIndex = 0;
        throttled = false;
        lastTps = 20.0;
    }

    /**
     * Обновляет состояние паузы по TPS. Порог включения — {@code throttleMinTps},
     * выхода — {@code throttleResumeTps} (гистерезис, чтобы не дёргалось).
     */
    public static void updateThrottle(double tps) {
        lastTps = tps;
        if (!Config.THROTTLE_ENABLED.get()) {
            throttled = false;
            return;
        }
        if (throttled) {
            if (tps >= Config.THROTTLE_RESUME_TPS.get()) {
                throttled = false;
            }
        } else if (tps < Config.THROTTLE_MIN_TPS.get()) {
            throttled = true;
        }
    }

    /** TPS из среднего времени тика: {@code min(20, 1000 / mspt)}. */
    public static double currentTps(net.minecraft.server.MinecraftServer server) {
        double mspt = server.getAverageTickTimeNanos() / 1_000_000.0;
        return mspt <= 0.0 ? 20.0 : Math.min(20.0, 1000.0 / mspt);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (level == null) {
            return;
        }
        long tick = level.getGameTime();
        if (tick - lastCheckTick < CHECK_INTERVAL_TICKS) {
            return;
        }
        lastCheckTick = tick;

        // S31.4: сбой контроллера не должен ронять сервер. Ошибка логируется
        // один раз на тип (WarnOnce), дальше контроллер молча пропускает тики.
        try {
            tickDensity(level, event.getServer());
        } catch (Exception e) {
            if (WarnOnce.first("density-controller:" + e.getClass().getName())) {
                Outbreak.LOGGER.error("[Outbreak] Density controller failed, growth skipped: {}", e.toString());
            }
        }
    }

    /** Один проход контроллера: пауза, цель, доспавн по бюджету. */
    private static void tickDensity(ServerLevel level, net.minecraft.server.MinecraftServer server) {
        updateThrottle(currentTps(server));
        if (!growthAllowed()) {
            return;
        }

        WaveState waveState = WaveState.get(level);
        int wave = waveState.getWave();
        if (wave <= 0) {
            return;
        }
        List<ServerPlayer> players = participants(level);
        int target = targetForTime(level, wave, waveState.getDay(), players.size());
        if (target <= 0) {
            return;
        }
        int present = ZombieCapHandler.worldCount(level);
        int budget = spawnBudget(target, present, Config.SPAWN_BATCH_MAX_PER_TICK.get(), ZombieLimits.perWorldBudget());
        int first = nextPlayerIndex % players.size();
        nextPlayerIndex = (first + 1) % players.size();
        replenish(level, players, wave, target, present, budget, first);
    }

    static void replenish(ServerLevel level, List<? extends net.minecraft.world.entity.player.Player> players,
            int wave, int target, int present, int budget, int first) {
        for (int offset = 0; offset < players.size() && budget > 0; offset++) {
            var player = players.get((first + offset) % players.size());
            int allowance = ZombieLimits.boundedBy(budget, ZombieLimits.remainingForPlayer(level, player));
            int spawned = spawnBatch(level, player, wave, allowance);
            if (spawned > 0 && Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Density: {} -> {} (+{}) in world, near {} (wave {}, target {})",
                        present, present + spawned, spawned, player.getName().getString(), wave, target);
            }
            present += spawned;
            budget -= spawned;
        }
    }

    static int spawnBudget(int target, int present, int batch, int worldLimit) {
        return Math.min(batch, Math.max(0, Math.min(target, worldLimit) - present));
    }

    /**
     * Доспавнить зомби вокруг игрока до цели. Возвращает остаток бюджета.
     * Отдельный метод — тесты вызывают его напрямую, без тика сервера.
     */
    public static int topUpFor(ServerLevel level, net.minecraft.world.entity.player.Player player, int wave, int target, int budget) {
        if (level.dimension() != Level.OVERWORLD) {
            return budget;
        }
        int have = countModZombiesNear(level, player);
        int missing = target - have;
        if (missing <= 0) {
            return budget;
        }
        // S30.7: не выходим за лимит игрока. target может быть больше лимита
        // (например, тест передал цель 200 при лимите 6) — берём минимум.
        int forPlayer = ZombieLimits.remainingForPlayer(level, player);
        int total = ZombieLimits.boundedBy(Math.min(missing, budget),
                Math.min(forPlayer, ZombieLimits.remainingInWorld(level)));
        return budget - spawnBatch(level, player, wave, total);
    }

    private static int spawnBatch(ServerLevel level, net.minecraft.world.entity.player.Player player, int wave, int total) {
        int spawned = 0;
        for (int i = 0; i < total; i++) {
            if (!spawnOne(level, player, wave)) {
                break;
            }
            spawned++;
        }
        return spawned;
    }

    /** Один зомби мода на допустимой позиции вокруг игрока (S67.1: высота игрока приоритетна). */
    private static boolean spawnOne(ServerLevel level, net.minecraft.world.entity.player.Player player, int wave) {
        RandomSource random = level.random;
        int playerY = player.getBlockY();
        record Candidate(double x, int y, double z) {}
        java.util.List<Candidate> valid = new java.util.ArrayList<>();
        for (int attempt = 0; attempt < PLACEMENT_ATTEMPTS; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2;
            double radius = MIN_SPAWN_RADIUS
                    + random.nextDouble() * (MAX_SPAWN_RADIUS - MIN_SPAWN_RADIUS);
            double x = player.getX() + Math.cos(angle) * radius;
            double z = player.getZ() + Math.sin(angle) * radius;
            int blockX = Mth.floor(x);
            int blockZ = Mth.floor(z);
            var chunk = level.getChunkSource().getChunkNow(blockX >> 4, blockZ >> 4);
            if (chunk == null) {
                continue; // чанк не прогружен (правило 6: не грузим ради спавна)
            }
            int y = chunk.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX & 15, blockZ & 15) + 1;
            BlockPos pos = new BlockPos(blockX, y, blockZ);
            if (!level.isEmptyBlock(pos) || !level.isEmptyBlock(pos.above())
                    || ZombieCapHandler.capReached(level, x, y, z)) {
                continue;
            }
            // S67.1: если колонна слишком далеко по высоте от игрока (пещера под ним),
            // кандидат всё равно рассматриваем, но только когда ближе ничего нет.
            valid.add(new Candidate(x, y, z));
        }
        if (valid.isEmpty()) {
            return false;
        }
        Candidate pick = valid.get(0);
        if (Config.SPAWN_PREFER_PLAYER_HEIGHT.get()) {
            // Географически ближе к высоте игрока: минимум |ΔY| (первое при равенстве).
            pick = valid.stream()
                    .min(java.util.Comparator.comparingInt(c -> Math.abs(c.y() - playerY)))
                    .orElse(pick);
        }
        var zombie = new InfectedZombie(level);
        zombie.moveTo(pick.x(), pick.y(), pick.z(), 0.0F, 0.0F);
        zombie.setOrigin(MobOrigins.ZOMBIE);
        var variant = ZombieVariants.pick(wave, level.random);
        zombie.setVariantId(variant == null ? ZombieVariants.BASE_ID : variant.id());
        ZombieSkillManager.applySkills(zombie, wave);
        zombie.setTarget(player);
        // Спавн вручную: NaturalSpawner и ванильный лимит MONSTER в этом
        // пути не участвуют (S30.2; Mob.setSpawnType не публичный —
        // тип задаётся только через finalizeSpawn)
        if (!level.noCollision(zombie)) {
            zombie.discard();
            return false;
        }
        return level.addFreshEntity(zombie);
    }

    /**
     * Зомби вокруг игрока для цели плотности и для лимита {@code /outbreak cap}.
     *
     * <p>S30.7: раньше контроллер считал только {@link InfectedZombie}, а
     * {@code ZombieCapHandler.countNearPlayer} — ещё и ванильных зомби,
     * утопленников и зомби-жителей. Из-за разницы при {@code cap 100}
     * получалось меньше ста: контроллер «видел» меньше зомби и спавнил
     * дальше, но лимит уже был достигнут по расширенному счёту. Теперь
     * оба используют один и тот же счётчик.
     */
    public static int countModZombiesNear(ServerLevel level, net.minecraft.world.entity.player.Player player) {
        return ZombieCapHandler.countNearPlayer(level, player);
    }
}
