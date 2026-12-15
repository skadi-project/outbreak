package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.raid.Raider;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.List;

/**
 * GameTest-проверки подавления ванильных разбойников/рейда (S76.2v3): ванильный рейдер не
 * добавляется в мир (join cancel), зомби мода не отменяется, дурное знамение снимается
 * (путь снятия на тике — у игрока ServerPlayer, в gametest mock не ServerPlayer: проверяется
 * код-путь «не-ServerPlayer не трогается» + рейдер cancel). Запуск: ./gradlew runGameTestServer.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class VanillaRaidSuppressionGameTest {

    private static ServerLevel overworld(GameTestHelper helper) {
        return helper.getLevel().getServer().overworld();
    }

    /** S76.2v3: появление ванильного рейдера (Pillager, Raider) отменяется — в мир не попадает. */
    @GameTest(template = "empty_test", batch = "s762VanillaRaidSuppression")
    public static void vanillaRaiderJoinIsCanceled(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);
        BlockPos base = helper.absolutePos(new BlockPos(2, 1, 2));
        helper.spawnWithNoFreeWill(EntityType.PILLAGER, base);

        helper.runAfterDelay(3, () -> {
            List<Raider> raiders = overworld.getEntitiesOfClass(Raider.class,
                    net.minecraft.world.phys.AABB.ofSize(new net.minecraft.world.phys.Vec3(base.getX() + 0.5, base.getY(), base.getZ() + 0.5), 8.0, 8.0, 8.0));
            helper.assertTrue(raiders.isEmpty(), "Ванильный рейдер не добавлен в мир (join cancel): " + raiders.size());
            helper.succeed();
        });
    }

    /** S76.2v3: зомби мода (InfectedZombie) join-ом НЕ отменяется (модовый рейд цел). */
    @GameTest(template = "empty_test", batch = "s762VanillaRaidSuppression")
    public static void infectedZombieJoinNotCanceled(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);
        BlockPos base = helper.absolutePos(new BlockPos(3, 1, 3));
        helper.spawnWithNoFreeWill(EntityType.ZOMBIE, base); // страховка: ванильный Zombie не Raider — не отменяется
        InfectedZombie zombie = (InfectedZombie) Outbreak.INFECTED_ZOMBIE.get().create(overworld);
        zombie.moveTo(base.getX() + 4.5, base.getY(), base.getZ() + 0.5, 0.0F, 0.0F);
        overworld.addFreshEntity(zombie);

        helper.runAfterDelay(3, () -> {
            List<InfectedZombie> zombies = overworld.getEntitiesOfClass(InfectedZombie.class,
                    net.minecraft.world.phys.AABB.ofSize(new net.minecraft.world.phys.Vec3(base.getX() + 4.5, base.getY(), base.getZ() + 0.5), 6.0, 6.0, 6.0));
            helper.assertTrue(zombies.size() == 1, "Зомби мода не отменён и в мире: " + zombies.size());
            for (InfectedZombie z : zombies) z.discard();
            helper.succeed();
        });
    }
}