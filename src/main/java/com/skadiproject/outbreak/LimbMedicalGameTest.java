package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.InteractionHand;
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
        // Запрет применения и расход: со сломанной — тратится, без — не
        // применяется вовсе (fix splint-consumed-without-broken: use() fail)
        Player player = mock(helper);
        LimbData data = LimbData.get(player);

        // Без сломанных: use() отклоняет применение целиком (ПКМ ничего не делает)
        ItemStack splint = new ItemStack(Outbreak.SPLINT.get());
        player.setData(Outbreak.LIMB_DATA.get(), data);
        LimbData.get(player).setHp(Limb.ARM_LEFT, 10); // ранена, не сломана
        var useResult = Outbreak.SPLINT.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(useResult.getResult() == net.minecraft.world.InteractionResult.FAIL,
                "Без сломанной use() = FAIL (применение не начинается): " + useResult.getResult());
        helper.assertTrue(player.getUseItemRemainingTicks() == 0,
                "Анимация применения не запущена");

        // Со сломанной: применение разрешено и тратится
        data.setHp(Limb.ARM_LEFT, 0);
        player.setData(Outbreak.LIMB_DATA.get(), data);
        useResult = Outbreak.SPLINT.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
        helper.assertTrue(useResult.getResult() == net.minecraft.world.InteractionResult.CONSUME,
                "Со сломанной use() = CONSUME: " + useResult.getResult());
        var result = Outbreak.SPLINT.get().finishUsingItem(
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
        helper.assertTrue(player.getHealth() >= healthBefore, "HP не упал");
        helper.succeed();
    }

    // --- S46.4: естественное восстановление ----------------------------------

    @GameTest(template = "empty_test", batch = "s464Regen")
    public static void injuredLimbRegeneratesWhenHealthyAndFed(GameTestHelper helper) {
        Player player = mock(helper);
        // Условия: полный HP и сытость ≥ 18
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        LimbData data = LimbData.get(player);
        data.setHp(Limb.LEG_LEFT, 20); // 20/30 — ранена

        LimbEffectHandler.naturalRegen(player, data);
        // 2/мин при пересчёте раз в 10 тиков: 0.017 за пересчёт — целых HP нет
        helper.assertTrue(data.hp(Limb.LEG_LEFT) == 20,
                "Один пересчёт (0.017 HP) не добавляет целых HP: " + data.hp(Limb.LEG_LEFT));

        // 62 пересчёта (~31 с) × 0.0167 ≈ 1.03 → 1 целый HP
        for (int i = 0; i < 62; i++) {
            LimbEffectHandler.naturalRegen(player, data);
        }
        helper.assertTrue(data.hp(Limb.LEG_LEFT) == 21,
                "Регенерация накапливается (20 → 21 за ~31 с пересчётов): " + data.hp(Limb.LEG_LEFT));
        helper.assertTrue(!data.isBroken(Limb.LEG_LEFT), "Часть не сломана");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s464Regen")
    public static void brokenLimbNeverRegeneratesNaturally(GameTestHelper helper) {
        Player player = mock(helper);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        LimbData data = LimbData.get(player);
        data.setHp(Limb.LEG_RIGHT, 0);

        for (int i = 0; i < 20; i++) {
            LimbEffectHandler.naturalRegen(player, data);
        }
        helper.assertTrue(data.isBroken(Limb.LEG_RIGHT),
                "Сломанная часть не восстанавливается сама: " + data.hp(Limb.LEG_RIGHT));
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s464Regen")
    public static void regenRequiresFullHpAndFood(GameTestHelper helper) {
        Player player = mock(helper);
        player.getFoodData().setFoodLevel(20);
        LimbData data = LimbData.get(player);
        data.setHp(Limb.ARM_LEFT, 10);

        // Не полный HP — нет регенерации
        player.setHealth(player.getMaxHealth() - 2.0F);
        for (int i = 0; i < 10; i++) {
            LimbEffectHandler.naturalRegen(player, data);
        }
        helper.assertTrue(data.hp(Limb.ARM_LEFT) == 10,
                "При неполном HP регенерации нет: " + data.hp(Limb.ARM_LEFT));

        // Полный HP, но сытость < 18 — нет регенерации
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(17);
        for (int i = 0; i < 10; i++) {
            LimbEffectHandler.naturalRegen(player, data);
        }
        helper.assertTrue(data.hp(Limb.ARM_LEFT) == 10,
                "При сытости < 18 регенерации нет: " + data.hp(Limb.ARM_LEFT));
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s464Regen")
    public static void regenClearsHeadWarningAboveCritical(GameTestHelper helper) {
        Player player = mock(helper);
        player.setHealth(player.getMaxHealth());
        player.getFoodData().setFoodLevel(20);
        LimbData data = LimbData.get(player);
        data.setHp(Limb.HEAD, 10); // < 25 % от 60
        data.setHeadWarned(true);

        // Регенерация поднимет голову выше 25 % — флаг снимется (LimbData.heal)
        // 1200 пересчётов (~10 мин игрового времени) × 0.0167 ≈ 20 HP: 10 → 30
        for (int i = 0; i < 1200; i++) {
            LimbEffectHandler.naturalRegen(player, data);
        }
        helper.assertTrue(data.hp(Limb.HEAD) >= 29, "Голова восстановилась: " + data.hp(Limb.HEAD));
        helper.assertTrue(!data.isHeadWarned(), "Предупреждение снято регенерацией");
        helper.succeed();
    }

    // --- S46.5: изоляция слоёв лечения ---------------------------------------

    @GameTest(template = "empty_test", batch = "s465Treatment")
    public static void bandageStopSurvivesEffectTicks(GameTestHelper helper) {
        // Fix bandage-bleeding-ignored (поведение из проверки человеком):
        // бинт остановил кровотечение, тик-пересчёты идут дальше — флаг
        // не должен вернуться, пока торс не сломан заново
        Player player = mock(helper);
        LimbData data = LimbData.get(player);
        data.damage(Limb.TORSO, 60.0F); // перелом включает кровотечение
        helper.assertTrue(data.isBleeding(), "Кровотечение активно");

        var result = MedicalItemEffects.applyBandage(player);
        helper.assertTrue(result.bleedingStopped(), "Бинт останавливает кровотечение");

        // Серия тик-пересчётов (как реальный сервер каждые 10 тиков)
        for (int i = 0; i < 10; i++) {
            LimbEffectHandler.recalc(player, data);
        }
        helper.assertTrue(!data.isBleeding(),
                "Тики не возвращают кровотечение после бинта (fix)");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s465Treatment")
    public static void splintDoesNotTouchInfectionOrWaveDebuffs(GameTestHelper helper) {
        Player player = mock(helper);
        // Заражение и дебаффы волн активны
        InfectionData infection = InfectionData.get(player);
        infection.setStage(2);
        infection.addDebuff(InfectionData.DebuffEntry.permanent("minecraft:weakness", 0));
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                net.minecraft.world.effect.MobEffects.WEAKNESS, 400, 0));

        // Шина чинит сломанную ногу
        LimbData data = LimbData.get(player);
        data.setHp(Limb.LEG_LEFT, 0);
        boolean applied = LimbsMedicalEffects.applySplint(player);
        helper.assertTrue(applied && data.hp(Limb.LEG_LEFT) == 15, "Шина лечит ногу");

        // Заражение не тронуто
        helper.assertTrue(infection.getStage() == 2, "Стадия заражения не изменилась");
        helper.assertTrue(infection.getDebuffs().size() == 1,
                "Дебаффы волн не сняты: " + infection.getDebuffs().size());
        helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.WEAKNESS),
                "Ванильная Слабость волн осталась");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s465Treatment")
    public static void pillsDoNotTouchLimbs(GameTestHelper helper) {
        // Таблетки — только Тошнота/Голод/Слепота волн, части не лечат
        Player player = mock(helper);
        InfectionData infection = InfectionData.get(player);
        infection.addDebuff(new InfectionData.DebuffEntry("minecraft:nausea", 0, 400));
        LimbData data = LimbData.get(player);
        data.setHp(Limb.LEG_LEFT, 10);
        data.setBleeding(true);

        var result = MedicalItemEffects.applyPills(player);
        helper.assertTrue(result.debuffsRemoved() == 1, "Тошнота снята");
        helper.assertTrue(data.hp(Limb.LEG_LEFT) == 10, "Часть не изменена таблетками");
        helper.assertTrue(!result.bleedingStopped(), "Кровотечение не останавливают таблетки");
        helper.succeed();
    }
}
