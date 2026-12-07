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
 * S30.5: рост числа зомби по волнам и прежнее поведение на низких волнах
 * ({@code PLAN.md} 1.2.1, 5.4).
 *
 * <p>Проверяется то, что можно проверить детерминированно: целевая плотность
 * растёт без потолка, контроллер реально добавляет зомби, счёт на двух
 * игроков раздельный, зомби рядом с игроком не исчезают по лимиту, а на
 * волнах 1–9 поведение прежнее.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ZombieGrowthGameTest {

    private static Player mockPlayer(GameTestHelper helper, BlockPos pos) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setPos(helper.absolutePos(pos).getCenter());
        return player;
    }

    /** Цель для волн 20, 40, 80 строго растёт и превышает прежний потолок. */
    @GameTest(template = "empty_test", batch = "s305Growth")
    public static void targetsIncreaseAcrossWaves(GameTestHelper helper) {
        int oldPlayer = Config.MAX_ZOMBIES_PER_PLAYER.get();
        try {
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            ZombieCapHandler.setPerPlayerCap(0);
            int t20 = ZombieDensityController.targetFor(20);
            int t40 = ZombieDensityController.targetFor(40);
            int t80 = ZombieDensityController.targetFor(80);
            helper.assertTrue(t20 < t40 && t40 < t80,
                    "Цели должны расти: 20=" + t20 + ", 40=" + t40 + ", 80=" + t80);
            helper.assertTrue(t20 > 70,
                    "Уже на волне 20 цель выше прежнего ванильного потолка 70, а не " + t20);
        } finally {
            Config.MAX_ZOMBIES_PER_PLAYER.set(oldPlayer);
            ZombieCapHandler.resetForTests();
        }
        helper.succeed();
    }

    /**
     * На низких волнах поведение прежнее: цель на волне 1 — база из конфига
     * (20 по умолчанию), и она заметно меньше, чем на 40.
     */
    @GameTest(template = "empty_test", batch = "s305Growth")
    public static void lowWaveBehaviourUnchanged(GameTestHelper helper) {
        int oldPlayer = Config.MAX_ZOMBIES_PER_PLAYER.get();
        try {
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            ZombieCapHandler.setPerPlayerCap(0);
            int wave1 = ZombieDensityController.targetFor(1);
            helper.assertTrue(wave1 == Config.DENSITY_BASE.get(),
                    "На волне 1 цель равна базе " + Config.DENSITY_BASE.get() + ", а не " + wave1);
            helper.assertTrue(ZombieDensityController.targetFor(9) < ZombieDensityController.targetFor(40),
                    "Волна 9 всё ещё существенно ниже волны 40");
        } finally {
            Config.MAX_ZOMBIES_PER_PLAYER.set(oldPlayer);
            ZombieCapHandler.resetForTests();
        }
        helper.succeed();
    }

    /**
     * Контроллер реально доводит число зомби выше прежнего потолка 70.
     * Бюджет в тесте — 80 за вызов, чтобы не зависеть от тика сервера.
     */
    @GameTest(template = "empty_test", batch = "s305Growth", timeoutTicks = 400)
    public static void controllerExceedsVanillaCeiling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = mockPlayer(helper, new BlockPos(2, 1, 2));
        int target = 80;
        int budget = 80;

        int before = ZombieDensityController.countModZombiesNear(level, player);
        ZombieDensityController.topUpFor(level, player, 40, target, budget);
        int after = ZombieDensityController.countModZombiesNear(level, player);

        helper.assertTrue(after > 70,
                "Число зомби вокруг игрока должно превышать ванильный потолок 70, а оно " + after
                        + " (было " + before + ")");
        helper.succeed();
    }

    /**
     * Счёт на двух игроков раздельный: зомби вокруг одного не считаются
     * зомби вокруг другого, если игроки далеко друг от друга.
     */
    @GameTest(template = "empty_test", batch = "s305Growth", timeoutTicks = 400)
    public static void twoPlayersCountedSeparately(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player first = mockPlayer(helper, new BlockPos(2, 1, 2));

        // Второй игрок далеко: радиус подсчёта 128 блоков
        Player second = helper.makeMockPlayer(GameType.SURVIVAL);
        second.setPos(first.getX() + 400.0, first.getY(), first.getZ());

        int beforeSecond = ZombieDensityController.countModZombiesNear(level, second);
        ZombieDensityController.topUpFor(level, first, 40, 20, 20);

        int firstCount = ZombieDensityController.countModZombiesNear(level, first);
        int secondCount = ZombieDensityController.countModZombiesNear(level, second);

        helper.assertTrue(firstCount > 0, "Вокруг первого игрока появились зомби");
        helper.assertTrue(secondCount == beforeSecond,
                "Зомби вокруг первого игрока не должны считаться у второго (было "
                        + beforeSecond + ", стало " + secondCount + ")");
        helper.succeed();
    }

    /**
     * Зомби рядом с игроком не исчезают по лимиту: при достигнутом лимите
     * мод не удаляет существующих, только не добавляет новых.
     */
    @GameTest(template = "empty_test", batch = "s305Growth", timeoutTicks = 300)
    public static void zombiesNearPlayerAreKept(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = mockPlayer(helper, new BlockPos(2, 1, 2));

        var zombie = new InfectedZombie(level);
        zombie.setPos(player.getX() + 3.0, player.getY(), player.getZ());
        level.addFreshEntity(zombie);
        int before = ZombieDensityController.countModZombiesNear(level, player);

        int oldPlayer = Config.MAX_ZOMBIES_PER_PLAYER.get();
        int oldWorld = Config.MAX_ZOMBIES_PER_WORLD.get();
        try {
            // Лимиты выставлены так, что новые зомби не добавляются
            Config.MAX_ZOMBIES_PER_PLAYER.set(1);
            Config.MAX_ZOMBIES_PER_WORLD.set(1);
            ZombieCapHandler.setPerPlayerCap(1);
            ZombieDensityController.topUpFor(level, player, 40, 1000, 40);
            helper.assertTrue(zombie.isAlive(),
                    "Существующий зомби не должен исчезать по лимиту");
            helper.assertTrue(ZombieDensityController.countModZombiesNear(level, player) >= before,
                    "Число зомби вокруг игрока не уменьшилось по лимиту");
        } finally {
            Config.MAX_ZOMBIES_PER_PLAYER.set(oldPlayer);
            Config.MAX_ZOMBIES_PER_WORLD.set(oldWorld);
            ZombieCapHandler.resetForTests();
        }
        helper.succeed();
    }

    /** Зомби мода не занимают ванильный лимит даже в количестве больше 70. */
    @GameTest(template = "empty_test", batch = "s305Growth", timeoutTicks = 400)
    public static void manyZombiesStillNotMonsters(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = mockPlayer(helper, new BlockPos(2, 1, 2));
        ZombieDensityController.topUpFor(level, player, 40, 80, 80);

        var zombies = new java.util.ArrayList<net.minecraft.world.entity.Entity>();
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof InfectedZombie) {
                zombies.add(entity);
            }
        }
        helper.assertTrue(zombies.size() > 70,
                "Тест должен создать больше 70 зомби, а создано " + zombies.size());

        var state = net.minecraft.world.level.NaturalSpawner.createState(
                289,
                zombies,
                (chunkPosLong, consumer) -> consumer.accept(
                        level.getChunk(net.minecraft.world.level.ChunkPos.getX(chunkPosLong),
                                net.minecraft.world.level.ChunkPos.getZ(chunkPosLong))),
                new net.minecraft.world.level.LocalMobCapCalculator(level.getChunkSource().chunkMap));
        int monsters = state.getMobCategoryCounts().getInt(
                net.minecraft.world.entity.MobCategory.MONSTER);
        helper.assertTrue(monsters == 0,
                "Даже больше 70 зомби мода не считаются монстрами, а MONSTER = " + monsters);
        helper.succeed();
    }
}
