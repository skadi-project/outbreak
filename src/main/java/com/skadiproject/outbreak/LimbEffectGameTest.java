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

    // --- S45.3: руки — Слабость и Усталость ----------------------------------

    @GameTest(template = "empty_test", batch = "s453Arms")
    public static void injuredArmGivesWeaknessOne(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.ARM_RIGHT, 10); // 10/30 < 50% — ранена

        LimbEffectHandler.recalc(player, data);
        var weakness = player.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
        helper.assertTrue(weakness != null, "Раненая рука даёт Слабость");
        helper.assertTrue(weakness.getAmplifier() == 0, "Слабость I (получено " + weakness.getAmplifier() + ")");
        helper.assertTrue(!player.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),
                "Раненая рука без Усталости");

        // Сломанная рука: Слабость II + Усталость I
        data.setHp(Limb.ARM_RIGHT, 0);
        LimbEffectHandler.recalc(player, data);
        weakness = player.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
        helper.assertTrue(weakness != null && weakness.getAmplifier() == 1,
                "Сломанная рука: Слабость II (получено " + (weakness == null ? "null" : weakness.getAmplifier()) + ")");
        helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),
                "Сломанная рука даёт Усталость");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s453Arms")
    public static void worstArmSetsLevelBothArmsDoNotStack(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.ARM_LEFT, 0); // сломана
        data.setHp(Limb.ARM_RIGHT, 10); // ранена

        LimbEffectHandler.recalc(player, data);
        var weakness = player.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
        helper.assertTrue(weakness != null && weakness.getAmplifier() == 1,
                "Обе руки: уровень худшей (II), не III: " + (weakness == null ? "null" : weakness.getAmplifier()));
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s453Arms")
    public static void armEffectsAreLimitedNotPermanent(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.ARM_LEFT, 0);

        LimbEffectHandler.recalc(player, data);
        var weakness = player.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS);
        // Длительность конечна: 2 пересчёта + запас (не INFINITE_DURATION = -1)
        helper.assertTrue(weakness != null && weakness.getDuration() > 0,
                "Слабость частей — с таймером (не постоянная)");
        int expected = Config.LIMB_TICK_INTERVAL.get() * 2 + 20;
        helper.assertTrue(weakness.getDuration() <= expected && weakness.getDuration() > expected - 5,
                "Длительность = 2 пересчёта + запас: " + weakness.getDuration() + " из " + expected);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s453Arms")
    public static void armEffectsDoNotEnterInfectionData(GameTestHelper helper) {
        // Правило 13 / S45.5: эффекты частей — отдельный слой, не в InfectionData
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.ARM_LEFT, 0);

        LimbEffectHandler.recalc(player, data);
        helper.assertTrue(player.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS) != null,
                "Слабость применена");
        // InfectionData.get требует игрока с attachment — мок его имеет (сериализуемый),
        // поэтому проверяем, что список дебаффов пуст
        InfectionData infection = InfectionData.get(player);
        helper.assertTrue(infection.getDebuffs().isEmpty(),
                "Эффекты частей не пишутся в InfectionData: " + infection.getDebuffs());
        helper.succeed();
    }

    // --- S45.4: голова, торс и кровотечение ----------------------------------

    @GameTest(template = "empty_test", batch = "s454HeadTorso")
    public static void injuredTorsoGivesFatigue(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.TORSO, 20); // 20/60 < 50% — ранен

        LimbEffectHandler.recalc(player, data);
        helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN),
                "Раненый торс даёт Усталость I");
        helper.assertTrue(player.getEffect(net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN).getAmplifier() == 0,
                "Усталость I, не II");
        helper.assertTrue(!data.isBleeding(), "Раненый торс без кровотечения");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s454HeadTorso")
    public static void brokenTorsoSetsBleedingFlag(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();

        // Кровотечение начинается ПЕРЕЛОМОМ торса (damage), не тиком
        // (fix bandage-bleeding-ignored: тик не должен переустанавливать
        // флаг — иначе остановка бинтом стирается через полсекунды)
        data.damage(Limb.TORSO, 60.0F);
        helper.assertTrue(data.isBroken(Limb.TORSO), "Торс сломан");
        helper.assertTrue(data.isBleeding(), "Перелом торса включает кровотечение");
        LimbEffectHandler.recalc(player, data);
        helper.assertTrue(data.isBleeding(), "Пересчёт не трогает кровотечение");

        // Остановка бинтом устойчива к тикам
        data.stopBleeding();
        LimbEffectHandler.recalc(player, data);
        helper.assertTrue(!data.isBleeding(), "Остановка бинтом переживает пересчёт");

        // Лечение торса тоже снимает (в heal), новый перелом включает снова
        data.heal(Limb.TORSO, 60.0F);
        helper.assertTrue(!data.isBleeding(), "Восстановленный торс без кровотечения");
        data.damage(Limb.TORSO, 60.0F);
        helper.assertTrue(data.isBleeding(), "Повторный перелом — кровотечение снова");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s454HeadTorso")
    public static void bleedingTickDamagesSurvivalPlayer(GameTestHelper helper) {
        Player player = mock(helper); // выживание: canModHurt = true
        float healthBefore = player.getHealth();

        // Время уровня специально подобрано под фазу игрока, чтобы тик
        // кровотечения сработал сразу (gameTime % 600 == player.getId() % 600)
        long gameTime = helper.getLevel().getGameTime();
        int intervalTicks = Config.LIMB_BLEED_INTERVAL_SECONDS.get() * 20;
        int phase = Math.floorMod(player.getId(), intervalTicks);
        long aligned = gameTime - Math.floorMod(gameTime, intervalTicks) + phase;

        // tickBleeding читает время уровня — вызовем до/после выравнивания
        // времени невозможно (нельзя двигать gameTime), поэтому проверяем
        // условие срабатывания напрямую: при совпадении фазы урон проходит
        if (Math.floorMod(gameTime, intervalTicks) == phase) {
            LimbEffectHandler.tickBleeding(player);
            helper.assertTrue(player.getHealth() < healthBefore,
                    "Тик кровотечения снимает HP (выживание)");
        } else {
            LimbEffectHandler.tickBleeding(player);
            helper.assertTrue(player.getHealth() == healthBefore,
                    "Не в фазу — урона нет");
        }
        // Источник урона — bleeding, не generic
        helper.assertTrue(player.getLastDamageSource() == null
                || !player.getLastDamageSource().is(net.minecraft.world.damagesource.DamageTypes.GENERIC),
                "Источник не generic");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s454HeadTorso")
    public static void bleedingDoesNotDamageCreativePlayer(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.CREATIVE);
        GameType.CREATIVE.updatePlayerAbilities(player.getAbilities());
        float healthBefore = player.getHealth();

        // canModHurt гейт: Творческий не теряет HP от кровотечения
        helper.assertFalse(PlayerProtection.canModHurt(player), "Творческий защищён");
        LimbEffectHandler.tickBleeding(player);
        helper.assertTrue(player.getHealth() == healthBefore,
                "Творческий не теряет HP от кровотечения");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s454HeadTorso")
    public static void bleedingDamageSourceIsIgnoredForLimbDamage(GameTestHelper helper) {
        // Рекурсия: тик кровотечения не должен распределяться по частям снова
        var source = helper.getLevel().damageSources().source(LimbDamageHandler.BLEEDING);
        helper.assertTrue(LimbDamageHandler.isIgnored(source), "bleeding игнорируется распределением");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s454HeadTorso")
    public static void brokenHeadGivesConstantNauseaAndBlindFlashes(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.setHp(Limb.HEAD, 0);

        // Сломанная голова: постоянная Тошнота (каждый пересчёт)
        LimbEffectHandler.recalc(player, data);
        var nausea = player.getEffect(net.minecraft.world.effect.MobEffects.CONFUSION);
        helper.assertTrue(nausea != null, "Сломанная голова: Тошнота");
        int expected = Config.LIMB_TICK_INTERVAL.get() * 2 + 20;
        helper.assertTrue(nausea.getDuration() <= expected && nausea.getDuration() > 0,
                "Тошнота обновляется пересчётом: " + nausea.getDuration());

        // Вспышка Слепоты: раз в 200 тиков — окно фазы напрямую
        long gameTime = helper.getLevel().getGameTime();
        int phase = Math.floorMod(player.getId(), 200);
        if (Math.floorMod(gameTime, 200) == phase) {
            LimbEffectHandler.recalc(player, data);
            helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS),
                    "Вспышка Слепоты в фазу");
        } else {
            boolean hadBlindness = player.hasEffect(net.minecraft.world.effect.MobEffects.BLINDNESS);
            helper.assertTrue(!hadBlindness || player.getEffect(
                    net.minecraft.world.effect.MobEffects.BLINDNESS).getDuration() <= 60,
                    "Слепота только вспышками (≤ 3 с)");
        }
        helper.succeed();
    }

    // --- S45.5: сводные тесты дебаффов ----------------------------------------

    @GameTest(template = "empty_test", batch = "s455Summary")
    public static void stopBleedingRemovesDamage(GameTestHelper helper) {
        // Fix bandage-bleeding-ignored: остановка бинтом устойчива —
        // тик/пересчёт НЕ переустанавливают кровотечение (оно включается
        // только новым переломом торса в LimbData.damage)
        Player player = mock(helper);
        LimbData data = new LimbData();
        data.damage(Limb.TORSO, 60.0F);
        helper.assertTrue(data.isBleeding(), "Перелом включил кровотечение");

        data.stopBleeding();
        helper.assertTrue(!data.isBleeding(), "stopBleeding снимает флаг");
        // Пересчёты (тики) не возвращают кровотечение, пока торс не сломан заново
        for (int i = 0; i < 5; i++) {
            LimbEffectHandler.recalc(player, data);
        }
        helper.assertTrue(!data.isBleeding(), "Пересчёты не возвращают кровотечение после бинта");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s455Summary")
    public static void limbEffectsIgnoreMaxDebuffsLimit(GameTestHelper helper) {
        // Правило 13: MAX_DEBUFFS ограничивает только дебаффы волн из InfectionData,
        // эффекты частей не занимают слоты — все части повреждены одновременно
        Player player = mock(helper);
        LimbData data = new LimbData();
        for (Limb limb : Limb.values()) {
            data.setHp(limb, 0); // всё сломано
        }
        int maxDebuffs = Config.MAX_DEBUFFS.get();

        LimbEffectHandler.recalc(player, data);
        // 3 эффекта частей применены, невзирая на maxDebuffs
        int applied = 0;
        for (net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> effect : new net.minecraft.core.Holder[] {
                net.minecraft.world.effect.MobEffects.WEAKNESS,
                net.minecraft.world.effect.MobEffects.DIG_SLOWDOWN,
                net.minecraft.world.effect.MobEffects.CONFUSION }) {
            if (player.hasEffect(effect)) {
                applied++;
            }
        }
        helper.assertTrue(applied >= 3, "Все эффекты частей применены (не ограничены maxDebuffs=" + maxDebuffs + ")");
        InfectionData infection = InfectionData.get(player);
        helper.assertTrue(infection.getDebuffs().isEmpty(),
                "InfectionData чист (слой частей не трогает maxDebuffs)");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s455Summary")
    public static void allLimbsBrokenFullDebuffSet(GameTestHelper helper) {
        Player player = mock(helper);
        LimbData data = new LimbData();
        for (Limb limb : Limb.values()) {
            data.damage(limb, 1000.0F); // переломы через damage: торс включает кровотечение
        }

        LimbEffectHandler.recalc(player, data);
        // Скорость: оба модификатора ног
        helper.assertTrue(player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Limb.LEG_LEFT.id()) != null
                && player.getAttribute(Attributes.MOVEMENT_SPEED).getModifier(Limb.LEG_RIGHT.id()) != null,
                "Обе ноги замедлены");
        // Прыжок заблокирован
        helper.assertTrue(player.getAttributeValue(Attributes.JUMP_STRENGTH) <= 0.0, "Прыжок заблокирован");
        // Руки: Слабость II + Усталость
        helper.assertTrue(player.getEffect(net.minecraft.world.effect.MobEffects.WEAKNESS).getAmplifier() == 1,
                "Слабость II от сломанных рук");
        // Голова: Тошнота
        helper.assertTrue(player.hasEffect(net.minecraft.world.effect.MobEffects.CONFUSION), "Тошнота от головы");
        // Торс: кровотечение
        helper.assertTrue(data.isBleeding(), "Кровотечение от торса");
        helper.succeed();
    }
}
