package com.skadiproject.outbreak;

import java.util.HashSet;
import java.util.Set;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Автотесты конвейера (S14.7): каждая запись реестра имеет файл текстуры,
 * и наоборот — в реестре нет сирот и лишних файлов. Согласованность
 * «каталог ↔ код ↔ ресурсы» проверяется здесь, генератор и каталог —
 * скриптами {@code zombie_textures.py} и {@code model_catalog.py}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class TexturePipelineGameTest {

    /**
     * Каталог ресурсов мода на диске. GameTest-сервер клиентские текстуры
     * не грузит, а рабочий каталог у него {@code run/}, поэтому корень
     * проекта ищется вверх по маркеру {@code gradle.properties}.
     */
    private static java.nio.file.Path resourceDir() {
        java.nio.file.Path dir = java.nio.file.Path.of("").toAbsolutePath();
        for (int i = 0; i < 6 && dir != null; i++) {
            if (java.nio.file.Files.isRegularFile(dir.resolve("gradle.properties"))) {
                return dir.resolve("src/main/resources/assets/outbreak");
            }
            dir = dir.getParent();
        }
        return java.nio.file.Path.of("src/main/resources/assets/outbreak");
    }

    private static boolean hasFile(String relative) {
        return java.nio.file.Files.isRegularFile(resourceDir().resolve(relative));
    }

    private static int[] pngSize(java.nio.file.Path file) throws java.io.IOException {
        byte[] b = new byte[24];
        try (var in = java.nio.file.Files.newInputStream(file)) {
            if (in.read(b) < 24) {
                return null;
            }
        }
        int w = ((b[16] & 0xFF) << 24) | ((b[17] & 0xFF) << 16) | ((b[18] & 0xFF) << 8) | (b[19] & 0xFF);
        int h = ((b[20] & 0xFF) << 24) | ((b[21] & 0xFF) << 16) | ((b[22] & 0xFF) << 8) | (b[23] & 0xFF);
        return new int[]{w, h};
    }

    /** Все id, которые реестр умеет рисовать (виды, боссы, база, двойник, носители). */
    private static Set<String> registryIds() {
        Set<String> ids = new HashSet<>();
        ids.add("infected_zombie");
        ids.add("player_double");
        for (String id : new String[]{"runner", "brute", "digger", "spitter", "screamer",
                "foreman", "climber", "tracker", "bomber", "phantom", "toxic", "armadillo",
                "mutant", "queen", "patient_zero", "colossus", "hive_queen", "executioner",
                "necromancer"}) {
            ids.add(id);
        }
        int[] origins = {MobOrigins.ZOMBIE, MobOrigins.SKELETON, MobOrigins.CREEPER,
                MobOrigins.SPIDER, MobOrigins.ENDERMAN, MobOrigins.WITCH, MobOrigins.DROWNED,
                MobOrigins.HUSK, MobOrigins.STRAY, MobOrigins.CAVE_SPIDER, MobOrigins.COW,
                MobOrigins.PIG, MobOrigins.SHEEP, MobOrigins.CHICKEN, MobOrigins.HORSE,
                MobOrigins.RABBIT};
        for (int origin : origins) {
            TextureRegistry.Entry entry = TextureRegistry.byOrigin(origin);
            if (entry != null) {
                ids.add(entry.id());
            }
        }
        return ids;
    }

    @GameTest(template = "empty_test", batch = "s147Pipeline")
    public void everyEntryHasTexture(GameTestHelper helper) {
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (String id : registryIds()) {
            if (!hasFile("textures/entity/infected_zombie/" + id + ".png")) {
                missing.add(id);
            }
        }
        helper.assertTrue(missing.isEmpty(), "нет файлов текстур: " + String.join(", ", missing));
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s147Pipeline")
    public void everyGlowEntryHasGlowTexture(GameTestHelper helper) {
        java.util.List<String> missing = new java.util.ArrayList<>();
        for (String id : registryIds()) {
            TextureRegistry.Entry entry = TextureRegistry.byVariant(id);
            if (entry == null || !entry.hasGlow()) {
                continue;
            }
            if (!hasFile("textures/entity/infected_zombie/" + id + "_glow.png")) {
                missing.add(id);
            }
        }
        helper.assertTrue(missing.isEmpty(), "нет слоёв свечения: " + String.join(", ", missing));
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s147Pipeline")
    public void noOrphanTextures(GameTestHelper helper) throws java.io.IOException {
        // Каждый PNG должен принадлежать записи реестра (или быть слоем свечения).
        java.util.Set<String> known = registryIds();
        java.nio.file.Path dir = resourceDir().resolve("textures/entity/infected_zombie");
        java.util.List<String> orphans = new java.util.ArrayList<>();
        try (var files = java.nio.file.Files.list(dir)) {
            for (var file : (Iterable<java.nio.file.Path>) files::iterator) {
                String name = file.getFileName().toString();
                if (!name.endsWith(".png")) {
                    continue;
                }
                String id = name.substring(0, name.length() - 4);
                if (id.endsWith("_glow")) {
                    id = id.substring(0, id.length() - "_glow".length());
                }
                if (!known.contains(id) && !id.equals("base") && !id.equals("zombie_villager")) {
                    orphans.add(name);
                }
            }
        }
        helper.assertTrue(orphans.isEmpty(), "сироты без записи в реестре: " + String.join(", ", orphans));
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s147Pipeline")
    public void doubleRotLayerExists(GameTestHelper helper) {
        helper.assertTrue(hasFile("textures/entity/zombie/double_rot.png"),
                "нет слоя гнили двойника: textures/entity/zombie/double_rot.png");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s147Pipeline")
    public void textureSizesMatchArchetype(GameTestHelper helper) throws java.io.IOException {
        // Размер PNG должен совпадать с моделью-владельцем: иначе часть
        // полотна не используется, а модель растянет текстуру.
        for (String id : registryIds()) {
            TextureRegistry.Entry entry = entryFor(id);
            if (entry == null) {
                continue;
            }
            java.nio.file.Path file = resourceDir().resolve(entry.texture().replace(".png", "") + ".png");
            if (!java.nio.file.Files.isRegularFile(file)) {
                file = resourceDir().resolve("textures/entity/infected_zombie/" + id + ".png");
            }
            helper.assertTrue(java.nio.file.Files.isRegularFile(file), "нет текстуры " + id);
            int[] size = pngSize(file);
            helper.assertTrue(size != null, "не удалось прочитать PNG " + id);
            helper.assertTrue(size[0] == entry.archetype().width()
                            && size[1] == entry.archetype().height(),
                    "размер текстуры " + id + " " + size[0] + "x" + size[1] + ", ожидался "
                            + entry.archetype().width() + "x" + entry.archetype().height());
        }
        helper.succeed();
    }

    /** Запись реестра по id (вид или носитель). */
    private static TextureRegistry.Entry entryFor(String id) {
        TextureRegistry.Entry entry = TextureRegistry.byVariant(id);
        if (entry != null) {
            return entry;
        }
        for (int origin : new int[]{MobOrigins.ZOMBIE, MobOrigins.SKELETON, MobOrigins.CREEPER,
                MobOrigins.SPIDER, MobOrigins.ENDERMAN, MobOrigins.WITCH, MobOrigins.DROWNED,
                MobOrigins.HUSK, MobOrigins.STRAY, MobOrigins.CAVE_SPIDER, MobOrigins.COW,
                MobOrigins.PIG, MobOrigins.SHEEP, MobOrigins.CHICKEN, MobOrigins.HORSE,
                MobOrigins.RABBIT}) {
            TextureRegistry.Entry c = TextureRegistry.byOrigin(origin);
            if (c != null && c.id().equals(id)) {
                return c;
            }
        }
        return null;
    }
}
