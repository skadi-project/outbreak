package com.skadiproject.outbreak;

import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.mojang.authlib.GameProfile;
import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class PenConversionGameTest {

    @GameTest(template = "empty_test", batch = "s581AnimalEgg")
    public static void animalEggsDoNotTriggerConversionOnWaveThree(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos cell = new BlockPos(2, 1, 2);
        helper.setBlock(cell, Blocks.AIR);
        helper.setBlock(cell.above(), Blocks.AIR);
        BlockPos absoluteCell = helper.absolutePos(cell);
        var area = new AABB(absoluteCell);
        var state = WaveState.get(level);
        int oldWave = state.getWave();
        boolean oldInfectAnimals = Config.INFECT_ANIMALS.get();
        Cow eggCow = null;
        Cow dispenserCow = null;
        try {
            state.setWaveSilent(level, 3);
            Config.INFECT_ANIMALS.set(true);
            eggCow = EntityType.COW.spawn(level, absoluteCell, MobSpawnType.SPAWN_EGG);
            dispenserCow = EntityType.COW.spawn(level, absoluteCell, MobSpawnType.DISPENSER);
            helper.assertTrue(eggCow != null && dispenserCow != null, "Both spawn paths must create animals");
            drain(level);
            helper.assertTrue(level.getEntity(eggCow.getUUID()) == eggCow
                            && level.getEntity(dispenserCow.getUUID()) == dispenserCow
                            && level.getEntitiesOfClass(InfectedZombie.class, area).isEmpty(),
                    "Animal eggs must spawn ordinary animals on wave three, including via a dispenser");
        } finally {
            if (eggCow != null) eggCow.discard();
            if (dispenserCow != null) dispenserCow.discard();
            level.getEntitiesOfClass(InfectedZombie.class, area).forEach(Entity::discard);
            state.setWaveSilent(level, oldWave);
            Config.INFECT_ANIMALS.set(oldInfectAnimals);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s581WaveConversion")
    public static void existingAnimalConvertsWithZeroDaytimeTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pen = new BlockPos(2, 1, 2);
        helper.setBlock(pen.below(), Blocks.STONE);
        helper.setBlock(pen, Blocks.AIR);
        helper.setBlock(pen.above(), Blocks.AIR);
        BlockPos absolutePen = helper.absolutePos(pen);
        var area = new AABB(absolutePen);
        var state = WaveState.get(level);
        int oldWave = state.getWave();
        long oldTime = level.getDayTime();
        double oldDayMultiplier = Config.DENSITY_DAY_MULTIPLIER.get();
        int oldWorldCap = Config.MAX_ZOMBIES_PER_WORLD.get();
        int oldPlayerCap = Config.MAX_ZOMBIES_PER_PLAYER.get();
        int oldCommandCap = ZombieCapHandler.getPerPlayerCap();
        boolean oldInfectAnimals = Config.INFECT_ANIMALS.get();
        var player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "PenTest"), ClientInformation.createDefault());
        var cow = EntityType.COW.create(level);
        var filler = new InfectedZombie(level);
        try {
            state.setWaveSilent(level, 1);
            Config.INFECT_ANIMALS.set(true);
            Config.DENSITY_DAY_MULTIPLIER.set(0.0);
            level.setDayTime(6000);
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            ZombieCapHandler.setPerPlayerCap(0);
            Config.MAX_ZOMBIES_PER_WORLD.set(0);
            Vec3 inside = Vec3.atBottomCenterOf(absolutePen);
            player.setPos(inside.add(0, 0, 4));
            level.players().add(player);
            cow.setPos(inside);
            cow.setCustomName(Component.literal("Wave cow"));
            helper.assertTrue(level.addFreshEntity(cow), "Cow must already be in the pen before wave two");
            filler.setPos(inside.add(0, 0, 2));
            helper.assertTrue(level.addFreshEntity(filler), "A filler zombie must occupy a slot");
            ZombieCapHandler.invalidateWorldCount();
            Config.MAX_ZOMBIES_PER_WORLD.set(ZombieCapHandler.countInWorld(level));

            state.setWaveSilent(level, 2);
            helper.assertTrue(ZombieDensityController.ordinaryTargetReached(level),
                    "The daytime target must block ordinary spawning throughout this scenario");
            var replacer = new ExistingMobReplacer();
            replacer.onWaveStart(level, 2);
            drain(level);
            helper.assertTrue(level.getEntity(cow.getUUID()) == cow && cow.isAlive(),
                    "A full world cap must preserve the original animal");

            Config.MAX_ZOMBIES_PER_WORLD.set(0);
            replacer.onWaveStart(level, 2);
            drain(level);
            var replacements = level.getEntitiesOfClass(InfectedZombie.class, area);
            helper.assertTrue(cow.isRemoved() && replacements.size() == 1
                            && replacements.getFirst().getOrigin() == MobOrigins.COW
                            && replacements.getFirst().position().equals(inside),
                    "With world capacity available, a zero daytime target must not block pen conversion");
        } finally {
            cow.discard();
            filler.discard();
            level.getEntitiesOfClass(InfectedZombie.class, area).forEach(Entity::discard);
            level.players().remove(player);
            state.setWaveSilent(level, oldWave);
            level.setDayTime(oldTime);
            Config.DENSITY_DAY_MULTIPLIER.set(oldDayMultiplier);
            Config.MAX_ZOMBIES_PER_WORLD.set(oldWorldCap);
            Config.MAX_ZOMBIES_PER_PLAYER.set(oldPlayerCap);
            ZombieCapHandler.setPerPlayerCap(oldCommandCap);
            Config.INFECT_ANIMALS.set(oldInfectAnimals);
            ZombieCapHandler.invalidateWorldCount();
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s581Pen")
    public static void conversionUsesCurrentPositionAndSurvivesReload(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = new BlockPos(2, 1, 2);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                helper.setBlock(center.offset(dx, -1, dz), Blocks.STONE);
                if (dx != 0 || dz != 0) {
                    helper.setBlock(center.offset(dx, 0, dz), Blocks.OAK_FENCE);
                }
            }
        }
        Vec3 inside = Vec3.atBottomCenterOf(helper.absolutePos(center));
        var area = new AABB(helper.absolutePos(center)).inflate(1, 1, 1);
        var state = WaveState.get(level.getServer().overworld());
        int oldWave = state.getWave();
        boolean oldInfectAnimals = Config.INFECT_ANIMALS.get();
        var original = EntityType.COW.create(level);
        var reloaded = EntityType.COW.create(level);
        var reloadedZombie = Outbreak.INFECTED_ZOMBIE.get().create(level);
        try {
            state.setWaveSilent(level, 1);
            Config.INFECT_ANIMALS.set(true);
            original.setPos(inside.add(0, 0, 2));
            original.setCustomName(Component.literal("Pen cow"));
            original.setCustomNameVisible(true);
            original.setBaby(true);
            helper.assertTrue(level.addFreshEntity(original), "Cow must join before the wave changes");
            state.setWaveSilent(level, 2);
            MobReplacementHandler.queueExisting(original, level);
            original.setPos(inside);
            var savedOriginal = original.saveWithoutId(new CompoundTag());
            original.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            drain(level);
            helper.assertTrue(level.getEntitiesOfClass(InfectedZombie.class, area).isEmpty(),
                    "A queued conversion must not run on an unloaded animal");

            reloaded.load(savedOriginal);
            level.addLegacyChunkEntities(Stream.of(reloaded));
            MobReplacementHandler.queueExisting(reloaded, level);
            drain(level);

            var replacements = level.getEntitiesOfClass(InfectedZombie.class, area);
            helper.assertTrue(reloaded.isRemoved() && replacements.size() == 1,
                    "Reload and duplicate processing must produce exactly one replacement");
            var zombie = replacements.getFirst();
            helper.assertTrue(zombie.position().equals(inside), "Replacement must stay at the cow's position inside the pen");
            var savedZombie = zombie.saveWithoutId(new CompoundTag());
            zombie.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            reloadedZombie.load(savedZombie);
            level.addLegacyChunkEntities(Stream.of(reloadedZombie));
            helper.assertTrue(level.getEntity(reloadedZombie.getUUID()) == reloadedZombie
                            && MobOrigins.typeFor(reloadedZombie.getOrigin()) == EntityType.COW
                            && reloadedZombie.isPersistenceRequired() && reloadedZombie.isBaby()
                            && Component.literal("Pen cow").equals(reloadedZombie.getCustomName())
                            && reloadedZombie.isCustomNameVisible(),
                    "Reloading must preserve the original species for curing, name, age and persistence");
        } finally {
            original.discard();
            reloaded.discard();
            reloadedZombie.discard();
            level.getEntitiesOfClass(InfectedZombie.class, area).forEach(Entity::discard);
            state.setWaveSilent(level, oldWave);
            Config.INFECT_ANIMALS.set(oldInfectAnimals);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s581PenRejected")
    public static void rejectedConversionLeavesOriginalInPen(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos center = new BlockPos(2, 1, 2);
        Vec3 inside = Vec3.atBottomCenterOf(helper.absolutePos(center));
        var area = new AABB(helper.absolutePos(center)).inflate(1, 1, 1);
        var state = WaveState.get(level.getServer().overworld());
        int oldWave = state.getWave();
        var chicken = EntityType.CHICKEN.create(level);
        boolean[] joinRejected = {false};
        Consumer<EntityJoinLevelEvent> reject = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof InfectedZombie zombie
                    && zombie.getOrigin() == MobOrigins.CHICKEN && inside.equals(zombie.position())) {
                joinRejected[0] = true;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(reject);
        try {
            state.setWaveSilent(level, 1);
            chicken.setPos(inside.add(0, 0, 2));
            helper.assertTrue(level.addFreshEntity(chicken), "Chicken must join before conversion");
            helper.setBlock(center.above(), Blocks.STONE);
            MobReplacementHandler.queueExisting(chicken, level);
            chicken.setPos(inside);
            drain(level);
            helper.assertTrue(chicken.isAlive() && !joinRejected[0]
                            && level.getEntitiesOfClass(InfectedZombie.class, area).isEmpty(),
                    "A low roof must block the replacement at the chicken's current position");

            helper.setBlock(center.above(), Blocks.AIR);
            MobReplacementHandler.forceInfect(chicken, level);
            drain(level);
            helper.assertTrue(joinRejected[0] && level.getEntity(chicken.getUUID()) == chicken
                            && chicken.isAlive() && chicken.position().equals(inside)
                            && level.getEntitiesOfClass(InfectedZombie.class, area).isEmpty(),
                    "A canceled spawn must preserve the same live animal at its original position");
        } finally {
            NeoForge.EVENT_BUS.unregister(reject);
            chicken.discard();
            level.getEntitiesOfClass(InfectedZombie.class, area).forEach(Entity::discard);
            state.setWaveSilent(level, oldWave);
        }
        helper.succeed();
    }

    private static void drain(ServerLevel level) {
        MobReplacementHandler.onServerTickPost(new ServerTickEvent.Post(() -> true, level.getServer()));
    }
}
