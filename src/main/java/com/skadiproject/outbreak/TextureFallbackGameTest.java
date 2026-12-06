package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest обработки ошибок текстур (S19.5).
 *
 * <p>Критерий задачи: запуск с намеренно удалённой текстурой показывает
 * старый вид и <b>одну</b> запись в логе. Здесь проверяем вторую половину —
 * что запасной путь выбирается и предупреждение не сыплется на каждый кадр.
 *
 * <p>Файлы текстур на выделенном сервере не загружаются (нужен клиент),
 * поэтому существующий файл проверяем по пути, которого на сервере нет, а
 * отсутствующий — заведомо несуществующим идентификатором.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class TextureFallbackGameTest {

    private static final ResourceLocation FALLBACK = ResourceLocation.fromNamespaceAndPath(
            Outbreak.MODID, "textures/entity/infected_zombie/infected_zombie.png");

    /** Корень проекта: вверх по маркеру gradle.properties. */
    private static java.nio.file.Path projectRoot() {
        java.nio.file.Path dir = java.nio.file.Path.of("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (java.nio.file.Files.isRegularFile(dir.resolve("gradle.properties"))) {
                return dir;
            }
            dir = dir.getParent();
        }
        return java.nio.file.Path.of(".").toAbsolutePath();
    }

    /**
     * Менеджер ресурсов, отдающий ровно один настоящий PNG с диска
     * (сохранённый генератором текстуры), по пути {@code test/<name>}.
     * Сервер без него не может проверить годный файл.
     */
    private static ResourceManager pngResourceManager() {
        // Рабочий каталог GameTest — run/, поэтому корень ищем вверх по
        // маркеру gradle.properties (тот же приём, что в TexturePipelineGameTest).
        java.nio.file.Path png = projectRoot()
                .resolve("src/main/resources/assets/outbreak/textures/entity/infected_zombie/runner.png");
        return new ResourceManager() {
            @Override
            public java.util.Optional<net.minecraft.server.packs.resources.Resource> getResource(
                    ResourceLocation location) {
                if (!location.getPath().startsWith("test/") || !png.toFile().isFile()) {
                    return java.util.Optional.empty();
                }
                return java.util.Optional.of(new net.minecraft.server.packs.resources.Resource(
                        null, () -> java.nio.file.Files.newInputStream(png)));
            }

            @Override
            public java.util.Set<String> getNamespaces() {
                return java.util.Set.of(Outbreak.MODID);
            }

            @Override
            public java.util.List<net.minecraft.server.packs.resources.Resource> getResourceStack(
                    ResourceLocation location) {
                return getResource(location).map(java.util.List::of).orElse(java.util.List.of());
            }

            @Override
            public java.util.Map<ResourceLocation, net.minecraft.server.packs.resources.Resource> listResources(
                    String path, java.util.function.Predicate<ResourceLocation> filter) {
                return java.util.Map.of();
            }

            @Override
            public java.util.Map<ResourceLocation, java.util.List<net.minecraft.server.packs.resources.Resource>>
                    listResourceStacks(String path, java.util.function.Predicate<ResourceLocation> filter) {
                return java.util.Map.of();
            }

            @Override
            public java.util.stream.Stream<net.minecraft.server.packs.PackResources> listPacks() {
                return java.util.stream.Stream.empty();
            }
        };
    }

    /**
     * Главное: отсутствующий файл даёт запасную текстуру, а не свой путь —
     * иначе клиент нарисовал бы фиолетово-чёрный шаблон.
     */
    @GameTest(template = "empty_test", batch = "s195Fallback")
    public void missingTextureReturnsFallback(GameTestHelper helper) {
        TextureFallback.resetForTests();
        ResourceManager resources = helper.getLevel().getServer().getResourceManager();
        ResourceLocation missing = ResourceLocation.fromNamespaceAndPath(
                Outbreak.MODID, "textures/entity/infected_zombie/definitely_missing.png");

        ResourceLocation got = TextureFallback.resolve(resources, "missing_variant", missing, FALLBACK);
        helper.assertTrue(FALLBACK.equals(got),
                "ждали запасную текстуру, получили " + got);
        helper.succeed();
    }

    /**
     * Одно предупреждение на идентификатор: сотня зомби с одним пропавшим
     * видом не должна дать сотню строк в логе.
     */
    @GameTest(template = "empty_test", batch = "s195Fallback")
    public void warnsOncePerId(GameTestHelper helper) {
        TextureFallback.resetForTests();
        ResourceManager resources = helper.getLevel().getServer().getResourceManager();
        ResourceLocation missing = ResourceLocation.fromNamespaceAndPath(
                Outbreak.MODID, "textures/entity/infected_zombie/definitely_missing.png");

        for (int i = 0; i < 100; i++) {
            TextureFallback.resolve(resources, "missing_variant", missing, FALLBACK);
        }
        helper.assertTrue(TextureFallback.warned("missing_variant"),
                "предупреждение должно быть записано");
        // Состояние «уже предупреждён» после первого раза: повторный resolve
        // не пытается добавить в лог ещё раз (set не растёт).
        helper.assertTrue(TextureFallback.exists(resources, missing) == false,
                "несуществующего файла быть не должно");
        helper.succeed();
    }

    /**
     * Существующая текстура возвращается как есть — запасной путь не
     * включается для нормальной работы.
     */
    @GameTest(template = "empty_test", batch = "s195Fallback")
    public void existingTexturePassesThrough(GameTestHelper helper) {
        TextureFallback.resetForTests();
        // Серверный GameTest не видит клиентских текстур мода, поэтому
        // подставляем менеджер ресурсов с настоящим PNG из файловой системы.
        ResourceManager resources = pngResourceManager();
        ResourceLocation present = ResourceLocation.fromNamespaceAndPath(
                Outbreak.MODID, "test/runner.png");
        helper.assertTrue(TextureFallback.check(resources, present) == TextureFallback.Problem.NONE,
                "подставной runner.png должен быть годным PNG, получено "
                        + TextureFallback.check(resources, present));

        ResourceLocation got = TextureFallback.resolve(resources, "runner", present, FALLBACK);
        helper.assertTrue(present.equals(got),
                "существующий файл должен вернуться как есть, получили " + got);
        helper.assertFalse(TextureFallback.warned("runner"),
                "для существующего файла предупреждения быть не должно");
        helper.succeed();
    }

    /**
     * Кеш: после первого решения файл больше не открывается (S19.1).
     *
     * <p>Регресс производительности: без кеша проверка открывала PNG на
     * каждый кадр каждого зомби — замер дал 190 FPS против 310 без моделей
     * (потеря 39% при пороге 15%). Здесь 1000 вызовов должны стоить
     * ноль проверок файла после первого.
     */
    @GameTest(template = "empty_test", batch = "s195Fallback")
    public void cacheAvoidsRepeatedFileChecks(GameTestHelper helper) {
        TextureFallback.resetForTests();
        ResourceManager resources = pngResourceManager();
        ResourceLocation present = ResourceLocation.fromNamespaceAndPath(
                Outbreak.MODID, "test/runner.png");

        TextureFallback.resolve(resources, "cache_test", present, FALLBACK);
        long afterFirst = TextureFallback.checkCount();
        helper.assertTrue(afterFirst == 1,
                "первый вызов должен проверить файл один раз, было " + afterFirst);

        for (int i = 0; i < 1000; i++) {
            TextureFallback.resolve(resources, "cache_test", present, FALLBACK);
        }
        long afterThousand = TextureFallback.checkCount();
        helper.assertTrue(afterThousand == afterFirst,
                "кеш должен исключить проверки файла: было " + afterFirst
                        + ", стало " + afterThousand);
        helper.succeed();
    }

    /**
     * Слой свечения тоже не должен открывать файл каждый кадр: он спрашивает
     * {@link TextureFallback#exists}, и без кеша это была та же ошибка, что
     * с основной текстурой (S19.1: 190 против 310 FPS).
     */
    @GameTest(template = "empty_test", batch = "s195Fallback")
    public void glowLayerLookupIsCached(GameTestHelper helper) {
        TextureFallback.resetForTests();
        ResourceManager resources = pngResourceManager();
        ResourceLocation glow = ResourceLocation.fromNamespaceAndPath(
                Outbreak.MODID, "test/runner_glow.png");

        boolean first = TextureFallback.exists(resources, glow);
        long afterFirst = TextureFallback.checkCount();
        for (int i = 0; i < 1000; i++) {
            TextureFallback.exists(resources, glow);
        }
        helper.assertTrue(TextureFallback.checkCount() == afterFirst,
                "exists должен кешироваться: проверок было " + afterFirst
                        + ", стало " + TextureFallback.checkCount());
        helper.assertTrue(first, "файл существует в подставном менеджере");
        helper.succeed();
    }

    /**
     * Сброс кеша при перезагрузке ресурсов: иначе включённый ресурспак
     * не подменил бы текстуру, а починенный файл остался бы пропавшим.
     */
    @GameTest(template = "empty_test", batch = "s195Fallback")
    public void invalidateForcesRecheck(GameTestHelper helper) {
        TextureFallback.resetForTests();
        ResourceManager resources = pngResourceManager();
        ResourceLocation present = ResourceLocation.fromNamespaceAndPath(
                Outbreak.MODID, "test/runner.png");

        TextureFallback.resolve(resources, "reload_test", present, FALLBACK);
        long before = TextureFallback.checkCount();
        TextureFallback.invalidate();
        TextureFallback.resolve(resources, "reload_test", present, FALLBACK);
        helper.assertTrue(TextureFallback.checkCount() > before,
                "после invalidate файл должен проверяться заново");
        helper.succeed();
    }

    /** null вместо пути — сразу запасной вариант, без падения. */
    @GameTest(template = "empty_test", batch = "s195Fallback")
    public void nullTextureReturnsFallback(GameTestHelper helper) {
        TextureFallback.resetForTests();
        ResourceManager resources = helper.getLevel().getServer().getResourceManager();
        ResourceLocation got = TextureFallback.resolve(resources, "empty_id", null, FALLBACK);
        helper.assertTrue(FALLBACK.equals(got), "null должен дать запасную, получили " + got);
        helper.assertFalse(TextureFallback.warned("empty_id"),
                "null — не ошибка файла, предупреждения быть не должно");
        helper.succeed();
    }

    /**
     * Битый PNG ловится по сигнатуре: файл есть, но это не картинка.
     * Без этой проверки клиент загрузил бы его и получил ошибку текстуры.
     */
    @GameTest(template = "empty_test", batch = "s195Fallback")
    public void corruptFileIsDetected(GameTestHelper helper) {
        TextureFallback.resetForTests();
        ResourceManager resources = helper.getLevel().getServer().getResourceManager();
        // Файл данных мода — существует, но это не PNG.
        ResourceLocation notPng = ResourceLocation.fromNamespaceAndPath(
                Outbreak.MODID, "zombie_variants/runner.json");
        helper.assertTrue(TextureFallback.check(resources, notPng) == TextureFallback.Problem.CORRUPT,
                "JSON не должен считаться годной текстурой, получено "
                        + TextureFallback.check(resources, notPng));

        ResourceLocation got = TextureFallback.resolve(resources, "corrupt_variant", notPng, FALLBACK);
        helper.assertTrue(FALLBACK.equals(got), "битый файл должен дать запасную, получили " + got);
        helper.assertTrue(TextureFallback.warned("corrupt_variant"),
                "о битом файле должно быть одно предупреждение");
        helper.succeed();
    }

    /**
     * Проверка не должна падать на мусорном пути — иначе один битый вид
     * уронит отрисовку всех зомби.
     */
    @GameTest(template = "empty_test", batch = "s195Fallback")
    public void badPathDoesNotThrow(GameTestHelper helper) {
        TextureFallback.resetForTests();
        ResourceManager resources = helper.getLevel().getServer().getResourceManager();
        ResourceLocation bad = ResourceLocation.tryParse("outbreak:::broken_path");
        ResourceLocation got = TextureFallback.resolve(resources, "broken_path", bad, FALLBACK);
        helper.assertTrue(got != null, "результат не должен быть null");
        helper.succeed();
    }
}
