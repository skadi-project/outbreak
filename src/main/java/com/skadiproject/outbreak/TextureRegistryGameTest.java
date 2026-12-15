package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest реестра текстур (S14.2). Проверяется общая часть, доступная
 * на сервере: приоритет выбора, запасной вариант, согласованность с
 * каталогом. Клиентские классы здесь не участвуют.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class TextureRegistryGameTest {

    @GameTest(template = "empty_test")
    public void priorityDoubleOverVariant(GameTestHelper helper) {
        TextureRegistry.Entry entry = TextureRegistry.pick(true, "runner", MobOrigins.ZOMBIE);
        helper.assertTrue("player_double".equals(entry.id()),
                "двойник игрока должен быть приоритетнее вида и origin, получено " + entry.id());
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void priorityVariantOverOrigin(GameTestHelper helper) {
        TextureRegistry.Entry entry = TextureRegistry.pick(false, "runner", MobOrigins.SKELETON);
        helper.assertTrue("runner".equals(entry.id()),
                "вид должен быть приоритетнее origin, получено " + entry.id());
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void originUsedWhenNoVariant(GameTestHelper helper) {
        TextureRegistry.Entry entry = TextureRegistry.pick(false, null, MobOrigins.COW);
        helper.assertTrue("origin_cow".equals(entry.id()),
                "без вида должен выбираться носитель по origin, получено " + entry.id());
        // Решение 18: носители тоже на гуманоидной модели 64x64.
        helper.assertTrue(entry.archetype() == TextureRegistry.Archetype.HUMANOID,
                "у носителя должен быть архетип HUMANOID, получено " + entry.archetype());
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void baseFallback(GameTestHelper helper) {
        TextureRegistry.Entry entry = TextureRegistry.pick(false, null, 0);
        helper.assertTrue("infected_zombie".equals(entry.id()),
                "без вида и origin должна быть база, получено " + entry.id());
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void unknownVariantFallsBackToBase(GameTestHelper helper) {
        TextureRegistry.Entry entry = TextureRegistry.pick(false, "нет_такого_вида", 0);
        helper.assertTrue("infected_zombie".equals(entry.id()),
                "неизвестный вид должен давать базу, получено " + entry.id());
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void bossesMarkedAsBosses(GameTestHelper helper) {
        String[] bosses = {"patient_zero", "colossus", "hive_queen", "executioner", "necromancer"};
        for (String id : bosses) {
            TextureRegistry.Entry entry = TextureRegistry.byVariant(id);
            helper.assertTrue(entry != null, "босс " + id + " не зарегистрирован");
            helper.assertTrue(entry.boss(), "босс " + id + " должен быть помечен как босс");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void allVariantsAreHumanoid(GameTestHelper helper) {
        // Все 19 видов и боссов рисуются ванильным гуманоидом (PLAN 5.3).
        String[] variants = {"runner", "brute", "digger", "spitter", "screamer", "foreman",
                "climber", "tracker", "bomber", "phantom", "toxic", "armadillo", "mutant", "queen"};
        for (String id : variants) {
            TextureRegistry.Entry entry = TextureRegistry.byVariant(id);
            helper.assertTrue(entry != null, "вид " + id + " не зарегистрирован");
            helper.assertTrue(entry.archetype() == TextureRegistry.Archetype.HUMANOID,
                    "вид " + id + " должен быть гуманоидом, получено " + entry.archetype());
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void countsMatchCatalog(GameTestHelper helper) {
        // 19 видов и боссов + база + двойник = 21; носителей 16 (без жителя).
        helper.assertTrue(TextureRegistry.variantCount() == 21,
                "ожидалось 21 запись видов/боссов, получено " + TextureRegistry.variantCount());
        helper.assertTrue(TextureRegistry.carrierCount() == 24,
                "ожидалось 24 носителя (9 враждебных + 14 животных + зомби), получено " + TextureRegistry.carrierCount());
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void texturePathIsNamespaced(GameTestHelper helper) {
        TextureRegistry.Entry entry = TextureRegistry.byVariant("runner");
        helper.assertTrue(entry.textureLocation().getNamespace().equals(Outbreak.MODID),
                "текстура должна быть в пространстве имён мода: " + entry.textureLocation());
        helper.assertTrue(entry.textureLocation().getPath().endsWith(".png"),
                "путь текстуры должен оканчиваться на .png: " + entry.textureLocation());
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void archetypeSizesMatchModels(GameTestHelper helper) {
        // Размеры сверены с LayerDefinitions 1.21.1 (docs/models/ARCHETYPES.md).
        helper.assertTrue(TextureRegistry.Archetype.HUMANOID.width() == 64
                        && TextureRegistry.Archetype.HUMANOID.height() == 64,
                "гуманоид 64x64");
        helper.assertTrue(TextureRegistry.Archetype.SKELETON.width() == 64
                        && TextureRegistry.Archetype.SKELETON.height() == 32,
                "скелет 64x32");
        helper.assertTrue(TextureRegistry.Archetype.WITCH.height() == 128,
                "ведьма 64x128");
        helper.assertTrue(TextureRegistry.Archetype.HORSE.height() == 64,
                "лошадь 64x64");
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void glowOnlyForListedVariants(GameTestHelper helper) {
        // Свечение есть только у видов из PLAN 5.3/5.4, у базового — нет.
        TextureRegistry.Entry base = TextureRegistry.byVariant("infected_zombie");
        helper.assertTrue(!base.hasGlow(), "у базового зомби не должно быть свечения");

        String[] glowing = {"digger", "spitter", "screamer", "bomber", "phantom", "toxic",
                "mutant", "queen", "patient_zero", "colossus", "hive_queen",
                "executioner", "necromancer"};
        for (String id : glowing) {
            TextureRegistry.Entry entry = TextureRegistry.byVariant(id);
            helper.assertTrue(entry.hasGlow(), "у " + id + " должен быть слой свечения");
            helper.assertTrue(entry.glowLocation().getPath().endsWith("_glow.png"),
                    "путь свечения " + id + " должен оканчиваться на _glow.png");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void noGlowForPlainVariants(GameTestHelper helper) {
        String[] plainVariants = {"runner", "brute", "foreman", "climber", "tracker", "armadillo"};
        for (String id : plainVariants) {
            TextureRegistry.Entry entry = TextureRegistry.byVariant(id);
            helper.assertTrue(entry != null, "вид " + id + " не зарегистрирован");
            helper.assertTrue(!entry.hasGlow(), "у вида " + id + " не должно быть свечения");
            helper.assertTrue(entry.glowLocation() == null,
                    "glowLocation вида " + id + " должен быть null");
        }
        String[] plainCarriers = {"origin_zombie", "origin_cow", "origin_sheep"};
        for (String id : plainCarriers) {
            TextureRegistry.Entry entry = TextureRegistry.byOrigin(
                    id.equals("origin_zombie") ? MobOrigins.ZOMBIE
                            : id.equals("origin_cow") ? MobOrigins.COW : MobOrigins.SHEEP);
            helper.assertTrue(entry != null && entry.id().equals(id),
                    "носитель " + id + " не зарегистрирован по origin");
            helper.assertTrue(!entry.hasGlow(), "у носителя " + id + " не должно быть свечения");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test")
    public void allCarriersUseHumanoidModel(GameTestHelper helper) {
        // Решение 18: рендерер один (ZombieModel 64x64), поэтому текстуры
        // всех носителей обязаны быть 64x64 с гуманоидной раскладкой.
        int[] origins = {MobOrigins.ZOMBIE, MobOrigins.SKELETON, MobOrigins.CREEPER,
                MobOrigins.SPIDER, MobOrigins.ENDERMAN, MobOrigins.WITCH, MobOrigins.DROWNED,
                MobOrigins.HUSK, MobOrigins.STRAY, MobOrigins.CAVE_SPIDER, MobOrigins.COW,
                MobOrigins.PIG, MobOrigins.SHEEP, MobOrigins.CHICKEN, MobOrigins.HORSE,
                MobOrigins.RABBIT};
        for (int origin : origins) {
            TextureRegistry.Entry entry = TextureRegistry.byOrigin(origin);
            helper.assertTrue(entry != null, "нет носителя для origin " + origin);
            helper.assertTrue(entry.archetype() == TextureRegistry.Archetype.HUMANOID,
                    entry.id() + ": архетип " + entry.archetype() + ", ожидался HUMANOID");
            helper.assertTrue(entry.archetype().width() == 64 && entry.archetype().height() == 64,
                    entry.id() + ": размер текстуры должен быть 64x64");
        }
        helper.succeed();
    }
}
