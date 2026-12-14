package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class SpawnDensityMatrixGameTest {

    @GameTest(template = "empty_test", batch = "s571DayDensity", timeoutTicks = 200)
    public static void ordinaryDensitySpawnsOnWaveOneByDayAndNight(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1)).offset(-512, 0, 0);
        AABB area = new AABB(origin).inflate(ZombieDensityController.COUNT_RADIUS);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        long originalTime = level.getDayTime();
        int playerLimit = Config.MAX_ZOMBIES_PER_PLAYER.get();
        int worldLimit = Config.MAX_ZOMBIES_PER_WORLD.get();
        int commandLimit = ZombieCapHandler.getPerPlayerCap();
        int densityBase = Config.DENSITY_BASE.get();
        double multiplier = Config.DENSITY_DAY_MULTIPLIER.get();
        try {
            Config.MAX_ZOMBIES_PER_WORLD.set(0);
            Config.MAX_ZOMBIES_PER_PLAYER.set(5);
            ZombieCapHandler.setPerPlayerCap(5);
            Config.DENSITY_BASE.set(20);
            Config.DENSITY_DAY_MULTIPLIER.set(0.5);
            positionOnSurface(level, player, origin);
            level.setDayTime(6000);
            helper.assertTrue(ZombieDensityController.targetForTime(level, 0) == 0,
                    "Ordinary density must not spawn before wave one");
            int dayTarget = ZombieDensityController.targetForTime(level, 1);
            helper.assertTrue(dayTarget == 3, "Half of the capped night target of five rounds up to three");
            ZombieDensityController.topUpFor(level, player, 1, dayTarget, 10);
            helper.assertTrue(ZombieCapHandler.countNearPlayer(level, player) == 3,
                    "Ordinary density must spawn three zombies at noon");

            level.setDayTime(18000);
            int nightTarget = ZombieDensityController.targetForTime(level, 1);
            helper.assertTrue(nightTarget == 5, "The nighttime target must reach the cap of five");
            ZombieDensityController.topUpFor(level, player, 1, nightTarget, 10);
            helper.assertTrue(ZombieCapHandler.countNearPlayer(level, player) == 5,
                    "Ordinary density must fill the difference at midnight");

            Config.MAX_ZOMBIES_PER_PLAYER.set(100);
            ZombieCapHandler.setPerPlayerCap(100);
            Config.DENSITY_BASE.set(100);
            helper.assertTrue(ZombieDensityController.targetForTime(level, 1) == 100,
                    "The wave-one nighttime target must be 100 when base and cap are 100");
            level.setDayTime(6000);
            helper.assertTrue(ZombieDensityController.targetForTime(level, 1) == 50,
                    "The same wave-one setup must target 50 zombies at noon");
            helper.assertTrue(ZombieDensityController.daytimeTarget(0, 0.5) == 0,
                    "A zero nighttime target must stay zero during the day");
        } finally {
            level.getEntitiesOfClass(InfectedZombie.class, area, zombie -> zombie.getTarget() == player)
                    .forEach(InfectedZombie::discard);
            Config.MAX_ZOMBIES_PER_PLAYER.set(playerLimit);
            Config.MAX_ZOMBIES_PER_WORLD.set(worldLimit);
            Config.DENSITY_BASE.set(densityBase);
            Config.DENSITY_DAY_MULTIPLIER.set(multiplier);
            ZombieCapHandler.setPerPlayerCap(commandLimit);
            ZombieCapHandler.invalidateWorldCount();
            level.setDayTime(originalTime);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s531SpawnMatrix", timeoutTicks = 200)
    public static void measureDensityAtCaps(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1)).offset(512, 0, 0);
        int playerLimit = Config.MAX_ZOMBIES_PER_PLAYER.get();
        int worldLimit = Config.MAX_ZOMBIES_PER_WORLD.get();
        int commandLimit = ZombieCapHandler.getPerPlayerCap();
        Player first = helper.makeMockPlayer(GameType.SURVIVAL);
        Player second = helper.makeMockPlayer(GameType.SURVIVAL);
        List<InfectedZombie> spawned = new ArrayList<>();
        try {
            Config.MAX_ZOMBIES_PER_WORLD.set(0);
            positionOnSurface(level, first, origin);
            for (int separation : new int[] {0, 8, 320}) {
                if (separation != 0) {
                    positionOnSurface(level, second, origin.offset(separation, 0, 0));
                }
                List<Player> players = separation == 0 ? List.of(first) : List.of(first, second);
                AABB area = new AABB(origin).expandTowards(separation, 0, 0).inflate(128);
                for (int wave : new int[] {1, 6}) {
                    for (int cap : new int[] {0, 10, 50, 100}) {
                        Config.MAX_ZOMBIES_PER_PLAYER.set(cap);
                        ZombieCapHandler.setPerPlayerCap(cap);
                        int target = ZombieDensityController.targetFor(wave);
                        int before = ZombieCapHandler.countInWorld(level);
                        for (int pass = 0; pass < 60; pass++) {
                            int budget = Config.SPAWN_BATCH_MAX_PER_TICK.get();
                            for (Player player : players) {
                                budget = ZombieDensityController.topUpFor(level, player, wave, target, budget);
                            }
                        }
                        spawned.addAll(level.getEntitiesOfClass(InfectedZombie.class, area));
                        int nearFirst = ZombieCapHandler.countNearPlayer(level, first);
                        int nearSecond = separation == 0 ? 0 : ZombieCapHandler.countNearPlayer(level, second);
                        int expected = cap == 0 ? target : Math.min(target, cap);
                        int expectedWorldDelta = expected * (separation == 320 ? 2 : 1);
                        String scenario = "wave=" + wave + " cap=" + cap + " separation=" + separation;
                        helper.assertTrue(nearFirst == expected && (separation == 0 || nearSecond == expected),
                                scenario + ": expected " + expected + " per player, got " + nearFirst + "/" + nearSecond);
                        helper.assertTrue(ZombieCapHandler.countInWorld(level) - before == expectedWorldDelta,
                                scenario + ": unexpected world count");
                        double nearestMin = Double.POSITIVE_INFINITY;
                        double nearestMax = 0;
                        int within32 = 0;
                        for (InfectedZombie zombie : spawned) {
                            Player targetPlayer = (Player) zombie.getTarget();
                            helper.assertTrue(players.contains(targetPlayer), scenario + ": missing spawn target");
                            double horizontal = Math.hypot(zombie.getX() - targetPlayer.getX(),
                                    zombie.getZ() - targetPlayer.getZ());
                            helper.assertTrue(horizontal >= 12.0 && horizontal <= 40.0,
                                    scenario + ": spawn outside the controller ring: " + horizontal);
                            double nearest = players.stream().mapToDouble(zombie::distanceTo).min().orElseThrow();
                            nearestMin = Math.min(nearestMin, nearest);
                            nearestMax = Math.max(nearestMax, nearest);
                            if (nearest <= 32) {
                                within32++;
                            }
                        }
                        Outbreak.LOGGER.info("[SpawnMatrix] {} target={} near128={}/{} near32={} worldDelta={} nearest3d={}..{}",
                                scenario, target, nearFirst, nearSecond, within32, spawned.size(), nearestMin, nearestMax);
                        spawned.forEach(InfectedZombie::discard);
                        spawned.clear();
                    }
                }
            }
        } finally {
            spawned.forEach(InfectedZombie::discard);
            Config.MAX_ZOMBIES_PER_PLAYER.set(playerLimit);
            Config.MAX_ZOMBIES_PER_WORLD.set(worldLimit);
            ZombieCapHandler.setPerPlayerCap(commandLimit);
        }
        helper.succeed();
    }

    private static void positionOnSurface(ServerLevel level, Player player, BlockPos pos) {
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                level.getChunk((pos.getX() >> 4) + dx, (pos.getZ() >> 4) + dz);
            }
        }
        int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                pos.getX(), pos.getZ());
        player.setPos(pos.getX() + 0.5, y, pos.getZ() + 0.5);
    }
}
