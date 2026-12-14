package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.skadiproject.outbreak.entity.InfectedZombie;
import net.minecraft.commands.CommandSource;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class SpawnDensityMatrixGameTest {

    @GameTest(template = "empty_test", batch = "s572CapCommand")
    public static void worldCapCommandDoesNotClipWaveTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var state = WaveState.get(level);
        int previousWave = state.getWave();
        int previousDay = state.getDay();
        long previousTime = level.getDayTime();
        int previousCap = ZombieLimits.perWorld();
        var server = level.getServer();
        var players = List.of(
                new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "DensityFirst"),
                        ClientInformation.createDefault()),
                new ServerPlayer(server, level, new GameProfile(UUID.randomUUID(), "DensitySecond"),
                        ClientInformation.createDefault()));
        var output = new ArrayList<String>();
        var source = server.createCommandSourceStack().withSource(new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                output.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        });

        try {
            state.setWaveSilent(level, 1);
            state.setDay(10);
            level.setDayTime(258000);
            level.players().add(players.getFirst());
            server.getCommands().performPrefixedCommand(source, "outbreak cap 25");
            helper.assertTrue(ZombieLimits.perWorldBudget() == 25, "The command must set the world limit to 25");
            server.getCommands().performPrefixedCommand(source, "outbreak cap");
            assertCapOutput(helper, output, 1, 100, "25");

            state.setDay(19);
            output.clear();
            server.getCommands().performPrefixedCommand(source, "outbreak cap");
            assertCapOutput(helper, output, 1, 190, "25");

            level.players().add(players.getLast());
            output.clear();
            server.getCommands().performPrefixedCommand(source, "outbreak cap");
            assertCapOutput(helper, output, 2, 380, "25");

            output.clear();
            server.getCommands().performPrefixedCommand(source, "outbreak cap 0");
            helper.assertTrue(ZombieLimits.perWorldBudget() == Integer.MAX_VALUE,
                    "Setting zero must remove the world limit");
            server.getCommands().performPrefixedCommand(source, "outbreak cap");
            assertCapOutput(helper, output, 2, 380, "∞");
        } finally {
            level.players().removeAll(players);
            state.setWaveSilent(level, previousWave);
            state.setDay(previousDay);
            level.setDayTime(previousTime);
            server.getCommands().performPrefixedCommand(source, "outbreak cap " + previousCap);
        }
        helper.succeed();
    }

    private static void assertCapOutput(GameTestHelper helper, List<String> output,
            int players, int target, String cap) {
        helper.assertTrue(output.stream().anyMatch(message -> message.contains("Players counted for spawning: " + players + "\n")
                        && message.contains("Ordinary spawn target: " + target + "\n")
                        && message.contains("Max zombies in world: " + cap + "\n")),
                "Expected player count " + players + ", spawn target " + target + " and world cap " + cap
                        + "; got " + output);
    }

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
        int densityBase = Config.DENSITY_WAVE_START.get();
        double multiplier = Config.DENSITY_DAY_MULTIPLIER.get();
        try {
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            ZombieCapHandler.setPerPlayerCap(0);
            Config.DENSITY_WAVE_START.set(100);
            Config.DENSITY_DAY_MULTIPLIER.set(0.5);
            positionOnSurface(level, player, origin);
            level.setDayTime(6000);
            helper.assertTrue(ZombieDensityController.targetForTime(level, 0, 0, 1) == 0,
                    "Ordinary density must not spawn before wave one");
            int before = ZombieCapHandler.countInWorld(level);
            Config.MAX_ZOMBIES_PER_WORLD.set(before + 3);
            int dayTarget = ZombieDensityController.targetForTime(level, 1, 0, 1);
            helper.assertTrue(dayTarget == 50, "A world cap must leave the daytime target at 50");
            int dayBudget = ZombieDensityController.spawnBudget(dayTarget, before, 10, ZombieLimits.perWorldBudget());
            ZombieDensityController.replenish(level, List.of(player), 1, dayTarget, before, dayBudget, 0);
            helper.assertTrue(ZombieCapHandler.countNearPlayer(level, player) == 3,
                    "Ordinary density must spawn three zombies when the world has three free places at noon");

            level.setDayTime(18000);
            int nightTarget = ZombieDensityController.targetForTime(level, 1, 0, 1);
            helper.assertTrue(nightTarget == 100, "The nighttime target stays at 100 with a world cap");
            helper.assertTrue(ZombieDensityController.targetForTime(level, 1, 9, 2) == 380,
                    "Two players double the target on the last day of wave one");
            Config.MAX_ZOMBIES_PER_WORLD.set(before + 5);
            int nightBudget = ZombieDensityController.spawnBudget(nightTarget, before + 3, 10, ZombieLimits.perWorldBudget());
            ZombieDensityController.replenish(level, List.of(player), 1, nightTarget, before + 3, nightBudget, 0);
            helper.assertTrue(ZombieCapHandler.countNearPlayer(level, player) == 5,
                    "Ordinary density must fill the two extra places at midnight");
            helper.assertTrue(ZombieDensityController.daytimeTarget(5, 0.5) == 3,
                    "Half of an odd target rounds up");
            helper.assertTrue(ZombieDensityController.daytimeTarget(0, 0.5) == 0,
                    "A zero nighttime target must stay zero during the day");
        } finally {
            level.getEntitiesOfClass(InfectedZombie.class, area, zombie -> zombie.getTarget() == player)
                    .forEach(InfectedZombie::discard);
            Config.MAX_ZOMBIES_PER_PLAYER.set(playerLimit);
            Config.MAX_ZOMBIES_PER_WORLD.set(worldLimit);
            Config.DENSITY_WAVE_START.set(densityBase);
            Config.DENSITY_DAY_MULTIPLIER.set(multiplier);
            ZombieCapHandler.setPerPlayerCap(commandLimit);
            ZombieCapHandler.invalidateWorldCount();
            level.setDayTime(originalTime);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s571SharedDensity", timeoutTicks = 200)
    public static void playersShareOneScaledSpawnBudget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos origin = helper.absolutePos(new BlockPos(1, 1, 1)).offset(0, 0, -512);
        Player first = helper.makeMockPlayer(GameType.SURVIVAL);
        Player second = helper.makeMockPlayer(GameType.SURVIVAL);
        int playerLimit = Config.MAX_ZOMBIES_PER_PLAYER.get();
        int worldLimit = Config.MAX_ZOMBIES_PER_WORLD.get();
        int commandLimit = ZombieCapHandler.getPerPlayerCap();
        AABB area = new AABB(origin).inflate(ZombieDensityController.COUNT_RADIUS);
        try {
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            Config.MAX_ZOMBIES_PER_WORLD.set(0);
            ZombieCapHandler.setPerPlayerCap(0);
            positionOnSurface(level, first, origin);
            second.setPos(first.getX() + 8, first.getY(), first.getZ());
            List<Player> players = List.of(first, second);
            int before = ZombieCapHandler.countInWorld(level);
            int solo = ZombieDensityController.nighttimeTarget(1, 0, 1, before + 2, 100);
            int duo = ZombieDensityController.nighttimeTarget(1, 0, players.size(), before + 2, 100);
            Config.MAX_ZOMBIES_PER_WORLD.set(before + 3);
            int budget = ZombieDensityController.spawnBudget(duo, before, 4, ZombieLimits.perWorldBudget());
            ZombieDensityController.replenish(level, players, 1, duo, before, budget, 0);
            int present = ZombieCapHandler.countInWorld(level);
            helper.assertTrue(present == before + 3, "The world cap must bound the combined batch");
            helper.assertTrue(present > solo, "Overlapping player areas must support the higher shared target");
            Config.MAX_ZOMBIES_PER_WORLD.set(0);
            int nextBudget = ZombieDensityController.spawnBudget(duo, present, 1, ZombieLimits.perWorldBudget());
            ZombieDensityController.replenish(level, players, 1, duo, present, nextBudget, 1);
            helper.assertTrue(ZombieCapHandler.countInWorld(level) == present + 1,
                    "Removing the cap must allow the next batch without changing the target");
            helper.assertTrue(level.getEntitiesOfClass(InfectedZombie.class, area).stream()
                    .anyMatch(zombie -> zombie.getTarget() == second), "The second player must receive their turn");
        } finally {
            level.getEntitiesOfClass(InfectedZombie.class, area,
                    zombie -> zombie.getTarget() == first || zombie.getTarget() == second)
                    .forEach(InfectedZombie::discard);
            Config.MAX_ZOMBIES_PER_PLAYER.set(playerLimit);
            Config.MAX_ZOMBIES_PER_WORLD.set(worldLimit);
            ZombieCapHandler.setPerPlayerCap(commandLimit);
            ZombieCapHandler.invalidateWorldCount();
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
                        int target = ZombieDensityController.nighttimeTarget(wave, 0, 1, 20, 6);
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
