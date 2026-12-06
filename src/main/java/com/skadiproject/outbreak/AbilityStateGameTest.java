package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest состояния способности (S14.4).
 *
 * <p>Проверяется: начальное состояние NONE, установка состояния из реальных
 * способностей, автоматический сброс по таймеру, корректное чтение
 * старых миров, где поля в NBT ещё нет.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class AbilityStateGameTest {

    private static InfectedZombie spawn(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        InfectedZombie zombie = new InfectedZombie(helper.getLevel());
        zombie.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);
        return zombie;
    }

    @GameTest(template = "empty_test", batch = "s144Ability")
    public void startsAsNone(GameTestHelper helper) {
        InfectedZombie zombie = spawn(helper);
        helper.assertTrue(zombie.getAbilityState() == AbilityState.NONE,
                "новый зомби должен быть в состоянии NONE, получено " + zombie.getAbilityState());
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s144Ability")
    public void setAndReadState(GameTestHelper helper) {
        InfectedZombie zombie = spawn(helper);
        for (AbilityState state : AbilityState.values()) {
            zombie.setAbilityState(state, 100);
            helper.assertTrue(zombie.getAbilityState() == state,
                    "ожидалось " + state + ", получено " + zombie.getAbilityState());
        }
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s144Ability")
    public void stateResetsToNone(GameTestHelper helper) {
        InfectedZombie zombie = spawn(helper);
        zombie.setAbilityState(AbilityState.SPIT, 2);
        helper.assertTrue(zombie.getAbilityState() == AbilityState.SPIT, "состояние не установилось");
        // Прокручиваем тики зомби вручную: 3 тика больше таймера 2
        zombie.tick();
        zombie.tick();
        zombie.tick();
        helper.assertTrue(zombie.getAbilityState() == AbilityState.NONE,
                "состояние должно сброситься в NONE, получено " + zombie.getAbilityState());
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s144Ability")
    public void longStateSurvivesFewTicks(GameTestHelper helper) {
        InfectedZombie zombie = spawn(helper);
        zombie.setAbilityState(AbilityState.BUILD, 30);
        zombie.tick();
        helper.assertTrue(zombie.getAbilityState() == AbilityState.BUILD,
                "состояние с большим таймером не должно сбрасываться сразу");
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s144Ability")
    public void spitSetsState(GameTestHelper helper) {
        InfectedZombie zombie = spawn(helper);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        // Ставим игрока рядом, чтобы плевок сработал
        player.moveTo(zombie.getX() + 2, zombie.getY(), zombie.getZ());
        VariantAbilities.spit(zombie, player);
        helper.assertTrue(zombie.getAbilityState() == AbilityState.SPIT,
                "плевок должен ставить SPIT, получено " + zombie.getAbilityState());
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s144Ability")
    public void screamSetsState(GameTestHelper helper) {
        InfectedZombie zombie = spawn(helper);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.moveTo(zombie.getX() + 2, zombie.getY(), zombie.getZ());
        VariantAbilities.scream(zombie, player);
        helper.assertTrue(zombie.getAbilityState() == AbilityState.SCREAM,
                "крик должен ставить SCREAM, получено " + zombie.getAbilityState());
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s144Ability")
    public void oldSaveWithoutFieldLoads(GameTestHelper helper) {
        // Мир 1.0: в NBT нет ключа AbilityState — зомби читается как NONE.
        InfectedZombie zombie = spawn(helper);
        zombie.setAbilityState(AbilityState.BREAK, 100);
        CompoundTag tag = new CompoundTag();
        zombie.saveWithoutId(tag);
        helper.assertTrue(!tag.contains("AbilityState"),
                "состояние способности не должно попадать в NBT (мир 1.0 остаётся совместимым)");

        InfectedZombie loaded = new InfectedZombie(helper.getLevel());
        loaded.load(tag);
        helper.assertTrue(loaded.getAbilityState() == AbilityState.NONE,
                "после загрузки состояние должно быть NONE, получено " + loaded.getAbilityState());
        loaded.discard();
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s144Ability")
    public void unknownNameIsNone(GameTestHelper helper) {
        helper.assertTrue(AbilityState.byName("не_существует") == AbilityState.NONE,
                "неизвестное имя должно давать NONE");
        helper.assertTrue(AbilityState.byName(null) == AbilityState.NONE, "null должен давать NONE");
        helper.assertTrue(AbilityState.byName("SPIT") == AbilityState.SPIT,
                "имя SPIT должно разбираться");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s144Ability")
    public void onlyImplementedStatesExist(GameTestHelper helper) {
        // В коде 1.0 нет способностей CALL, STOMP, RAISE, поэтому их нет и в enum.
        String[] expected = {"NONE", "SPIT", "SCREAM", "BREAK", "BUILD", "CLIMB"};
        helper.assertTrue(AbilityState.values().length == expected.length,
                "ожидалось " + expected.length + " состояний, получено " + AbilityState.values().length);
        for (String name : expected) {
            helper.assertTrue(AbilityState.byName(name) != AbilityState.NONE || name.equals("NONE"),
                    "состояние " + name + " должно существовать");
        }
        helper.succeed();
    }
}
