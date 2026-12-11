package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.4.0 (S45.5): тесты дебаффов и ограничений от состояния частей.
 *
 * <p>Мок-игрок не {@code ServerPlayer} (заметка об API), поэтому тик
 * не видит его — но атрибуты и эффекты работают на любом {@link Player}:
 * тесты вызывают {@link LimbEffectHandler#recalc} напрямую. «Залипание»
 * модификаторов (правило 14) проверяется во всех точках снятия:
 * восстановление части, {@code clearModifiers}, сброс.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class LimbEffectGameTest {

    private static Player mock(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        GameType.SURVIVAL.updatePlayerAbilities(player.getAbilities());
        return player;
    }

    private static AttributeModifier modifier(Player player, Limb limb) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        return speed == null ? null : speed.getModifier(limb.id());
    }

    // --- S45.1: замедление ног атрибутом ------------------------------------

    @GameTest(template = "empty_test", batch = "s451Effects")
    public static void injuredLegSlowsPlayer(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.LEG_LEFT, 10); // 10/30 < 50% — ранена

        LimbEffectHandler.recalc(player, data);
        AttributeModifier left = modifier(player, Limb.LEG_LEFT);
        helper.assertTrue(left != null, "Модификатор раненой ноги должен быть");
        helper.assertTrue(Math.abs(left.amount() - (-0.15)) < 1e-9,
                "Раненая нога: −15% (получено " + left.amount() + ")");
        helper.assertTrue(left.operation() == AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL,
                "Операция умножения итога");
        helper.assertTrue(modifier(player, Limb.LEG_RIGHT) == null, "Здоровая нога без модификатора");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s451Effects")
    public static void brokenLegSlowsHarder(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.LEG_RIGHT, 0); // сломана

        LimbEffectHandler.recalc(player, data);
        AttributeModifier right = modifier(player, Limb.LEG_RIGHT);
        helper.assertTrue(right != null && Math.abs(right.amount() - (-0.45)) < 1e-9,
                "Сломанная нога: −45% (получено " + (right == null ? "null" : right.amount()) + ")");

        // Обе сломаны: модификаторы перемножаются (0.55 × 0.55 ≈ 0.30 скорости)
        data.setHp(Limb.LEG_LEFT, 0);
        LimbEffectHandler.recalc(player, data);
        helper.assertTrue(modifier(player, Limb.LEG_LEFT) != null
                && modifier(player, Limb.LEG_RIGHT) != null, "Оба модификатора ног");
        double base = player.getAttributeBaseValue(Attributes.MOVEMENT_SPEED);
        double value = player.getAttributeValue(Attributes.MOVEMENT_SPEED);
        double expected = base * 0.55 * 0.55;
        helper.assertTrue(Math.abs(value - expected) < 1e-9,
                "Обе ноги: ×0.3025 (получено " + value + " из " + base + ")");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s451Effects")
    public static void healedLegRemovesModifier(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.LEG_LEFT, 0);

        LimbEffectHandler.recalc(player, data);
        helper.assertTrue(modifier(player, Limb.LEG_LEFT) != null, "Модификатор установлен");

        // Шина/регенерация восстановили ногу — пересчёт снимает замедление
        data.setHp(Limb.LEG_LEFT, Limb.LEG_LEFT.maxHp());
        LimbEffectHandler.recalc(player, data);
        helper.assertTrue(modifier(player, Limb.LEG_LEFT) == null,
                "Восстановленная нога без модификатора (правило 14: без «залипания»)");

        // Смерть/сброс: clearModifiers без пересчёта
        data.setHp(Limb.LEG_LEFT, 0);
        LimbEffectHandler.recalc(player, data);
        LimbEffectHandler.clearModifiers(player);
        helper.assertTrue(modifier(player, Limb.LEG_LEFT) == null,
                "clearModifiers снимает замедление (точка сброса/смерти)");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s451Effects")
    public static void speedModifierDoesNotTouchOtherAttributes(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.LEG_LEFT, 0);
        data.setHp(Limb.LEG_RIGHT, 0);

        double attackBefore = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        LimbEffectHandler.recalc(player, data);
        double attackAfter = player.getAttributeValue(Attributes.ATTACK_DAMAGE);
        helper.assertTrue(Math.abs(attackBefore - attackAfter) < 1e-9,
                "Урон не меняется от ног: " + attackBefore + " → " + attackAfter);
        helper.succeed();
    }

    // --- S45.2: запрет прыжка и спринта -------------------------------------

    @GameTest(template = "empty_test", batch = "s452Jump")
    public static void brokenLegBlocksJump(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();

        // База прыжка игрока — 0.42 (float-точность: сравнение с допуском)
        double baseJump = player.getAttributeValue(Attributes.JUMP_STRENGTH);
        helper.assertTrue(Math.abs(baseJump - 0.42) < 1e-6, "База прыжка 0.42: " + baseJump);

        data.setHp(Limb.LEG_LEFT, 0);
        LimbEffectHandler.recalc(player, data);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        helper.assertTrue(jump.hasModifier(Limb.jumpModifierId()),
                "Модификатор прыжка установлен");
        helper.assertTrue(jump.getModifier(Limb.jumpModifierId()).amount() == -1.0,
                "Модификатор прыжка −1.0");
        double jumpValue = player.getAttributeValue(Attributes.JUMP_STRENGTH);
        helper.assertTrue(jumpValue <= 0.0,
                "Сломанная нога: сила прыжка ≤ 0 (jumpFromGround не прыгает): " + jumpValue);

        // Восстановление снимает запрет (правило 14)
        data.setHp(Limb.LEG_LEFT, Limb.LEG_LEFT.maxHp());
        LimbEffectHandler.recalc(player, data);
        double restored = player.getAttributeValue(Attributes.JUMP_STRENGTH);
        helper.assertTrue(Math.abs(restored - baseJump) < 1e-6,
                "Прыжок восстановлен: " + restored);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s452Jump")
    public static void injuredLegStillAllowsJump(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();

        data.setHp(Limb.LEG_RIGHT, 10); // ранена, но не сломана
        LimbEffectHandler.recalc(player, data);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        helper.assertTrue(!jump.hasModifier(Limb.jumpModifierId()),
                "Раненая нога не запрещает прыжок");
        double jumpValue = player.getAttributeValue(Attributes.JUMP_STRENGTH);
        helper.assertTrue(Math.abs(jumpValue - 0.42) < 1e-6, "Прыжок цел: " + jumpValue);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s452Jump")
    public static void brokenLegResetsSprint(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();

        player.setSprinting(true);
        data.setHp(Limb.LEG_LEFT, 0);
        LimbEffectHandler.recalc(player, data);
        helper.assertTrue(!player.isSprinting(), "Сломанная нога сбрасывает спринт");

        // Раненая нога спринт не сбрасывает (только замедление −15 %)
        data.setHp(Limb.LEG_LEFT, 10);
        player.setSprinting(true);
        LimbEffectHandler.recalc(player, data);
        helper.assertTrue(player.isSprinting(), "Раненая нога не трогает спринт");

        // После clearModifiers спринт можно включить снова (модификаторов нет)
        LimbEffectHandler.clearModifiers(player);
        player.setSprinting(true);
        helper.assertTrue(player.isSprinting(), "После снятия запретов спринт разрешён");
        helper.assertTrue(!player.getAttribute(Attributes.JUMP_STRENGTH).hasModifier(Limb.jumpModifierId()),
                "clearModifiers снимает и модификатор прыжка");
        helper.succeed();
    }
}
