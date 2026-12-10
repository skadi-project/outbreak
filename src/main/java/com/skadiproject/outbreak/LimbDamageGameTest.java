package com.skadiproject.outbreak;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.util.RandomSource;
import net.minecraft.world.damagesource.DamageSource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.4.0 (S44.2): тесты распределения урона по частям.
 *
 * <p>Выбор части по весам и направлениям — прямые вызовы с фиксированным
 * зерном (статистика 1000 бросков); классификация угла; игнорируемые
 * источники. Перелив сломанной части в торс, смерть от головы и
 * предупреждение проверяются интеграционно в {@code LimbCommandGameTest}
 * (S44.5) через {@code /outbreak limbs hurt} — только {@code ServerPlayer}.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class LimbDamageGameTest {

    /** Количество бросков для статистических проверок. */
    private static final int ROLLS = 1000;

    @GameTest(template = "empty_test", batch = "s442Damage")
    public static void frontHitsMostlyTorso(GameTestHelper helper) {
        Map<Limb, Integer> counts = roll(LimbDamageHandler.FRONT, ROLLS);
        int torso = counts.getOrDefault(Limb.TORSO, 0);
        int head = counts.getOrDefault(Limb.HEAD, 0);
        // Фронт: торс 40/100, голова 15/100, ноги 7+8
        helper.assertTrue(torso > ROLLS * 30 / 100, "Торс должен быть чаще 30%: " + torso);
        helper.assertTrue(head > ROLLS * 10 / 100, "Голова должна быть чаще 10%: " + head);
        helper.assertTrue(counts.getOrDefault(Limb.LEG_LEFT, 0) < ROLLS * 15 / 100,
                "Фронт: левая нога редка (7%): " + counts.getOrDefault(Limb.LEG_LEFT, 0));
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s442Damage")
    public static void backHitsTorsoAndLegsOnly(GameTestHelper helper) {
        Map<Limb, Integer> counts = roll(LimbDamageHandler.BACK, ROLLS);
        int torso = counts.getOrDefault(Limb.TORSO, 0);
        int legs = counts.getOrDefault(Limb.LEG_LEFT, 0) + counts.getOrDefault(Limb.LEG_RIGHT, 0);
        helper.assertTrue(counts.getOrDefault(Limb.ARM_LEFT, 0) + counts.getOrDefault(Limb.ARM_RIGHT, 0) == 0,
                "Тыл: руки недоступны");
        helper.assertTrue(counts.getOrDefault(Limb.HEAD, 0) == 0, "Тыл: голова недоступна");
        helper.assertTrue(torso > ROLLS * 45 / 100 && torso < ROLLS * 55 / 100,
                "Тыл: торс около 50%: " + torso);
        helper.assertTrue(legs > ROLLS * 45 / 100 && legs < ROLLS * 55 / 100,
                "Тыл: ноги около 50%: " + legs);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s442Damage")
    public static void sideHitsNearestArm(GameTestHelper helper) {
        // Левый бок: левая рука 40/100, правая недоступна
        Map<Limb, Integer> left = roll(LimbDamageHandler.weightsForAngle(-90.0), ROLLS);
        helper.assertTrue(left.getOrDefault(Limb.ARM_LEFT, 0) > ROLLS * 35 / 100,
                "Левый бок: левая рука чаще 35%: " + left.getOrDefault(Limb.ARM_LEFT, 0));
        helper.assertTrue(left.getOrDefault(Limb.ARM_RIGHT, 0) == 0, "Левый бок: правая рука недоступна");

        // Правый бок: зеркально
        Map<Limb, Integer> right = roll(LimbDamageHandler.weightsForAngle(90.0), ROLLS);
        helper.assertTrue(right.getOrDefault(Limb.ARM_RIGHT, 0) > ROLLS * 35 / 100,
                "Правый бок: правая рука чаще 35%: " + right.getOrDefault(Limb.ARM_RIGHT, 0));
        helper.assertTrue(right.getOrDefault(Limb.ARM_LEFT, 0) == 0, "Правый бок: левая рука недоступна");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s442Damage")
    public static void scatteredRarelyHitsHead(GameTestHelper helper) {
        Map<Limb, Integer> counts = roll(LimbDamageHandler.SCATTERED, ROLLS);
        int head = counts.getOrDefault(Limb.HEAD, 0);
        int torso = counts.getOrDefault(Limb.TORSO, 0);
        // Рассеянный: голова 3/100, торс 45/100
        helper.assertTrue(head < ROLLS * 5 / 100, "Голова реже 5%: " + head);
        helper.assertTrue(torso > ROLLS * 40 / 100, "Торс чаще 40%: " + torso);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s442Damage")
    public static void angleClassificationAndNormalization(GameTestHelper helper) {
        // Классификация по углу (границы SPEC 1.3)
        helper.assertTrue(LimbDamageHandler.weightsForAngle(0.0) == LimbDamageHandler.FRONT, "0° = фронт");
        helper.assertTrue(LimbDamageHandler.weightsForAngle(-45.0) == LimbDamageHandler.FRONT, "-45° = фронт");
        helper.assertTrue(LimbDamageHandler.weightsForAngle(60.0) == LimbDamageHandler.FRONT, "60° = фронт (граница)");
        helper.assertTrue(LimbDamageHandler.weightsForAngle(180.0) == LimbDamageHandler.BACK, "180° = тыл");
        helper.assertTrue(LimbDamageHandler.weightsForAngle(-170.0) == LimbDamageHandler.BACK, "-170° = тыл");
        helper.assertTrue(LimbDamageHandler.weightsForAngle(-90.0) != LimbDamageHandler.FRONT
                && LimbDamageHandler.weightsForAngle(-90.0) != LimbDamageHandler.BACK, "-90° = бок");
        helper.assertTrue(LimbDamageHandler.weightsForAngle(90.0) == LimbDamageHandler.RIGHT, "90° = правый бок");
        helper.assertTrue(LimbDamageHandler.weightsForAngle(-90.0) == LimbDamageHandler.LEFT, "-90° = левый бок");

        // Нормализация угла в −180..180
        helper.assertTrue(LimbDamageHandler.normalizeAngle(190.0) == -170.0, "190 → -170");
        helper.assertTrue(LimbDamageHandler.normalizeAngle(-190.0) == 170.0, "-190 → 170");
        helper.assertTrue(LimbDamageHandler.normalizeAngle(360.0) == 0.0, "360 → 0");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s442Damage")
    public static void lowProfileOriginsScaleLegs(GameTestHelper helper) {
        // Вес-масштабирование для крипероподобных/паукообразных проверяется через
        // статистику: BACK с множителем ног ×2 — ноги чаще торса.
        // Сам мультипликатор живёт в directionalWeights (нужна сущность) — здесь
        // проверяем инвариант масштабирования весов на копии BACK
        List<LimbDamageHandler.Weight> scaled = new java.util.ArrayList<>();
        for (LimbDamageHandler.Weight w : LimbDamageHandler.BACK) {
            int weight = (w.limb() == Limb.LEG_LEFT || w.limb() == Limb.LEG_RIGHT) ? w.weight() * 2 : w.weight();
            scaled.add(new LimbDamageHandler.Weight(w.limb(), weight));
        }
        Map<Limb, Integer> counts = roll(scaled, ROLLS);
        int legs = counts.getOrDefault(Limb.LEG_LEFT, 0) + counts.getOrDefault(Limb.LEG_RIGHT, 0);
        int torso = counts.getOrDefault(Limb.TORSO, 0);
        // Веса: торс 50, ноги 100 (25×2×2) → доля ног 2/3
        helper.assertTrue(legs > ROLLS * 60 / 100, "Ноги ×2: доля ног > 60%: " + legs);
        helper.assertTrue(legs < 2 * torso + ROLLS / 10 && legs > 2 * torso - ROLLS / 10,
                "Ноги примерно в 2 раза больше торса: " + legs + " vs " + torso);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s442Damage")
    public static void ignoredDamageSources(GameTestHelper helper) {
        // Голод и /kill не повреждают части (д13)
        DamageSource starve = helper.getLevel().damageSources().starve();
        DamageSource kill = helper.getLevel().damageSources().genericKill();
        helper.assertTrue(LimbDamageHandler.isIgnored(starve), "Голод должен игнорироваться");
        helper.assertTrue(LimbDamageHandler.isIgnored(kill), "/kill должен игнорироваться");
        DamageSource fall = helper.getLevel().damageSources().fall();
        helper.assertTrue(!LimbDamageHandler.isIgnored(fall), "Падение не игнорируется");
        DamageSource lava = helper.getLevel().damageSources().lava();
        helper.assertTrue(!LimbDamageHandler.isIgnored(lava), "Лава не игнорируется");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s443Fall")
    public static void smallFallDoesNotDamageLimbs(GameTestHelper helper) {
        LimbData data = new LimbData();
        LimbDamageHandler.applyFallDamage(data, 2.0F, 2.0F, RandomSource.create(1L));
        // 2 < fallMinDamage (3): части целы
        helper.assertTrue(data.hp(Limb.LEG_LEFT) == Limb.LEG_LEFT.maxHp()
                && data.hp(Limb.LEG_RIGHT) == Limb.LEG_RIGHT.maxHp(), "Малое падение не бьёт по ногам");
        helper.assertTrue(data.hp(Limb.ARM_LEFT) == Limb.ARM_LEFT.maxHp(), "Руки не тронуты");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s443Fall")
    public static void mediumFallDamagesOneLeg(GameTestHelper helper) {
        // 100 проб с разными зернами: ровно одна нога повреждена, руки целы
        int both = 0;
        for (long seed = 0; seed < 100; seed++) {
            LimbData data = new LimbData();
            LimbDamageHandler.applyFallDamage(data, 5.0F, 5.0F, RandomSource.create(seed));
            boolean left = data.hp(Limb.LEG_LEFT) < Limb.LEG_LEFT.maxHp();
            boolean right = data.hp(Limb.LEG_RIGHT) < Limb.LEG_RIGHT.maxHp();
            if (left && right) {
                both++;
            }
            if (left != right && data.hp(Limb.LEG_LEFT) == 25 && data.hp(Limb.LEG_RIGHT) == 25) {
                helper.fail("Среднее падение не должно бить по обеим ногам");
            }
            if (data.hp(Limb.ARM_LEFT) != Limb.ARM_LEFT.maxHp()
                    || data.hp(Limb.HEAD) != Limb.HEAD.maxHp()
                    || data.hp(Limb.TORSO) != Limb.TORSO.maxHp()) {
                helper.fail("Среднее падение задело не-ногу");
            }
        }
        helper.assertTrue(both == 0, "Среднее падение — всегда одна нога: " + both);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s443Fall")
    public static void severeFallDamagesBothLegs(GameTestHelper helper) {
        LimbData data = new LimbData();
        // 10 >= 2 × fallMinDamage (6): обе ноги поровну
        LimbDamageHandler.applyFallDamage(data, 10.0F, 10.0F, RandomSource.create(7L));
        helper.assertTrue(data.hp(Limb.LEG_LEFT) == 25 && data.hp(Limb.LEG_RIGHT) == 25,
                "Обе ноги по 25 (10/2): " + data.hp(Limb.LEG_LEFT) + "/" + data.hp(Limb.LEG_RIGHT));
        helper.assertTrue(data.hp(Limb.ARM_LEFT) == Limb.ARM_LEFT.maxHp(), "Руки не тронуты");
        helper.assertTrue(data.hp(Limb.HEAD) == Limb.HEAD.maxHp(), "Голова не тронута");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s443Fall")
    public static void headTraumaDamageIsIgnored(GameTestHelper helper) {
        // Рекурсия: собственный урон head_trauma не распределяется по частям
        DamageSource headTrauma = helper.getLevel().damageSources()
                .source(LimbDamageHandler.HEAD_TRAUMA);
        helper.assertTrue(LimbDamageHandler.isIgnored(headTrauma), "head_trauma должен игнорироваться");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s443Fall")
    public static void headDeathConditions(GameTestHelper helper) {
        // Решение о смерти: сломанная голова + headBreakFatal (дефолт true)
        helper.assertTrue(Config.LIMB_HEAD_BREAK_FATAL.get(), "headBreakFatal по умолчанию true");
        // Голова 0 → после урона afterDamage обязан убить: проверка чистых условий
        // (сам hurt требует ServerPlayer — интеграционно в S44.6 человеком)
        LimbData data = new LimbData();
        data.setHp(Limb.HEAD, 0);
        helper.assertTrue(data.isBroken(Limb.HEAD), "Голова сломана при 0");
        data.setHp(Limb.HEAD, 5);
        helper.assertTrue(!data.isBroken(Limb.HEAD) && data.isCriticallyInjured(Limb.HEAD),
                "5/60 = тяжело ранена, не сломана");

        // Warning-условие: критична, но предупреждения ещё не было
        helper.assertTrue(data.isCriticallyInjured(Limb.HEAD) && !data.isHeadWarned(),
                "Условие предупреждения выполнено");
        data.setHeadWarned(true);
        helper.assertTrue(data.isHeadWarned(), "Повторное предупреждение подавляется флагом");
        helper.succeed();
    }

    // --- Хелперы -----------------------------------------------------------

    private static Map<Limb, Integer> roll(List<LimbDamageHandler.Weight> weights, int count) {
        Map<Limb, Integer> counts = new EnumMap<>(Limb.class);
        RandomSource random = RandomSource.create(42L);
        for (int i = 0; i < count; i++) {
            counts.merge(LimbDamageHandler.pick(weights, random), 1, Integer::sum);
        }
        return counts;
    }
}
