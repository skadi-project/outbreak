package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S30.6: замеры MSPT при росте числа зомби ({@code PLAN.md} 1.2.1, 5.4, 6).
 *
 * <p>Замер идёт по серверным тикам: {@code MinecraftServer.getAverageTickTimeNanos()}
 * даёт среднее время тика, из него считается TPS как {@code min(20, 1000 / mspt)}.
 * Цель плана — не ниже {@code perf.tps.target} (18) на плотности 100.
 *
 * <p>Важно: это тест на тестовой площадке GameTest, а не на реальном мире.
 * Числа пишутся в лог и в отчёт, чтобы человек сравнил их со своими замерами
 * на клиенте ({@code /outbreak stress}).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ZombiePerfGameTest {

    /** Удаляет зомби мода из мира (замер не должен влиять на другие батчи). */
    private static int clearCrowd(ServerLevel level) {
        int removed = 0;
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof InfectedZombie zombie) {
                zombie.discard();
                removed++;
            }
        }
        return removed;
    }

    /** Площадка под толпу: ровный камень, чтобы не мешали падения и вода. */
    private static void prepareGround(ServerLevel level, BlockPos origin, int radius) {
        for (int x = -radius; x <= radius; x++) {
            for (int z = -radius; z <= radius; z++) {
                level.setBlock(origin.offset(x, -1, z), Blocks.STONE.defaultBlockState(), 3);
                for (int y = 0; y <= 3; y++) {
                    level.setBlock(origin.offset(x, y, z), Blocks.AIR.defaultBlockState(), 3);
                }
            }
        }
    }

    /** Спавнит зомби мода с умениями волны вокруг игрока. */
    private static int spawnCrowd(ServerLevel level, Player player, int count, int wave) {
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / Math.max(1, count);
            double radius = 6.0 + (i % 8) * 1.5;
            double x = player.getX() + Math.cos(angle) * radius;
            double z = player.getZ() + Math.sin(angle) * radius;
            var zombie = new InfectedZombie(level);
            zombie.moveTo(x, player.getY(), z, 0.0F, 0.0F);
            zombie.setOrigin(MobOrigins.ZOMBIE);
            var variant = ZombieVariants.pick(wave, level.random);
            zombie.setVariantId(variant == null ? ZombieVariants.BASE_ID : variant.id());
            ZombieSkillManager.applySkills(zombie, wave);
            zombie.setTarget(player);
            level.addFreshEntity(zombie);
            spawned++;
        }
        return spawned;
    }

    /** TPS из среднего времени тика. */
    private static double tps(net.minecraft.server.MinecraftServer server) {
        return ZombieDensityController.currentTps(server);
    }

    /**
     * Плотность 100 зомби на волне 40: TPS не ниже цели {@code perf.tps.target}.
     * Замер после нескольких секунд тиканья, чтобы ИИ успел взяться за работу.
     */
    @GameTest(template = "empty_test", batch = "s306Perf", timeoutTicks = 400)
    public static void density100KeepsTargetTps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(8, 2, 8));
        prepareGround(level, origin, 24);

        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(origin.getCenter());
        player.setInvulnerable(true);

        int itself = spawnCrowd(level, player, 100, 40);
        Outbreak.LOGGER.info("[Outbreak][PERF] Spawned {} zombies (density 100, wave 40)", itself);

        helper.runAfterDelay(120, () -> {
            double value = tps(level.getServer());
            double target = Config.PERF_TPS_TARGET.get();
            Outbreak.LOGGER.info("[Outbreak][PERF] density=100 players=1 zombies={} tps={} (target {})",
                    itself, String.format("%.2f", value), target);
            // Мягкое условие: GameTest-сервер делит машину с другими батчами,
            // поэтому фиксируем провал только при заметно низком TPS
            helper.assertTrue(value >= Math.min(target, 18.0) - 2.0,
                    "TPS на плотности 100 не должен падать ниже цели минус запас 2: получено "
                            + String.format("%.2f", value));
            clearCrowd(level);
            helper.succeed();
        });
    }

    /**
     * Плотность 300 зомби: замер фиксируется в логе, без жёсткого условия
     * (на такой плотности просадка ожидаема и допустима — только пауза роста).
     */
    @GameTest(template = "empty_test", batch = "s306Perf", timeoutTicks = 400)
    public static void density300Measured(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(8, 2, 8));
        prepareGround(level, origin, 30);

        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(origin.getCenter());
        player.setInvulnerable(true);

        int itself = spawnCrowd(level, player, 300, 40);
        Outbreak.LOGGER.info("[Outbreak][PERF] Spawned {} zombies (density 300, wave 40)", itself);

        helper.runAfterDelay(120, () -> {
            double value = tps(level.getServer());
            Outbreak.LOGGER.info("[Outbreak][PERF] density=300 players=1 zombies={} tps={}",
                    itself, String.format("%.2f", value));
            helper.assertTrue(itself >= 300 - 5,
                    "Должно спавниться около 300 зомби, а спавнилось " + itself);
            clearCrowd(level);
            helper.succeed();
        });
    }

    /**
     * Пауза по TPS не удаляет существующих зомби: при включённой паузе число
     * зомби вокруг игрока не уменьшается (PLAN.md 5.3.3).
     */
    @GameTest(template = "empty_test", batch = "s306Perf", timeoutTicks = 300)
    public static void throttleKeepsExistingZombies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(8, 2, 8));
        prepareGround(level, origin, 16);

        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(origin.getCenter());
        player.setInvulnerable(true);

        int spawned = spawnCrowd(level, player, 20, 40);
        ZombieDensityController.resetForTests();
        ZombieDensityController.updateThrottle(5.0);
        helper.assertTrue(ZombieDensityController.isThrottled(), "Пауза включена на TPS 5");

        helper.runAfterDelay(40, () -> {
            int alive = 0;
            for (var entity : level.getEntities().getAll()) {
                if (entity instanceof InfectedZombie z) {
                    alive++;
                }
            }
            helper.assertTrue(alive >= spawned - 2,
                    "Пауза не должна удалять зомби: было " + spawned + ", стало " + alive);
            clearCrowd(level);
            helper.succeed();
        });
    }
}
