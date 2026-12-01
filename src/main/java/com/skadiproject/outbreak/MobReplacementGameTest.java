package com.skadiproject.outbreak;

import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки замены мобов (S3.2).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 * Сервер GameTest работает в Верхнем мире, поэтому замена (только
 * для Верхнего мира) в тестах активна.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class MobReplacementGameTest {

    private static void setWaveOne(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 1);
    }

    private static AABB bounds(GameTestHelper helper) {
        BlockPos base = helper.absolutePos(new BlockPos(0, 0, 0));
        return new AABB(base).inflate(8.0);
    }

    /**
     * На волне 1 враждебный моб (крипер) не остаётся живым:
     * при добавлении в мир он отменяется и заменяется на InfectedZombie
     * с origin крипера и его характеристиками.
     */
    @GameTest(template = "empty_test", batch = "s32Replace")
    public static void hostileMobReplacedByInfectedZombie(GameTestHelper helper) {
        setWaveOne(helper);
        Creeper original = helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));
        double creeperHealth = original.getMaxHealth();
        double creeperSpeed = original.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue();

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<Creeper> creepers = helper.getLevel().getEntitiesOfClass(Creeper.class, box);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(creepers.isEmpty(), "Крипер остался жив — замена не сработала");
            helper.assertFalse(zombies.isEmpty(), "InfectedZombie не появился после замены");
            if (!zombies.isEmpty()) {
                InfectedZombie zombie = zombies.get(0);
                helper.assertTrue(zombie.getOrigin() == MobOrigins.CREEPER,
                        "origin должен быть CREEPER (" + MobOrigins.CREEPER + "), получен " + zombie.getOrigin());
                helper.assertTrue(Math.abs(zombie.getMaxHealth() - creeperHealth) < 0.001,
                        "здоровье должно быть скопировано у крипера (" + creeperHealth + "), получено " + zombie.getMaxHealth());
                helper.assertTrue(Math.abs(zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue() - creeperSpeed) < 0.001,
                        "скорость должна быть скопирована у крипера (" + creeperSpeed + ")");
            }
            helper.succeed();
        });
    }

    /**
     * Боссы из конфига (Иссушитель) не появляются: добавление отменяется,
     * InfectedZombie вместо них не спавнится.
     */
    @GameTest(template = "empty_test", batch = "s32Boss")
    public static void bossRemovedAtAnyWave(GameTestHelper helper) {
        // Боссы удаляются на любой волне, поэтому сбрасываем волну в 0
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 0);

        helper.spawn(EntityType.WITHER, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<WitherBoss> withers = helper.getLevel().getEntitiesOfClass(WitherBoss.class, box);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(withers.isEmpty(), "Иссушитель должен быть удалён");
            helper.assertTrue(zombies.isEmpty(), "Вместо удалённого босса не должно быть InfectedZombie");
            helper.succeed();
        });
    }

    /**
     * На волне 0 (тихий период) враждебные мобы не заменяются.
     */
    @GameTest(template = "empty_test", batch = "s32WaveZero")
    public static void waveZeroKeepsHostileMobs(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 0);

        helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<Creeper> creepers = helper.getLevel().getEntitiesOfClass(Creeper.class, box);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(!creepers.isEmpty(), "На волне 0 крипер должен остаться");
            helper.assertTrue(zombies.isEmpty(), "На волне 0 InfectedZombie не должен появляться");
            helper.succeed();
        });
    }

    /**
     * InfectedZombie, уже находящийся в мире, повторно не заменяется (нет рекурсии).
     */
    @GameTest(template = "empty_test", batch = "s32NoRecursion")
    public static void infectedZombieNotReplacedAgain(GameTestHelper helper) {
        setWaveOne(helper);
        helper.spawnWithNoFreeWill(Outbreak.INFECTED_ZOMBIE.get(), new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(!zombies.isEmpty(), "InfectedZombie должен остаться в мире");
            helper.succeed();
        });
    }

    /**
     * S3.3: существующий моб в загруженном чанке заменяется при старте волны 1
     * (спавн на волне 0, затем переход к волне 1).
     */
    @GameTest(template = "empty_test", batch = "s33Existing")
    public static void existingMobReplacedOnWaveStart(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        // Тихий период: крипер живёт как обычный моб
        WaveState.get(overworld).setWave(overworld, 0);
        Creeper original = helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));
        double creeperHealth = original.getMaxHealth();
        double creeperSpeed = original.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue();

        // Старт волны 1: ExistingMobReplacer заменяет существующих враждебных мобов
        WaveState.get(overworld).setWave(overworld, 1);

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<Creeper> creepers = helper.getLevel().getEntitiesOfClass(Creeper.class, box);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(creepers.isEmpty(), "Существующий крипер должен быть заменён при старте волны 1");
            helper.assertFalse(zombies.isEmpty(), "InfectedZombie не появился при старте волны 1");
            if (!zombies.isEmpty()) {
                InfectedZombie zombie = zombies.get(0);
                helper.assertTrue(zombie.getOrigin() == MobOrigins.CREEPER,
                        "origin должен быть CREEPER, получен " + zombie.getOrigin());
                helper.assertTrue(Math.abs(zombie.getMaxHealth() - creeperHealth) < 0.001,
                        "здоровье должно быть скопировано у крипера");
                helper.assertTrue(Math.abs(zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue() - creeperSpeed) < 0.001,
                        "скорость должна быть скопирована у крипера");
            }
            helper.succeed();
        });
    }
}
