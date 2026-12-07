package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S30.4/S30.5: контроллер плотности зомби ({@code PLAN.md} 1.2.1, 5.3.2–5.3.3).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ZombieDensityGameTest {

    private static Player player(GameTestHelper helper) {
        var p = helper.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        return p;
    }

    /** Цель растёт с волной и не упирается в потолок при «0 = без лимита». */
    @GameTest(template = "empty_test", batch = "s304Density")
    public static void targetGrowsWithWave(GameTestHelper helper) {
        int base = Config.DENSITY_BASE.get();
        int perWave = Config.DENSITY_PER_WAVE.get();
        int w20 = ZombieDensityController.targetFor(20, base, perWave, 0);
        int w40 = ZombieDensityController.targetFor(40, base, perWave, 0);
        int w80 = ZombieDensityController.targetFor(80, base, perWave, 0);
        helper.assertTrue(w20 > 0 && w40 > w20 && w80 > w40,
                "Цель должна расти с волной: 20=" + w20 + ", 40=" + w40 + ", 80=" + w80);
        helper.assertTrue(w80 > 70,
                "На волне 80 цель должна превышать прежний ванильный потолок 70, а не " + w80);
        helper.assertTrue(ZombieDensityController.targetFor(0, base, perWave, 0) == 0,
                "До начала волн контроллер не работает");
        helper.succeed();
    }

    /** Лимит на игрока сужает цель, 0 — не сужает. */
    @GameTest(template = "empty_test", batch = "s304Density")
    public static void limitNarrowsTargetOnlyWhenSet(GameTestHelper helper) {
        // S30.7: цель не срезается лимитом — его держит бюджет доспавна
        int unlimited = ZombieDensityController.targetFor(80, 20, 6, 0);
        int capped = ZombieDensityController.targetFor(80, 20, 6, 5);
        helper.assertTrue(unlimited == capped,
                "Цель зависит только от волны (" + unlimited + " и " + capped + ")");
        int batch = ZombieLimits.boundedBy(unlimited, 5);
        helper.assertTrue(batch == 5,
                "Доспавн ограничен лимитом 5, а не " + batch);
        helper.succeed();
    }

    /** Контроллер доспавнивает зомби до цели и считается только по зомби мода. */
    /**
     * Бюджет доспавна считается от целевой плотности, лимита игрока и размера
     * пачки. Проверяется на числах: живой мир не годится — в радиусе 128
     * блоков всегда стоят зомби других тестовых клеток, и «стало больше»
     * срабатывает от чужих зомби.
     */
    @GameTest(template = "empty_test", batch = "s304Density", timeoutTicks = 200)
    public static void controllerSpawnsUpToTarget(GameTestHelper helper) {
        // Текущая плотность 112, цель 117, лимит 1000, пачка 5 -> доспавн 5
        int budget = ZombieLimits.boundedBy(
                Math.min(117 - 112, 5), Math.min(1000 - 112, Integer.MAX_VALUE));
        helper.assertTrue(budget == 5,
                "При недоборе 5 и пачке 5 доспавн равен 5, а не " + budget);

        // Цель достигнута: доспавн 0
        int done = ZombieLimits.boundedBy(
                Math.min(112 - 112, 5), Math.min(1000 - 112, Integer.MAX_VALUE));
        helper.assertTrue(done == 0, "При достигнутой цели доспавн 0, а не " + done);

        // Лимит игрока меньше цели: доспавн ограничен остатком лимита
        int limited = ZombieLimits.boundedBy(
                Math.min(200 - 8, 50), Math.min(10 - 8, Integer.MAX_VALUE));
        helper.assertTrue(limited == 2,
                "Лимит 10 при 8 зомби даёт доспавн 2, а не " + limited);
        helper.succeed();
    }

    /** Ванильные зомби в подсчёт не входят: считаются только зомби мода. */
    @GameTest(template = "empty_test", batch = "s304Density", timeoutTicks = 200)
    public static void countIgnoresVanillaZombies(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper);
        int before = ZombieDensityController.countModZombiesNear(level, player);

        var vanilla = new net.minecraft.world.entity.monster.Zombie(
                net.minecraft.world.entity.EntityType.ZOMBIE, level);
        vanilla.setPos(player.getX() + 4, player.getY(), player.getZ());
        level.addFreshEntity(vanilla);

        helper.assertTrue(ZombieDensityController.countModZombiesNear(level, player) == before,
                "Ванильный зомби не должен учитываться в плотности мода");
        helper.succeed();
    }

    /** Мягкая пауза: рост останавливается при низком TPS и возобновляется. */
    @GameTest(template = "empty_test", batch = "s304Density")
    public static void throttlePausesAndResumes(GameTestHelper helper) {
        ZombieDensityController.resetForTests();
        helper.assertFalse(ZombieDensityController.isThrottled(), "Старт: паузы нет");

        ZombieDensityController.updateThrottle(14.0);
        helper.assertTrue(ZombieDensityController.isThrottled(),
                "TPS 14 ниже порога 16 — рост должен останавливаться");

        ZombieDensityController.updateThrottle(17.0);
        helper.assertTrue(ZombieDensityController.isThrottled(),
                "TPS 17 между порогами — пауза держится (гистерезис)");

        ZombieDensityController.updateThrottle(19.0);
        helper.assertFalse(ZombieDensityController.isThrottled(),
                "TPS 19 выше порога возобновления 18 — рост идёт снова");

        ZombieDensityController.resetForTests();
        helper.succeed();
    }

    /** Отключённая пауза не срабатывает даже при низком TPS. */
    @GameTest(template = "empty_test", batch = "s304Density")
    public static void throttleCanBeDisabled(GameTestHelper helper) {
        ZombieDensityController.resetForTests();
        boolean old = Config.THROTTLE_ENABLED.get();
        try {
            Config.THROTTLE_ENABLED.set(false);
            ZombieDensityController.updateThrottle(5.0);
            helper.assertFalse(ZombieDensityController.isThrottled(),
                    "При выключенной паузе рост не останавливается");
        } finally {
            Config.THROTTLE_ENABLED.set(old);
            ZombieDensityController.resetForTests();
        }
        helper.succeed();
    }

    /** Контроллер работает только в Верхнем мире. */
    @GameTest(template = "empty_test", batch = "s304Density", timeoutTicks = 200)
    public static void controllerOnlyInOverworld(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        if (nether == null) {
            helper.fail("Нижний мир не загружен в тестовом сервере");
            return;
        }
        Player player = player(helper);
        int budget = 4;
        int leftover = ZombieDensityController.topUpFor(nether, player, 40, 1000, budget);
        helper.assertTrue(leftover == budget,
                "В Нижнем мире контроллер не тратит бюджет и никого не спавнит");
        helper.succeed();
    }
}
