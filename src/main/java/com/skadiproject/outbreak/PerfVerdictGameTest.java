package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest вердикта производительности (S19.1).
 *
 * <p>Проверяем то, что реально сломалось на приёмке: замер с включённым
 * лимитом FPS дал 240 и 240 кадров/с, а команда выдала «СВЕРХ бюджета».
 * Равные числа при лимите — это упор в потолок, а не потеря.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class PerfVerdictGameTest {

    /** 240 FPS — кадр 4.1667 мс. */
    private static final long NS_240FPS = 4_166_667L;

    /**
     * Главный регресс: одинаковые числа при лимите FPS не «0% потери»
     * и не «СВЕРХ», а недостоверный замер.
     */
    @GameTest(template = "empty_test", batch = "s191Perf")
    public void sameNumbersUnderCapIsNotOver(GameTestHelper helper) {
        PerfVerdict.Verdict v = PerfVerdict.evaluate(NS_240FPS, NS_240FPS, true, 15);
        helper.assertTrue(v.kind() == PerfVerdict.Kind.CAPPED,
                "при равных числах и лимите ждали CAPPED, получили " + v.kind());
        helper.assertTrue(!v.ok(), "недостоверный замер не должен считаться «в бюджете»");
        helper.succeed();
    }

    /** Без лимита одинаковые числа — это шум, а не потеря; бюджет соблюдён. */
    @GameTest(template = "empty_test", batch = "s191Perf")
    public void identicalWithoutCapIsWithin(GameTestHelper helper) {
        PerfVerdict.Verdict v = PerfVerdict.evaluate(NS_240FPS, NS_240FPS, false, 15);
        helper.assertTrue(v.kind() == PerfVerdict.Kind.IDENTICAL,
                "без лимита равные числа — шум, получили " + v.kind());
        helper.assertTrue(v.ok(), "шум не должен считаться превышением");
        helper.succeed();
    }

    /** Потеря 5% при пороге 15% — в пределах. */
    @GameTest(template = "empty_test", batch = "s191Perf")
    public void smallDropWithinBudget(GameTestHelper helper) {
        // С моделями кадр длиннее: 4.1667 мс против 3.968 мс без моделей = 4.8% потери.
        long on = NS_240FPS;
        long off = NS_240FPS * 100 / 105;
        PerfVerdict.Verdict v = PerfVerdict.evaluate(on, off, false, 15);
        helper.assertTrue(v.kind() == PerfVerdict.Kind.WITHIN,
                "ждали WITHIN, получили " + v.kind() + " (" + v.message() + ")");
        helper.assertTrue(v.ok(), "5% при пороге 15% — в бюджете");
        helper.succeed();
    }

    /** Потеря 40% при пороге 15% — сверх. */
    @GameTest(template = "empty_test", batch = "s191Perf")
    public void largeDropIsOver(GameTestHelper helper) {
        // Кадр с моделями на 40% длиннее базового.
        long on = NS_240FPS;
        long off = NS_240FPS * 60 / 100;
        PerfVerdict.Verdict v = PerfVerdict.evaluate(on, off, false, 15);
        helper.assertTrue(v.kind() == PerfVerdict.Kind.OVER,
                "ждали OVER, получили " + v.kind());
        helper.assertTrue(!v.ok(), "40% при пороге 15% — сверх бюджета");
        helper.succeed();
    }

    /** С моделями быстрее — потери нет. */
    @GameTest(template = "empty_test", batch = "s191Perf")
    public void fasterWithModelsIsFine(GameTestHelper helper) {
        // С моделями кадр короче базового — потери нет.
        PerfVerdict.Verdict v = PerfVerdict.evaluate(NS_240FPS * 90 / 100, NS_240FPS, false, 15);
        helper.assertTrue(v.kind() == PerfVerdict.Kind.FASTER,
                "ждали FASTER, получили " + v.kind());
        helper.assertTrue(v.ok(), "быстрее — точно не превышение");
        helper.succeed();
    }

    /** Нет данных — вердикт невозможен и не «ОК». */
    @GameTest(template = "empty_test", batch = "s191Perf")
    public void noDataIsNotOk(GameTestHelper helper) {
        PerfVerdict.Verdict v = PerfVerdict.evaluate(0, NS_240FPS, false, 15);
        helper.assertTrue(v.kind() == PerfVerdict.Kind.NO_DATA, "ждали NO_DATA, получили " + v.kind());
        helper.assertTrue(!v.ok(), "без данных нельзя сказать «в бюджете»");
        helper.succeed();
    }

    /**
     * Порог из клиентского конфига (15%) — значение по умолчанию из PLAN 0.3,
     * и потеря ровно 15% не должна считаться превышением.
     */
    @GameTest(template = "empty_test", batch = "s191Perf")
    public void exactlyAtLimitIsWithin(GameTestHelper helper) {
        // Точные числа: 10 мс и 8.5 мс → потеря ровно 15%.
        long on = 10_000_000L;
        long off = 8_500_000L;
        PerfVerdict.Verdict v = PerfVerdict.evaluate(on, off, false, 15);
        helper.assertTrue(v.kind() == PerfVerdict.Kind.WITHIN,
                "ровно 15% при пороге 15% — в бюджете, получили " + v.kind() + " " + v.dropPercent());
        helper.succeed();
    }
}
