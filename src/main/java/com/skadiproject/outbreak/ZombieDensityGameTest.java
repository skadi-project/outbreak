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
        int oldPlayer = Config.MAX_ZOMBIES_PER_PLAYER.get();
        try {
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            int w20 = ZombieDensityController.targetFor(20);
            int w40 = ZombieDensityController.targetFor(40);
            int w80 = ZombieDensityController.targetFor(80);
            helper.assertTrue(w20 > 0 && w40 > w20 && w80 > w40,
                    "Цель должна расти с волной: 20=" + w20 + ", 40=" + w40 + ", 80=" + w80);
            helper.assertTrue(w80 > 70,
                    "На волне 80 цель должна превышать прежний ванильный потолок 70, а не " + w80);
            helper.assertTrue(ZombieDensityController.targetFor(0) == 0,
                    "До начала волн контроллер не работает");
        } finally {
            Config.MAX_ZOMBIES_PER_PLAYER.set(oldPlayer);
        }
        helper.succeed();
    }

    /** Лимит на игрока сужает цель, 0 — не сужает. */
    @GameTest(template = "empty_test", batch = "s304Density")
    public static void limitNarrowsTargetOnlyWhenSet(GameTestHelper helper) {
        int oldPlayer = Config.MAX_ZOMBIES_PER_PLAYER.get();
        try {
            ZombieCapHandler.setPerPlayerCap(0);
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            int unlimited = ZombieDensityController.targetFor(80);
            Config.MAX_ZOMBIES_PER_PLAYER.set(5);
            ZombieCapHandler.setPerPlayerCap(5);
            int capped = ZombieDensityController.targetFor(80);
            helper.assertTrue(capped == 5,
                    "При лимите 5 цель не должна превышать 5, а не " + capped);
            helper.assertTrue(unlimited > capped,
                    "Без лимита цель больше, чем с лимитом (" + unlimited + " > " + capped + ")");
        } finally {
            Config.MAX_ZOMBIES_PER_PLAYER.set(oldPlayer);
            ZombieCapHandler.resetForTests();
        }
        helper.succeed();
    }

    /** Контроллер доспавнивает зомби до цели и считается только по зомби мода. */
    @GameTest(template = "empty_test", batch = "s304Density", timeoutTicks = 200)
    public static void controllerSpawnsUpToTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper);

        int before = ZombieDensityController.countModZombiesNear(level, player);
        int budget = 5;
        int leftover = ZombieDensityController.topUpFor(level, player, 3, before + budget, budget);
        int after = ZombieDensityController.countModZombiesNear(level, player);

        helper.assertTrue(after > before,
                "Контроллер должен добавить зомби: было " + before + ", стало " + after);
        helper.assertTrue(after - before <= budget,
                "За один вызов добавляется не больше бюджета " + budget + ", а добавилось " + (after - before));
        helper.assertTrue(leftover <= budget, "Остаток бюджета не больше исходного");

        // Повторный вызов при достигнутой цели ничего не добавляет
        int leftover2 = ZombieDensityController.topUpFor(level, player, 3, after, budget);
        helper.assertTrue(ZombieDensityController.countModZombiesNear(level, player) == after,
                "При достигнутой цели контроллер не добавляет зомби");
        helper.assertTrue(leftover2 == budget, "При достигнутой цели бюджет не расходуется");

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
