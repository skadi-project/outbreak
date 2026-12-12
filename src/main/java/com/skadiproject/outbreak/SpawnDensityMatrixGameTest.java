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
