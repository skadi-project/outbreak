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
        int t20 = ZombieDensityController.nighttimeTarget(20, 0, 1, 100, 100);
        int t40 = ZombieDensityController.nighttimeTarget(40, 0, 1, 100, 100);
        int t80 = ZombieDensityController.nighttimeTarget(80, 0, 1, 100, 100);
        helper.assertTrue(t20 < t40 && t40 < t80,
                "Цели должны расти: 20=" + t20 + ", 40=" + t40 + ", 80=" + t80);
        helper.assertTrue(t20 > 70,
                "Уже на волне 20 цель выше прежнего ванильного потолка 70, а не " + t20);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s305Growth")
    public static void targetsFollowWaveTableAndPlayerCount(GameTestHelper helper) {
        int base = Config.DENSITY_WAVE_START.getDefault();
        int increment = Config.DENSITY_WAVE_INCREMENT.getDefault();
        for (int wave = 1; wave <= 11; wave++) {
            for (int dayInWave = 0; dayInWave < 10; dayInWave++) {
                int day = wave * 10 + dayInWave;
                int expected = wave * 100 + dayInWave * 10;
                for (int players = 0; players <= 3; players++) {
                    int target = ZombieDensityController.nighttimeTarget(wave, day, players, base, increment);
                    helper.assertTrue(target == expected * players,
                            "Wrong target on wave " + wave + ", day " + day + " with " + players + " players: " + target);
                }
            }
        }
        var registry = helper.getLevel().registryAccess();
        WaveState stored = new WaveState(19, 1, false);
        WaveState restored = WaveState.load(stored.save(new net.minecraft.nbt.CompoundTag(), registry), registry);
        helper.assertTrue(ZombieDensityController.nighttimeTarget(restored.getWave(), restored.getDay(), 2,
                base, increment) == 380, "Reloading must preserve the last day of wave one");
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

        // Лимит ставим командным значением; глобальный конфиг не трогаем
        ZombieCapHandler.setPerPlayerCap(1);
        try {
            ZombieDensityController.topUpFor(level, player, 40, 1000, 40);
            helper.assertTrue(zombie.isAlive(),
                    "Существующий зомби не должен исчезать по лимиту");
            helper.assertTrue(ZombieDensityController.countModZombiesNear(level, player) >= before,
                    "Число зомби вокруг игрока не уменьшилось по лимиту");
        } finally {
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
