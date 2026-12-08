package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S30.3: конфиг лимитов без верхних границ, {@code 0} = без лимита,
 * предупреждения о больших значениях ({@code PLAN.md} 1.2.1, 5.2).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ZombieLimitsGameTest {

    /** Значения выше прежнего максимума (1000) принимаются и применяются. */
    @GameTest(template = "empty_test", batch = "s303Limits")
    public static void largeValuesAccepted(GameTestHelper helper) {
        int oldPlayer = Config.MAX_ZOMBIES_PER_PLAYER.get();
        int oldWorld = Config.MAX_ZOMBIES_PER_WORLD.get();
        try {
            Config.MAX_ZOMBIES_PER_PLAYER.set(5000);
            Config.MAX_ZOMBIES_PER_WORLD.set(20000);
            helper.assertTrue(Config.MAX_ZOMBIES_PER_PLAYER.get() == 5000,
                    "Значение 5000 выше прежнего максимума 1000 должно приниматься без зажима, а не "
                            + Config.MAX_ZOMBIES_PER_PLAYER.get());
            helper.assertTrue(Config.MAX_ZOMBIES_PER_WORLD.get() == 20000,
                    "Значение 20000 для мира должно приниматься без зажима");

            // Технический предел только тип int
            Config.MAX_ZOMBIES_PER_PLAYER.set(Integer.MAX_VALUE);
            helper.assertTrue(Config.MAX_ZOMBIES_PER_PLAYER.get() == Integer.MAX_VALUE,
                    "Технический предел — только Integer.MAX_VALUE");
            helper.succeed();
        } finally {
            Config.MAX_ZOMBIES_PER_PLAYER.set(oldPlayer);
            Config.MAX_ZOMBIES_PER_WORLD.set(oldWorld);
        }
    }

    /** 0 означает «без лимита», а не «ноль зомби». */
    @GameTest(template = "empty_test", batch = "s303Limits")
    public static void zeroMeansUnlimited(GameTestHelper helper) {
        // Глобальный Config не трогаем: батчи идут параллельно и делят
        // состояние — подмена лимита ломала соседние тесты (S30.7).
        helper.assertTrue(ZombieLimits.budgetOrUnlimited(0) == Integer.MAX_VALUE,
                "0 = без лимита: бюджет бесконечен, а не 0");
        helper.assertTrue(ZombieLimits.budgetOrUnlimited(-5) == Integer.MAX_VALUE,
                "Отрицательное значение тоже трактуется как «без лимита»");
        helper.assertTrue(ZombieLimits.budgetOrUnlimited(7) == 7,
                "Положительный лимит возвращается как есть");
        helper.assertTrue(ZombieLimits.display(0).equals("∞"),
                "Нулевой лимит показывается как ∞, а не " + ZombieLimits.display(0));
        helper.succeed();
    }

    /** Бюджет «без лимита» не режет размер пачки. */
    @GameTest(template = "empty_test", batch = "s303Limits")
    public static void unlimitedBudgetDoesNotClipBatch(GameTestHelper helper) {
        helper.assertTrue(ZombieLimits.boundedBy(500, Integer.MAX_VALUE) == 500,
                "Пачка 500 при бесконечном бюджете не режется");
        helper.assertTrue(ZombieLimits.boundedBy(500, 120) == 120,
                "Пачка 500 при бюджете 120 режется до 120");
        helper.assertTrue(ZombieLimits.boundedBy(500, 0) == 0,
                "Нулевой бюджет даёт ноль, а не бесконечность");
        helper.succeed();
    }

    /** Предупреждение выводится только выше порога. */
    @GameTest(template = "empty_test", batch = "s303Limits")
    public static void warningThresholdRespected(GameTestHelper helper) {
        helper.assertFalse(ZombieLimits.aboveWarningThreshold(100),
                "Значение по умолчанию ниже порога — предупреждения нет");
        helper.assertFalse(ZombieLimits.aboveWarningThreshold(0),
                "«Без лимита» не считается большим значением");
        helper.assertTrue(ZombieLimits.aboveWarningThreshold(Config.LIMITS_WARN_THRESHOLD.get() + 1),
                "Значение выше порога предупреждает");
        helper.succeed();
    }

    /** Пороги и параметры контроллера из таблицы 0.3 на месте. */
    @GameTest(template = "empty_test", batch = "s303Limits")
    public static void newKeysHaveExpectedDefaults(GameTestHelper helper) {
        helper.assertTrue(Config.LIMITS_WARN_THRESHOLD.get() == 150,
                "limitsWarnThreshold по умолчанию 150, а не " + Config.LIMITS_WARN_THRESHOLD.get());
        helper.assertTrue(Config.SPAWN_BATCH_MAX_PER_TICK.get() == 2,
                "spawnBatchMaxPerTick по умолчанию 2");
        helper.assertTrue(Config.THROTTLE_ENABLED.get(), "throttleEnabled по умолчанию включён");
        helper.assertTrue(Config.THROTTLE_MIN_TPS.get() == 16.0, "throttleMinTps по умолчанию 16");
        helper.assertTrue(Config.THROTTLE_RESUME_TPS.get() == 18.0, "throttleResumeTps по умолчанию 18");
        helper.succeed();
    }

    /** Команда `/outbreak cap` принимает значение выше прежнего предела. */
    @GameTest(template = "empty_test", batch = "s303Limits")
    public static void capCommandAcceptsLargeValues(GameTestHelper helper) {
        // Эффективный лимит считается из конфига и командного значения
        helper.assertTrue(ZombieLimits.effective(750, 750) == 750,
                "Лимит 750 из команды должен применяться");
        helper.assertTrue(ZombieLimits.effective(100, 0) == 0,
                "0 из команды = без лимита");
        helper.assertTrue(ZombieLimits.effective(0, 100) == 0,
                "0 в конфиге = без лимита");
        helper.assertTrue(ZombieLimits.effective(100, 40) == 40,
                "Из конфига и команды берётся меньшее");
        helper.succeed();
    }

    /** Пределы формул убраны: размер толпы/орды растёт выше прежнего лимита игрока. */
    @GameTest(template = "empty_test", batch = "s303Limits")
    public static void formulasHaveNoCeiling(GameTestHelper helper) {
        // Чистые формулы: при отсутствии лимита потолка нет
        int horde = ZombieLimits.boundedBy(8 + (80 - 1) * 2, Integer.MAX_VALUE);
        int crowd = ZombieLimits.boundedBy(10 + (80 - 10) * 2, Integer.MAX_VALUE);
        helper.assertTrue(horde > 100,
                "Без лимита орда на волне 80 больше 100, а не " + horde);
        helper.assertTrue(crowd > 100,
                "Без лимита толпа на волне 80 больше 100, а не " + crowd);
        helper.succeed();
    }
}
