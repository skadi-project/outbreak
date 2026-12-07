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

    /**
     * Кеш решения: id → годная текстура или запасная (S19.1, замер FPS).
     *
     * <p>Без кеша {@link #resolve} открывал файл на каждый кадр для каждого
     * зомби: замер дал 190 FPS против 310 без моделей — потеря 39% при
     * пороге 15%. С кешем проверка идёт один раз на вид, дальше это
     * обращение к map.
     *
     * <p>Кеш сбрасывается при перезагрузке ресурспаков (F3+T), иначе
     * включённый пак не подменил бы текстуру до перезапуска.
     */
    private static final java.util.Map<String, ResourceLocation> CACHE =
            new ConcurrentHashMap<>();

    /**
     * Кеш «файл годен» для слоёв (свечение, усиление): те же причины, что
     * у {@link #CACHE}. Слои спрашивают только наличие, но без кеша это
     * было открытие PNG на каждый кадр каждого светящегося зомби.
     */
    private static final java.util.Map<ResourceLocation, Boolean> EXISTS_CACHE =
            new ConcurrentHashMap<>();

    private TextureFallback() {
    }

    /**
     * Есть ли файл текстуры по этому пути. Путь с расшением и префиксом
     * {@code textures/}; проверяется через менеджер ресурсов, поэтому
     * работает и для ресурспаков, подменяющих текстуру.
     */
    public static boolean exists(ResourceManager resources, ResourceLocation location) {
        Boolean cached = EXISTS_CACHE.get(location);
        if (cached != null) {
            return cached;
        }
        boolean ok = check(resources, location) == Problem.NONE;
        EXISTS_CACHE.put(location, ok);
        return ok;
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
        // Быстрый путь: решение уже принято для этого id (один раз на вид).
        ResourceLocation cached = CACHE.get(id);
        if (cached != null) {
            return cached;
        }
        Problem problem = check(resources, wanted);
        if (problem == Problem.NONE) {
            CACHE.put(id, wanted);
            return wanted;
        }
        if (WARNED.add(id)) {
            String what = problem == Problem.MISSING ? "не найдена" : "повреждена";
            Outbreak.LOGGER.warn("[Outbreak] Текстура вида '{}' {} ({}), используется вид 1.0. "
                    + "Это предупреждение выводится один раз на вид.",
                    id, what, wanted);
        }
        CACHE.put(id, fallback);
        return fallback;
    }

    /**
     * Сбросить кеш при перезагрузке ресурсов (F3+T, смена ресурспака).
     * Предупреждения тоже сбрасываются: если файл починили, о нём снова
     * стоит сказать, если он опять пропал.
     */
    public static void invalidate() {
        CACHE.clear();
        EXISTS_CACHE.clear();
        WARNED.clear();
    }

    /** Сбросить всё (для тестов и при старте/остановке сервера, S28.2). */
    public static void resetForTests() {
        CACHE.clear();
        EXISTS_CACHE.clear();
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
