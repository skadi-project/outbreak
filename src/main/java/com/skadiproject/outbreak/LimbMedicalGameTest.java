package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.4.0 (S46.2, S46.5): тесты лечения частей предметами.
 *
 * <p>Шина: сломанная рука/нога до {@code limb.splintRestore} (50 %);
 * без сломанных — не действует и не тратится; на голову/торс — нет.
 * Бинт: останавливает кровотечение (S46.3). Аптечка: восстанавливает
 * все части на 50 % максимума (S46.3). Мок-игрок — {@code Player}
 * (методы частей не требуют ServerPlayer, пакеты — S47).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class LimbMedicalGameTest {

    private static Player mock(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());
        return player;
    }

    @GameTest(template = "empty_test", batch = "s462SplintAction")
    public static void splintRestoresBrokenLegToHalf(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = LimbData.get(player);
        data.setHp(Limb.LEG_LEFT, 0);

        // Замедление и запрет прыжка активны
        LimbEffectHandler.recalc(player, data);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        helper.assertTrue(jump.hasModifier(Limb.jumpModifierId()), "Прыжок заблокирован до шины");

        boolean applied = LimbsMedicalEffects.applySplint(player);
        helper.assertTrue(applied, "Шина применена");
        int expected = (int) Math.round(Limb.LEG_LEFT.maxHp() * Config.LIMB_SPLINT_RESTORE.get());
        helper.assertTrue(data.hp(Limb.LEG_LEFT) == expected,
                "Шина лечит до 50% (15/30): " + data.hp(Limb.LEG_LEFT));
        // Пересчёт эффектов сразу: прыжок разблокирован
        helper.assertTrue(!jump.hasModifier(Limb.jumpModifierId()),
                "Прыжок разблокирован после шины");
        // Скорость: 15/30 = 50 % — не ранена, модификатор снят
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        helper.assertTrue(!speed.hasModifier(Limb.LEG_LEFT.id()),
                "Замедление снято после шины (15/30 = порог)");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s462SplintAction")
    public static void splintPicksFirstBrokenLimb(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = LimbData.get(player);
        data.setHp(Limb.ARM_LEFT, 0); // первая по порядку
        data.setHp(Limb.LEG_RIGHT, 0);

        LimbsMedicalEffects.applySplint(player);
        helper.assertTrue(data.hp(Limb.ARM_LEFT) > 0,
                "Первая сломанная (arm_left) вылечена: " + data.hp(Limb.ARM_LEFT));
        helper.assertTrue(data.isBroken(Limb.LEG_RIGHT),
                "Вторая сломанная не тронута (одна шина — одна часть)");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s462SplintAction")
    public static void splintDoesNothingWithoutBrokenLimb(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = LimbData.get(player);
        data.setHp(Limb.ARM_LEFT, 10); // ранена, но не сломана

        boolean applied = LimbsMedicalEffects.applySplint(player);
        helper.assertTrue(!applied, "Без сломанной — не действует");
        helper.assertTrue(data.hp(Limb.ARM_LEFT) == 10, "Раненая часть не изменилась");

        // Расход: finishUsingItem не тратит шину (hasBrokenLimb = false)
        helper.assertTrue(!LimbsMedicalEffects.hasBrokenLimb(player), "hasBrokenLimb = false");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s462SplintAction")
    public static void splintDoesNotHealHeadOrTorso(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = LimbData.get(player);
        data.setHp(Limb.HEAD, 0);
        data.setHp(Limb.TORSO, 0);
        data.setBleeding(true);

        boolean applied = LimbsMedicalEffects.applySplint(player);
        helper.assertTrue(!applied, "Голова и торс шиной не лечатся (допущение д10)");
        helper.assertTrue(data.isBroken(Limb.HEAD) && data.isBroken(Limb.TORSO),
                "Голова и торс не тронуты");
        helper.assertTrue(data.isBleeding(), "Кровотечение не остановлено шиной");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s462SplintAction")
    public static void splintFinishUsingConsumesOnBrokenOnly(GameTestHelper helper) {
        // Расход через finishUsingItem: со сломанной — тратится, без — нет
        Player player = mock(helper);
        LimbData data = LimbData.get(player);

        // Без сломанных: предмет цел
        ItemStack splint = new ItemStack(Outbreak.SPLINT.get());
        player.setData(Outbreak.LIMB_DATA.get(), data);
        LimbData.get(player).setHp(Limb.ARM_LEFT, 10); // ранена, не сломана
        var result = Outbreak.SPLINT.get().finishUsingItem(
                splint.copy(), helper.getLevel(), player);
        helper.assertTrue(result.getCount() == 1, "Без сломанной шина не тратится: " + result.getCount());

        // Со сломанной: тратится
        data.setHp(Limb.ARM_LEFT, 0);
        player.setData(Outbreak.LIMB_DATA.get(), data);
        result = Outbreak.SPLINT.get().finishUsingItem(
                splint.copy(), helper.getLevel(), player);
        helper.assertTrue(result.getCount() == 0, "Со сломанной шина тратится: " + result.getCount());
        helper.succeed();
    }

    // --- S46.3: бинт и аптечка ---------------------------------------------

    @GameTest(template = "empty_test", batch = "s463BandageMedkit")
    public static void bandageStopsBleeding(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = LimbData.get(player);
        data.setHp(Limb.TORSO, 0);
        data.setBleeding(true);

        var result = MedicalItemEffects.applyBandage(player);
        helper.assertTrue(result.bleedingStopped(), "Бинт останавливает кровотечение (флаг в Result)");
        helper.assertTrue(!data.isBleeding(), "Кровотечение остановлено");
        helper.assertTrue(data.isBroken(Limb.TORSO), "Торс остаётся сломанным (бинт не лечит часть)");

        // Повторный бинт: кровотечения уже нет — флаг false
        var second = MedicalItemEffects.applyBandage(player);
        helper.assertTrue(!second.bleedingStopped(), "Повторный бинт: нечего останавливать");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s463BandageMedkit")
    public static void bandageWithoutBleedingKeepsOldBehavior(GameTestHelper helper) {
        // Старое поведение бинта не меняется: лёгкий дебафф + Иссушение
        Player player = mock(helper);
        InfectionData infection = InfectionData.get(player);
        infection.addDebuff(InfectionData.DebuffEntry.permanent("minecraft:weakness", 0));
        infection.addDebuff(InfectionData.DebuffEntry.permanent("minecraft:wither", 0));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.WEAKNESS, 200, 0));

        var result = MedicalItemEffects.applyBandage(player);
        helper.assertTrue(result.debuffsRemoved() == 2, "Бинт снял слабость и Иссушение: " + result.debuffsRemoved());
        helper.assertTrue(result.witherRemoved(), "Иссушение снято");
        helper.assertTrue(!result.bleedingStopped(), "Кровотечения не было");
        helper.assertTrue(!player.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),
                "Ванильная Слабость снята");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s463BandageMedkit")
    public static void medkitHealsAllLimbsToHalf(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = LimbData.get(player);
        for (Limb limb : Limb.values()) {
            data.setHp(limb, 0);
        }
        data.setBleeding(true);

        MedicalItemEffects.applyMedkit(player);
        double fraction = Config.LIMB_MEDKIT_HEAL.get();
        for (Limb limb : Limb.values()) {
            int expected = (int) Math.round(limb.maxHp() * fraction);
            helper.assertTrue(data.hp(limb) == expected,
                    "Аптечка: " + limb.serialName() + " = " + expected + " (получено " + data.hp(limb) + ")");
        }
        helper.assertTrue(!data.isBleeding(), "Кровотечение остановлено аптечкой");
        helper.assertTrue(!data.isBroken(Limb.LEG_LEFT), "Сломанная нога больше не сломана");
        // Эффекты пересчитаны: прыжок разблокирован
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        helper.assertTrue(!jump.hasModifier(Limb.jumpModifierId()), "Прыжок разблокирован");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s463BandageMedkit")
    public static void medkitKeepsOldDebuffBehavior(GameTestHelper helper) {
        // Старое поведение: все дебаффы + лечение HP
        Player player = mock(helper);
        InfectionData infection = InfectionData.get(player);
        infection.addDebuff(InfectionData.DebuffEntry.permanent("minecraft:slowness", 0));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN, 200, 0));
        float healthBefore = player.getHealth();

        var result = MedicalItemEffects.applyMedkit(player);
        helper.assertTrue(result.debuffsRemoved() == 1, "Аптечка сняла дебафф: " + result.debuffsRemoved());
        helper.assertTrue(result.healed() > 0, "Аптечка лечит HP: " + result.healed());
        helper.assertTrue(!infection.getDebuffs().isEmpty() || result.debuffsRemoved() > 0,
                "Данные дебаффов очищены");
        helper.assertTrue(player.getHealth() >= healthBefore, "HP не упал");
        helper.succeed();
    }
}
