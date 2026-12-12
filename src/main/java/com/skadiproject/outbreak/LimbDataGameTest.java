package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.4.0 (S44.1): тесты ядра частей тела — {@link Limb} и {@link LimbData}.
 *
 * <p>NBT-цикл (поведение старых миров), состояния частей, капы урона и
 * лечения, сброс флагов. Распределение урона и эффекты — отдельные
 * тесты (S44.5, S45.5).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class LimbDataGameTest {

    @GameTest(template = "empty_test", batch = "s441LimbData")
    public static void limbDataSurvivesNbtRoundtrip(GameTestHelper helper) {
        LimbData original = new LimbData();
        original.setHp(Limb.HEAD, 14);
        original.setHp(Limb.TORSO, 0);
        original.setHp(Limb.ARM_LEFT, 7);
        original.setHp(Limb.ARM_RIGHT, 0);
        original.setHp(Limb.LEG_LEFT, 0);
        original.setHp(Limb.LEG_RIGHT, 8);
        original.setBleeding(true);
        original.setHeadWarned(true);

        CompoundTag saved = original.serializeNBT(helper.getLevel().registryAccess());

        LimbData restored = new LimbData();
        restored.deserializeNBT(helper.getLevel().registryAccess(), saved);

        helper.assertTrue(restored.hp(Limb.HEAD) == 14, "Голова не сохранилась: " + restored.hp(Limb.HEAD));
        helper.assertTrue(restored.isBroken(Limb.TORSO), "Торс должен быть сломан (0)");
        helper.assertTrue(restored.hp(Limb.ARM_LEFT) == 7, "Левая рука не сохранилась: " + restored.hp(Limb.ARM_LEFT));
        helper.assertTrue(restored.isBroken(Limb.ARM_RIGHT), "Правая рука должна быть сломана");
        helper.assertTrue(restored.isBroken(Limb.LEG_LEFT), "Левая нога должна быть сломана");
        helper.assertTrue(restored.hp(Limb.LEG_RIGHT) == 8, "Правая нога не сохранилась: " + restored.hp(Limb.LEG_RIGHT));
        helper.assertTrue(restored.isBleeding(), "Флаг кровотечения не сохранился");
        helper.assertTrue(restored.isHeadWarned(), "Флаг предупреждения не сохранился");
        // restoreFull сбрасывает и кровотечение, и предупреждение
        restored.restoreFull();
        helper.assertTrue(!restored.isBleeding() && !restored.isHeadWarned(), "restoreFull должен снимать оба флага");

        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s441LimbData")
    public static void legacyDefaultsPreserveInjuriesAndOverrides(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess();
        var saved = new CompoundTag();
        saved.putIntArray("Hp", new int[] { 30, 0, 12, 1, -1, 0 });
        saved.putBoolean("Bleeding", true);
        saved.putBoolean("HeadWarned", true);
        var data = new LimbData();
        data.deserializeNBT(registry, saved);
        helper.assertTrue(data.hp(Limb.HEAD) == 10 && data.hp(Limb.ARM_LEFT) == 4,
                "Old defaults must scale by the same factor as the new limits");
        helper.assertTrue(data.hp(Limb.ARM_RIGHT) == 1 && data.hp(Limb.LEG_LEFT) == 10,
                "Migration must preserve intact and fully healthy limbs");
        helper.assertTrue(data.isBroken(Limb.LEG_RIGHT) && data.isBroken(Limb.TORSO)
                && data.isBleeding() && data.isHeadWarned(), "Migration must preserve fractures and flags");

        var resaved = data.serializeNBT(registry);
        var headMax = Config.LIMB_MAX_HP_HEAD;
        int previous = headMax.get();
        try {
            headMax.set(60);
            data.deserializeNBT(registry, saved);
            helper.assertTrue(Limb.HEAD.maxHp() == 60 && data.hp(Limb.HEAD) == 30,
                    "Keeping the previous configured limit must leave the saved HP unchanged");
            data.deserializeNBT(registry, resaved);
            helper.assertTrue(data.hp(Limb.HEAD) == 30, "A new save carries its original HP scale");
        } finally {
            headMax.set(previous);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s441LimbData")
    public static void emptyTagMeansHealthy(GameTestHelper helper) {
        LimbData data = new LimbData();
        // Пустой/битый тег = здоров: старый мир, игрок без данных
        data.deserializeNBT(helper.getLevel().registryAccess(), new CompoundTag());

        for (Limb limb : Limb.values()) {
            helper.assertTrue(data.hp(limb) == limb.maxHp(),
                    "Часть " + limb + " должна быть здорова: " + data.hp(limb) + "/" + limb.maxHp());
            helper.assertTrue(!data.isInjured(limb) && !data.isBroken(limb), "Часть " + limb + " не должна быть ранена");
        }
        helper.assertTrue(!data.isBleeding() && !data.hasAnyDamage(), "Флаги должны быть сброшены");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s441LimbData")
    public static void valuesAboveMaxClampToMax(GameTestHelper helper) {
        LimbData data = new LimbData();
        CompoundTag tag = new CompoundTag();
        // Мир переносится между конфигами: значения выше максимума = здоров
        tag.putIntArray("Hp", new int[] {999, -1, 999, -5, 0, 100});
        data.deserializeNBT(helper.getLevel().registryAccess(), tag);

        helper.assertTrue(data.hp(Limb.HEAD) == Limb.HEAD.maxHp(), "999 должен стать максимумом");
        helper.assertTrue(data.hp(Limb.TORSO) == Limb.TORSO.maxHp(), "-1 должен стать максимумом");
        helper.assertTrue(data.hp(Limb.ARM_LEFT) == Limb.ARM_LEFT.maxHp(), "999 руки");
        helper.assertTrue(data.hp(Limb.ARM_RIGHT) == Limb.ARM_RIGHT.maxHp(), "-5 должен стать максимумом");
        helper.assertTrue(data.isBroken(Limb.LEG_LEFT), "0 = сломана");
        helper.assertTrue(data.hp(Limb.LEG_RIGHT) == Limb.LEG_RIGHT.maxHp(), "100 (выше max 30) = здоров");
        // Кровотечение при целом торсе игнорируется (битые данные)
        tag.putBoolean("Bleeding", true);
        data.deserializeNBT(helper.getLevel().registryAccess(), tag);
        helper.assertTrue(!data.isBleeding(), "Кровотечение при целом торсе недопустимо");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s441LimbData")
    public static void damageCapsAtZeroAndHealCapsAtMax(GameTestHelper helper) {
        LimbData data = new LimbData();

        int applied = data.damage(Limb.ARM_LEFT, 4.0F);
        helper.assertTrue(applied == 4 && data.hp(Limb.ARM_LEFT) == 6,
                "Урон 4 должен оставить 6: " + data.hp(Limb.ARM_LEFT));

        // Кап на 0: урон больше остатка
        applied = data.damage(Limb.ARM_LEFT, 100.0F);
        helper.assertTrue(applied == 6 && data.isBroken(Limb.ARM_LEFT),
                "Урон должен capped на 0 (applied=" + applied + ")");

        // Урон по сломанной части не проходит
        applied = data.damage(Limb.ARM_LEFT, 5.0F);
        helper.assertTrue(applied == 0, "Сломанная часть не принимает урон");

        // Лечение с капом на максимум
        int restored = data.heal(Limb.ARM_LEFT, 6.0F);
        helper.assertTrue(restored == 6 && data.hp(Limb.ARM_LEFT) == 6, "Лечение 6");
        restored = data.heal(Limb.ARM_LEFT, 100.0F);
        helper.assertTrue(restored == 4 && data.hp(Limb.ARM_LEFT) == Limb.ARM_LEFT.maxHp(),
                "Лечение capped на максимум: " + data.hp(Limb.ARM_LEFT));
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s441LimbData")
    public static void fractionsAndStates(GameTestHelper helper) {
        LimbData data = new LimbData();
        // Голова 20: 10 = 50% (не ранена, порог < 0.5), 4 = критически
        data.setHp(Limb.HEAD, 10);
        helper.assertTrue(!data.isInjured(Limb.HEAD), "50% не ранена (порог строгий <)");
        data.setHp(Limb.HEAD, 9);
        helper.assertTrue(data.isInjured(Limb.HEAD), "9/20 < 50% = ранена");
        helper.assertTrue(!data.isCriticallyInjured(Limb.HEAD), "9/20 > 25% = не критична");
        data.setHp(Limb.HEAD, 4);
        helper.assertTrue(data.isCriticallyInjured(Limb.HEAD), "4/20 < 25% = критична");
        helper.assertTrue(data.isInjured(Limb.HEAD), "Критичная также ранена");

        // hasAnyDamage
        helper.assertTrue(data.hasAnyDamage(), "Должна быть повреждённая часть");
        data.restoreFull();
        helper.assertTrue(!data.hasAnyDamage(), "После restoreFull повреждений нет");
        helper.assertTrue(!data.isBleeding() && !data.isHeadWarned(), "Флаги сброшены");

        // Состояния вычисляются из hp, а не хранятся
        data.setHp(Limb.LEG_LEFT, 0);
        helper.assertTrue(data.isBroken(Limb.LEG_LEFT) && data.isInjured(Limb.LEG_LEFT),
                "Сломанная нога также ранена");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s441LimbData")
    public static void healResetsHeadWarningAboveCritical(GameTestHelper helper) {
        LimbData data = new LimbData();
        data.setHp(Limb.HEAD, 4);
        data.setHeadWarned(true);
        helper.assertTrue(data.isHeadWarned(), "Флаг установлен");

        // Восстановление выше 25% снимает флаг (PLAN 2.6, п13)
        data.heal(Limb.HEAD, 6.0F);
        helper.assertTrue(data.hp(Limb.HEAD) == 10, "Голова 10");
        helper.assertTrue(!data.isHeadWarned(), "Флаг предупреждения должен сброситься");

        // Лечение ниже 25% не снимает
        data.setHp(Limb.HEAD, 2);
        data.setHeadWarned(true);
        data.heal(Limb.HEAD, 1.0F);
        helper.assertTrue(data.isHeadWarned(), "Флаг не должен сниматься ниже 25%");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s445Core")
    public static void deathResetContract(GameTestHelper helper) {
        // СБРОС ПРИ СМЕРТИ (S44.5): PlayerInfectionHandler.onLivingDeath вызывает
        // restoreFull() при любой смерти (limb.resetOnDeath). Контракт restoreFull:
        LimbData data = new LimbData();
        data.setHp(Limb.HEAD, 10);
        data.setHp(Limb.TORSO, 0);
        data.setHp(Limb.ARM_LEFT, 0);
        data.setHp(Limb.LEG_RIGHT, 3);
        data.setBleeding(true);
        data.setHeadWarned(true);

        data.restoreFull();
        for (Limb limb : Limb.values()) {
            helper.assertTrue(data.hp(limb) == limb.maxHp(),
                    "После смерти часть " + limb + " здорова: " + data.hp(limb));
        }
        helper.assertTrue(!data.isBleeding() && !data.isHeadWarned(),
                "Кровотечение и предупреждение сняты смертью");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s445Core")
    public static void creativePlayerIsProtected(GameTestHelper helper) {
        // Творческий не получает урон по частям: гейт canModHurt
        // (LivingDamageEvent.Post обработчик выходит до записи в LimbData)
        var creative = helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        var survival = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        net.minecraft.world.level.GameType.CREATIVE.updatePlayerAbilities(creative.getAbilities());
        net.minecraft.world.level.GameType.SURVIVAL.updatePlayerAbilities(survival.getAbilities());
        helper.assertFalse(PlayerProtection.canModHurt(creative), "Творческий защищён");
        helper.assertTrue(PlayerProtection.canModHurt(survival), "Выживание не защищено");
        // Наблюдатель — тоже
        var spectator = helper.makeMockPlayer(net.minecraft.world.level.GameType.SPECTATOR);
        net.minecraft.world.level.GameType.SPECTATOR.updatePlayerAbilities(spectator.getAbilities());
        helper.assertFalse(PlayerProtection.canModHurt(spectator), "Наблюдатель защищён");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s445Core")
    public static void configDefaultsAreSet(GameTestHelper helper) {
        // Ключи 0.3 читаются и имеют заявленные дефолты (гарантия регистрации)
        helper.assertTrue(Config.LIMB_ENABLED.get(), "limb.enabled = true");
        helper.assertTrue(Config.LIMB_HEAD_BREAK_FATAL.get(), "limb.headBreakFatal = true");
        helper.assertTrue(Config.LIMB_RESET_ON_DEATH.get(), "limb.resetOnDeath = true");
        helper.assertTrue(Config.LIMB_TRANSFER_FACTOR.get() == 1.0, "limb.transferFactor = 1.0");
        helper.assertTrue(Config.LIMB_INJURED_THRESHOLD.get() == 0.5, "limb.injuredThreshold = 0.5");
        helper.assertTrue(Config.LIMB_FALL_MIN_DAMAGE.get() == 3.0, "limb.fallMinDamage = 3.0");
        helper.assertTrue(Config.LIMB_TICK_INTERVAL.get() == 10, "limb.tickInterval = 10");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s441LimbData")
    public static void limbEnumContract(GameTestHelper helper) {
        // Порядок values() — канонический порядок массива (не менять)
        Limb[] values = Limb.values();
        helper.assertTrue(values.length == 6, "Должно быть 6 частей: " + values.length);
        helper.assertTrue(values[0] == Limb.HEAD && values[1] == Limb.TORSO
                && values[2] == Limb.ARM_LEFT && values[3] == Limb.ARM_RIGHT
                && values[4] == Limb.LEG_LEFT && values[5] == Limb.LEG_RIGHT,
                "Порядок частей изменился — сломает NBT и пакет");

        // Серийные имена и разбор
        helper.assertTrue(Limb.HEAD.serialName().equals("head"), "serialName головы");
        helper.assertTrue(Limb.bySerialName("arm_left") == Limb.ARM_LEFT, "Разбор arm_left");
        helper.assertTrue(Limb.bySerialName("leg_right") == Limb.LEG_RIGHT, "Разбор leg_right");
        helper.assertTrue(Limb.bySerialName("nope") == null, "Неизвестное имя = null");

        // ID модификаторов
        helper.assertTrue(Limb.LEG_LEFT.id().getPath().equals("limb_leg_left"), "ID ноги");
        helper.assertTrue(Limb.jumpModifierId().getPath().equals("limb_jump"), "ID прыжка");

        // Максимумы из конфига (дефолты 0.3)
        helper.assertTrue(Limb.HEAD.maxHp() == 20, "Голова 20: " + Limb.HEAD.maxHp());
        helper.assertTrue(Limb.TORSO.maxHp() == 20, "Торс 20");
        helper.assertTrue(Limb.ARM_LEFT.maxHp() == 10 && Limb.LEG_RIGHT.maxHp() == 10, "Руки/ноги 10");
        helper.succeed();
    }
}
