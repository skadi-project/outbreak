package com.skadiproject.outbreak;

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
 * <p>Ванильный лимит категории {@code MONSTER} зомби мода больше не занимают
 * ({@code InfectedZombie.getClassification(true) == MISC}, см. SPAWN_CAP.md),
 * но и сам по себе рост числа зомби с волной не появляется. Контроллер
 * доводит плотность вокруг каждого игрока до цели по волне: использует
 * тот же счётчик, что и {@code /outbreak cap}, и добавляет недостающих пачками
 * ({@code spawnBatchMaxPerTick}) на допустимых позициях с типом спавна
 * {@code MOB_SUMMONED} (ванильный лимит не считает).
 *
 * <p>Цель растёт с волной без потолка. {@code 0} в {@code maxZombiesPerPlayer}
 * означает «без лимита»: контроллер не ограничивает свою работу, а рост
 * останавливает только мягкая пауза по TPS.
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
    /** Мягкая пауза активна (TPS ниже порога). */
    private static boolean throttled = false;
    /** Последний измеренный TPS (для тестов и /outbreak cap). */
    private static double lastTps = 20.0;

    private ZombieDensityController() {
    }

    /**
     * S30.4: цель плотности для явных параметров — чистая функция для тестов,
     * чтобы проверки не трогали глобальный конфиг (батчи GameTest идут
     * параллельно и делят состояние).
     *
     * @param wave          текущая волна
     * @param base          база цели на волне 1
     * @param perWave       прирост за волну
     * @param playerLimit   действующий лимит на игрока, 0 = без лимита
     */
    public static int targetFor(int wave, int base, int perWave, int playerLimit) {
        if (wave <= 0) {
            return 0;
        }
        // S30.7: цель = сколько зомби хочет контроллер по волне. Лимит её НЕ
        // срезает — лимит режет сам спавн (бюджеты в topUpFor). Иначе при
        // лимите 500 и волне 80 цель была бы 494, и «растёт до лимита» не
        // работало; person видел «не больше ~100» именно из-за срезанного
        // лимитом мира.
        return Math.max(0, base + Math.max(0, wave - 1) * perWave);
    }

    /**
     * Целевая плотность зомби вокруг игрока: база + прирост за волну.
     * Без потолка: при {@code 0} в лимите на игрока цель не ограничена
     * конфигом лимита, только формулой.
     */
    public static int targetFor(int wave) {
        return targetFor(wave, Config.DENSITY_BASE.get(), Config.DENSITY_PER_WAVE.get(),
                ZombieLimits.perPlayer());
    }

    static int targetForTime(ServerLevel level, int wave) {
        int limit = Math.min(ZombieLimits.perPlayerBudget(), ZombieLimits.perWorldBudget());
        int nightTarget = ZombieLimits.boundedBy(targetFor(wave), limit);
        return NightCrowdHandler.isNight(level)
                ? nightTarget
                : daytimeTarget(nightTarget, Config.DENSITY_DAY_MULTIPLIER.get());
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

        int wave = WaveState.get(level).getWave();
        int target = targetForTime(level, wave);
        if (target <= 0) {
            return;
        }
        int budget = Config.SPAWN_BATCH_MAX_PER_TICK.get();
        if (ZombieLimits.remainingInWorld(level) <= 0) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (budget <= 0) {
                break;
            }
            budget = topUpFor(level, player, wave, target, budget);
        }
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
        int spawned = 0;
        for (int i = 0; i < total; i++) {
            if (!spawnOne(level, player, wave)) {
                break;
            }
            spawned++;
        }
        if (spawned > 0 && Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Density: {} -> {} (+{}) around {} (wave {}, target {})",
                    have, have + spawned, spawned, player.getName().getString(), wave, target);
        }
        return budget - spawned;
    }

    /** Один зомби мода на допустимой позиции вокруг игрока. */
    private static boolean spawnOne(ServerLevel level, net.minecraft.world.entity.player.Player player, int wave) {
        RandomSource random = level.random;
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
            var zombie = new InfectedZombie(level);
            zombie.moveTo(x, y, z, 0.0F, 0.0F);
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
                continue;
            }
            if (level.addFreshEntity(zombie)) {
                ZombieCapHandler.invalidateWorldCount();
                return true;
            }
        }
        return false;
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
