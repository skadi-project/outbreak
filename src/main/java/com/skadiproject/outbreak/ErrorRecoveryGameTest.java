package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S31.4: обработка ошибок ({@code PLAN.md} 1.2.1, раздел 7; {@code AGENT_PLAN.md} S31.4).
 *
 * <p>Проверяется, что мод не роняет сервер и не теряет данные при:
 * некорректных лимитах, повреждённых данных событий, сбое контроллера
 * плотности и отключённой паузе.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ErrorRecoveryGameTest {

    /** Отрицательные и нулевые лимиты трактуются как «без лимита», без падения. */
    @GameTest(template = "empty_test", batch = "s314Errors")
    public static void negativeLimitsTreatedAsUnlimited(GameTestHelper helper) {
        helper.assertTrue(ZombieLimits.budgetOrUnlimited(-1) == Integer.MAX_VALUE,
                "Отрицательный лимит = без лимита");
        helper.assertTrue(ZombieLimits.budgetOrUnlimited(Integer.MIN_VALUE) == Integer.MAX_VALUE,
                "Крайний отрицательный лимит не вызывает переполнения");
        helper.assertTrue(ZombieLimits.effective(-7, 100) == 0,
                "Отрицательное значение в конфиге = без лимита");
        helper.assertTrue(ZombieLimits.effective(100, -7) == 0,
                "Отрицательное значение из команды = без лимита");
        helper.assertTrue(ZombieLimits.display(-1).equals("∞"),
                "Отрицательный лимит показывается как ∞");
        helper.succeed();
    }

    /**
     * Огромные значения не ломают арифметику бюджетов: переполнения int нет.
     */
    @GameTest(template = "empty_test", batch = "s314Errors")
    public static void hugeLimitsDoNotOverflow(GameTestHelper helper) {
        helper.assertTrue(ZombieLimits.budgetOrUnlimited(Integer.MAX_VALUE) == Integer.MAX_VALUE,
                "Максимальный лимит остаётся максимальным");
        // size + ... не должно перевернуться в отрицательное
        int target = ZombieDensityController.nighttimeTarget(Integer.MAX_VALUE, Integer.MAX_VALUE,
                Integer.MAX_VALUE, Integer.MAX_VALUE, Integer.MAX_VALUE);
        helper.assertTrue(target == Integer.MAX_VALUE, "Цель не должна переполняться: " + target);
        int bounded = ZombieLimits.boundedBy(50, Integer.MAX_VALUE);
        helper.assertTrue(bounded == 50, "Бюджет без лимита не режет пачку");
        helper.succeed();
    }

    /**
     * Повреждённые данные событий читаются без исключения и дают пустое
     * состояние (PLAN.md 3.4: старые данные читаются).
     */
    @GameTest(template = "empty_test", batch = "s314Errors")
    public static void corruptEventDataSafe(GameTestHelper helper) {
        var tag = new net.minecraft.nbt.CompoundTag();
        var list = new net.minecraft.nbt.ListTag();
        // Строки всех видов мусора: нет двоеточия, пустая, не число, отрицательное
        list.add(net.minecraft.nbt.StringTag.valueOf("fog"));
        list.add(net.minecraft.nbt.StringTag.valueOf(""));
        list.add(net.minecraft.nbt.StringTag.valueOf("fog:not_a_number"));
        list.add(net.minecraft.nbt.StringTag.valueOf("fog:-5"));
        list.add(net.minecraft.nbt.StringTag.valueOf("unknown_type:2"));
        tag.put("active", list);

        EventState loaded = EventState.load(tag, helper.getLevel().registryAccess());
        helper.assertTrue(loaded != null, "Загрузка мусора вернула объект, а не null");
        helper.assertTrue(loaded.activeTypes().size() <= 1,
                "Активных событий из мусора почти нет: " + loaded.activeTypes());
        helper.succeed();
    }

    /** Неверный тип тега вместо списка не роняет загрузку. */
    @GameTest(template = "empty_test", batch = "s314Errors")
    public static void wrongTagTypeSafe(GameTestHelper helper) {
        var tag = new net.minecraft.nbt.CompoundTag();
        tag.putInt("active", 42); // ожидался список строк
        try {
            EventState loaded = EventState.load(tag, helper.getLevel().registryAccess());
            helper.assertTrue(loaded != null, "Загрузка с неверным типом вернула объект");
            helper.assertTrue(loaded.activeTypes().isEmpty(),
                    "Событий из неверного типа нет");
        } catch (Exception e) {
            helper.fail("Неверный тип тега не должен бросать исключение: " + e);
            return;
        }
        helper.succeed();
    }

    /**
     * Контроллер плотности не бросает исключение при странных параметрах:
     * ноль зомби, нулевой бюджет, отрицательная волна.
     */
    @GameTest(template = "empty_test", batch = "s314Errors")
    public static void controllerSafeOnBadInput(GameTestHelper helper) {
        var level = helper.getLevel();
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        player.setPos(helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)).getCenter());

        try {
            helper.assertTrue(ZombieDensityController.topUpFor(level, player, 0, 0, 0) == 0,
                    "Нулевая цель и бюджет — ничего не делает");
            helper.assertTrue(ZombieDensityController.topUpFor(level, player, 40, 10, 0) == 0,
                    "Нулевой бюджет — ничего не делает");
            // Отрицательная волна: цель 0, спавна нет
            helper.assertTrue(ZombieDensityController.nighttimeTarget(-5, 0, 1) == 0,
                    "Отрицательная волна не даёт цели");
        } catch (Exception e) {
            helper.fail("Контроллер не должен бросать исключение: " + e);
            return;
        }
        helper.succeed();
    }

    /** Отключённая пауза работает даже при нулевом TPS. */
    @GameTest(template = "empty_test", batch = "s314Errors")
    public static void throttleDisabledIsSafe(GameTestHelper helper) {
        ZombieDensityController.resetForTests();
        boolean old = Config.THROTTLE_ENABLED.get();
        try {
            Config.THROTTLE_ENABLED.set(false);
            ZombieDensityController.updateThrottle(0.0);
            helper.assertFalse(ZombieDensityController.isThrottled(),
                    "При выключенной паузе нулевой TPS ничего не блокирует");
        } finally {
            Config.THROTTLE_ENABLED.set(old);
            ZombieDensityController.resetForTests();
        }
        helper.succeed();
    }

    /**
     * Порог предупреждения сам по себе не должен падать при крайних значениях.
     */
    @GameTest(template = "empty_test", batch = "s314Errors")
    public static void warningThresholdSafe(GameTestHelper helper) {
        helper.assertFalse(ZombieLimits.aboveWarningThreshold(0),
                "0 не считается большим значением");
        helper.assertFalse(ZombieLimits.aboveWarningThreshold(-100),
                "Отрицательное не считается большим значением");
        helper.assertTrue(ZombieLimits.aboveWarningThreshold(Integer.MAX_VALUE),
                "Максимум считается большим значением");
        helper.succeed();
    }
}
