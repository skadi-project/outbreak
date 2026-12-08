package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S30.6: серверная стоимость плотности зомби ({@code PLAN.md} 1.2.1, 5.4).
 *
 * <p>Замер идёт по серверным тикам: {@code MinecraftServer.getAverageTickTimeNanos()}
 * даёт среднее время тика, из него TPS как {@code min(20, 1000 / mspt)}.
 *
 * <p>Границы метода: структура GameTest `empty_test` — 1×1×1, поэтому толпа
 * ставится в тесное кольцо (радиус 2–6 блоков) и не тикает вне структуры;
 * размещать зомби шире нельзя — ломаются световые массивы чанка. Такой замер
 * даёт стоимость ИИ, но не рендера и не чанковой нагрузки. Настоящий замер
 * делает человек через {@code /outbreak stress} (см. `PERF.md`).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ZombiePerfGameTest {

    /**
     * Сколько зомби ставим в тесное кольцо. Структура GameTest 1×1×1, поэтому
     * больше 8 зомби не размещаем: они выходят за её пределы, и падают
     * световые массивы чанка ({@code Index out of bounds}).
     */
    private static final int CROWD = 8;

    private static Player player(GameTestHelper helper) {
        var p = helper.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        p.setInvulnerable(true);
        return p;
    }

    /** Спавнит зомби мода с умениями волны вокруг игрока. */
    private static int spawnCrowd(ServerLevel level, Player player, int count, int wave) {
        int spawned = 0;
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / Math.max(1, count);
            double radius = 2.0 + (i % 3) * 1.5;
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

    /** Удаляет зомби мода из мира (замер не должен влиять на другие батчи). */
    private static int clearCrowd(ServerLevel level) {
        // 1.3.1 (S39.4, fix): сначала собираем — discard() во время итерации
        // роняет итератор entity-карты (AIOOBE в fastutil, дроп-тесты 1.3.1
        // сделали совпадение вероятным). Образец паттерна: ExistingMobReplacer.
        List<InfectedZombie> targets = new ArrayList<>();
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof InfectedZombie zombie) {
                targets.add(zombie);
            }
        }
        for (var zombie : targets) {
            zombie.discard();
        }
        return targets.size();
    }

    /** TPS из среднего времени тика. */
    private static double tps(net.minecraft.server.MinecraftServer server) {
        return ZombieDensityController.currentTps(server);
    }

    /**
     * Плотность вокруг игрока: TPS фиксируется в логе и проверяется, что он
     * не ниже цели минус запас. Эталонный замер {@code /outbreak stress}
     * делает человек; здесь — серверная стоимость ИИ.
     */
    @GameTest(template = "empty_test", batch = "s306Perf", timeoutTicks = 300)
    public static void densityMeasuresTps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper);
        int itself = spawnCrowd(level, player, CROWD, 40);
        Outbreak.LOGGER.info("[Outbreak][PERF] Spawned {} zombies (wave 40)", itself);

        helper.runAfterDelay(80, () -> {
            double value = tps(level.getServer());
            double target = Config.PERF_TPS_TARGET.get();
            int alive = clearCrowdBeforeCount(level);
            Outbreak.LOGGER.info("[Outbreak][PERF] players=1 zombies={} tps={} (target {})",
                    alive, String.format("%.2f", value), target);
            helper.assertTrue(itself == CROWD,
                    "Должно спавниться " + CROWD + " зомби, а спавнилось " + itself);
            helper.assertTrue(value >= Math.min(target, 18.0) - 2.0,
                    "TPS не должен падать ниже цели минус запас 2: получено "
                            + String.format("%.2f", value));
            clearCrowd(level);
            helper.succeed();
        });
    }

    private static int clearCrowdBeforeCount(ServerLevel level) {
        int count = 0;
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof InfectedZombie) {
                count++;
            }
        }
        return count;
    }

    /**
     * Пауза по TPS не удаляет существующих зомби ({@code PLAN.md} 5.3.3).
     */
    @GameTest(template = "empty_test", batch = "s306Perf", timeoutTicks = 300)
    public static void throttleKeepsExistingZombies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper);

        // Зомби ставим строго в точку игрока: структура GameTest 1×1×1, и мобы,
        // оказавшиеся за её пределами, роняют световые массивы чанка
        int spawned = 0;
        for (int i = 0; i < 2; i++) {
            var zombie = new InfectedZombie(level);
            zombie.moveTo(player.getX(), player.getY(), player.getZ(), 0.0F, 0.0F);
            level.addFreshEntity(zombie);
            spawned++;
        }

        ZombieDensityController.resetForTests();
        ZombieDensityController.updateThrottle(5.0);
        helper.assertTrue(ZombieDensityController.isThrottled(), "Пауза включена на TPS 5");
        // Пауза — только флаг: контроллер нигде не удаляет зомби (PLAN.md 5.3.3)
        helper.assertFalse(ZombieDensityController.growthAllowed(),
                "При паузе рост запрещён, но зомби остаются");

        int alive = 0;
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof InfectedZombie) {
                alive++;
            }
        }
        helper.assertTrue(alive >= spawned,
                "Пауза не должна удалять зомби: было " + spawned + ", стало " + alive);

        // Возобновление снимает паузу
        ZombieDensityController.updateThrottle(19.0);
        helper.assertTrue(ZombieDensityController.growthAllowed(), "После 19 TPS рост снова разрешён");

        clearCrowd(level);
        ZombieDensityController.resetForTests();
        helper.succeed();
    }
}
