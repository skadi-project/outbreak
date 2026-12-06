package com.skadiproject.outbreak;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

/**
 * Проверка наличия текстуры и запасной вариант (S19.5).
 *
 * <p>Если файл текстуры пропал (битый ресурспак, неполная сборка, чужой мод
 * удалил файл), клиент без проверки рисует фиолетово-чёрный шаблон. Вместо
 * этого отдаём текстуру 1.0 — зомби выглядит как раньше, но игра не ломается.
 *
 * <p>Предупреждение пишется <b>один раз на идентификатор</b>: при сотне
 * зомби в кадре иначе получилось бы сто строк в логе за кадр.
 *
 * <p>Класс без клиентских зависимостей (только {@link ResourceManager}),
 * поэтому проверяется серверным GameTest.
 */
public final class TextureFallback {

    /** Множество уже предупреждённых id — предупреждаем один раз. */
    private static final Set<String> WARNED = ConcurrentHashMap.newKeySet();

    /** Счётчик проверок — для тестов. */
    private static final java.util.concurrent.atomic.AtomicLong CHECKS =
            new java.util.concurrent.atomic.AtomicLong();

    private TextureFallback() {
    }

    /**
     * Есть ли файл текстуры по этому пути. Путь с расшением и префиксом
     * {@code textures/}; проверяется через менеджер ресурсов, поэтому
     * работает и для ресурспаков, подменяющих текстуру.
     */
    public static boolean exists(ResourceManager resources, ResourceLocation location) {
        return check(resources, location) == Problem.NONE;
    }

    /** Что не так с файлом текстуры. */
    public enum Problem {
        /** Файл на месте и похож на PNG. */
        NONE,
        /** Файла нет. */
        MISSING,
        /** Файл есть, но не PNG (битый или чужой формат). */
        CORRUPT
    }

    /** Проверка файла: есть ли и начинается ли он с сигнатуры PNG. */
    static Problem check(ResourceManager resources, ResourceLocation location) {
        CHECKS.incrementAndGet();
        try {
            var resource = resources.getResource(location);
            if (resource.isEmpty()) {
                return Problem.MISSING;
            }
            try (var in = resource.get().open()) {
                // Сигнатура PNG: 89 50 4E 47 0D 0A 1A 0A.
                byte[] head = in.readNBytes(8);
                if (head.length < 8
                        || (head[0] & 0xFF) != 0x89 || head[1] != 'P'
                        || head[2] != 'N' || head[3] != 'G') {
                    return Problem.CORRUPT;
                }
            }
            return Problem.NONE;
        } catch (java.io.IOException | RuntimeException e) {
            return Problem.CORRUPT;
        }
    }

    /**
     * Выбрать текстуру с запасным вариантом: если файла нет — вернуть
     * {@code fallback} и один раз предупредить.
     *
     * @param id        идентификатор вида (для лога и дедупликации)
     * @param wanted    желаемая текстура
     * @param fallback  запасная текстура (вид 1.0)
     */
    public static ResourceLocation resolve(ResourceManager resources, String id,
                                            ResourceLocation wanted, ResourceLocation fallback) {
        if (wanted == null) {
            return fallback;
        }
        Problem problem = check(resources, wanted);
        if (problem == Problem.NONE) {
            return wanted;
        }
        if (WARNED.add(id)) {
            String what = problem == Problem.MISSING ? "не найдена" : "повреждена";
            Outbreak.LOGGER.warn("[Outbreak] Текстура вида '{}' {} ({}), используется вид 1.0. "
                    + "Это предупреждение выводится один раз на вид.",
                    id, what, wanted);
        }
        return fallback;
    }

    /** Сбросить память предупреждений (для тестов). */
    static void resetForTests() {
        WARNED.clear();
        CHECKS.set(0);
    }

    /** Сколько раз предупреждали этот id. */
    static boolean warned(String id) {
        return WARNED.contains(id);
    }

    /** Сколько раз проверяли наличие. */
    static long checkCount() {
        return CHECKS.get();
    }
}
