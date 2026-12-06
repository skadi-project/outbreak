package com.skadiproject.outbreak;

/**
 * Вердикт по двум замерам производительности (S19.1).
 *
 * <p>Сравниваем время кадра, а не FPS: целые FPS округляются, и на большой
 * частоте разница в 2–3% теряется. При потере производительности кадр
 * становится ДОЛЬШЕ, и процент потери считается от времени кадра.
 *
 * <p>Класс без клиентских зависимостей: его проверяет серверный GameTest.
 * Отдельно разбирается случай «оба замера упёрлись в лимит FPS» — тогда
 * числа равны потолку, и делать вывод нельзя. Это была реальная ошибка:
 * при равных числах 240 vs 240 команда выдавала «СВЕРХ бюджета».
 */
public final class PerfVerdict {

    private PerfVerdict() {
    }

    /**
     * @param nsOn      среднее время кадра с моделями (наносекунды)
     * @param nsOff     среднее время кадра без моделей (наносекунды)
     * @param capped    замер шёл при включённом лимите FPS
     * @param limitPercent порог потери FPS из конфига
     */
    public static Verdict evaluate(long nsOn, long nsOff, boolean capped, int limitPercent) {
        if (nsOn <= 0 || nsOff <= 0) {
            return new Verdict(Kind.NO_DATA, 0.0, limitPercent, "Недостаточно данных для вердикта");
        }
        // Одинаковые числа при включённом лимите — упор в потолок.
        if (capped) {
            return new Verdict(Kind.CAPPED, 0.0, limitPercent,
                    "Замер упёрся в лимит FPS: сравнение недостоверно, снимите ограничение и повторите");
        }
        double dropPercent = (nsOn - nsOff) * 100.0 / nsOn;
        // Разница меньше 0.1% — это шум измерения, а не потеря.
        if (Math.abs(nsOn - nsOff) * 1000L < Math.max(nsOn, nsOff)) {
            return new Verdict(Kind.IDENTICAL, 0.0, limitPercent,
                    "Кадр не изменился (потеря < 0.1%)");
        }
        if (dropPercent <= 0) {
            return new Verdict(Kind.FASTER, dropPercent, limitPercent,
                    String.format("С моделями даже быстрее (кадр короче на %.1f%%)", -dropPercent));
        }
        // Допуск на границе: из-за округления наносекунд ровно 15% может
        // посчитаться как 15.0000001%. Порог — верхняя граница, не строгая.
        Kind kind = dropPercent <= limitPercent + 1e-6 ? Kind.WITHIN : Kind.OVER;
        return new Verdict(kind, dropPercent, limitPercent,
                String.format("Потеря %.1f%% при пороге %d%%", dropPercent, limitPercent));
    }

    /** Категория результата. */
    public enum Kind {
        /** Нет одного из замеров. */
        NO_DATA,
        /** Замер шёл с лимитом FPS — вердикт невозможен. */
        CAPPED,
        /** Кадр не изменился в пределах шума. */
        IDENTICAL,
        /** С моделями даже быстрее. */
        FASTER,
        /** Потеря в пределах порога. */
        WITHIN,
        /** Потеря сверх порога. */
        OVER
    }

    /** Результат: категория, процент потери, порог и человеческий текст. */
    public record Verdict(Kind kind, double dropPercent, int limitPercent, String message) {
        /** Укладывается ли потеря в бюджет (включая случаи без потери). */
        public boolean ok() {
            return kind != Kind.OVER && kind != Kind.CAPPED && kind != Kind.NO_DATA;
        }
    }
}
