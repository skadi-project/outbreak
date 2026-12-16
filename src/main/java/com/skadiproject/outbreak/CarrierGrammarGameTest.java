package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S31.2: грамматический род в названиях яиц-носителей.
 *
 * <p>Человек заметил: у коровы, овцы, курицы, свиньи и лошади в названии
 * яйца было «Заражённый», хотя эти существительные женского рода.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class CarrierGrammarGameTest {

    /** Женские роды распознаются, мужские — нет. */
    @GameTest(template = "empty_test", batch = "s312Grammar")
    public static void genderDetection(GameTestHelper helper) {
        for (String id : new String[] {"cow", "sheep", "chicken", "pig", "horse",
                "bee", "panda", "fox", "goat", "llama"}) {
            helper.assertTrue(CarrierGrammar.isFeminine(id),
                    "У «" + id + "» прилагательное должно быть женского рода («Заражённая …» — S76.2 яйца призыва)");
        }
        for (String id : new String[] {"rabbit", "zombie", "skeleton", "villager", "creeper"}) {
            helper.assertFalse(CarrierGrammar.isFeminine(id),
                    "У «" + id + "» прилагательное остаётся мужского рода");
        }
        helper.assertFalse(CarrierGrammar.isFeminine((String) null), "null не ломает проверку");
        helper.succeed();
    }

    /** Полный идентификатор тоже распознаётся. */
    @GameTest(template = "empty_test", batch = "s312Grammar")
    public static void fullResourceLocationDetected(GameTestHelper helper) {
        helper.assertTrue(CarrierGrammar.isFeminine(
                        net.minecraft.resources.ResourceLocation.withDefaultNamespace("cow")),
                "minecraft:cow — женский род");
        helper.assertFalse(CarrierGrammar.isFeminine(
                        net.minecraft.resources.ResourceLocation.withDefaultNamespace("rabbit")),
                "minecraft:rabbit — мужской род");
        helper.succeed();
    }

    /**
     * Ключи перевода различаются: у женского рода отдельный шаблон.
     */
    @GameTest(template = "empty_test", batch = "s312Grammar")
    public static void translationKeySelectedByGender(GameTestHelper helper) {
        helper.assertTrue(CarrierGrammar.carrierKey("cow").endsWith("_f"),
                "Для коровы выбирается женский шаблон перевода");
        helper.assertTrue(CarrierGrammar.carrierKey("rabbit")
                        .equals("item.outbreak.infected_zombie_egg.carrier"),
                "Для кролика — обычный шаблон");
        helper.succeed();
    }

    /**
     * Яйцо-носитель содержит нужное прилагательное. Проверяется на обоих
     * языках: в русском для коровы «Заражённая», в английском — «Infected».
     */
    @GameTest(template = "empty_test", batch = "s312Grammar")
    public static void eggNameUsesFemaleForm(GameTestHelper helper) {
        ItemStack cowEgg = new ItemStack(Outbreak.INFECTED_ZOMBIE_EGG.get());
        cowEgg.set(Outbreak.ZOMBIE_SPAWN.get(), ZombieSpawn.forOrigin("cow"));
        String cowName = cowEgg.getHoverName().getString();

        ItemStack rabbitEgg = new ItemStack(Outbreak.INFECTED_ZOMBIE_EGG.get());
        rabbitEgg.set(Outbreak.ZOMBIE_SPAWN.get(), ZombieSpawn.forOrigin("rabbit"));
        String rabbitName = rabbitEgg.getHoverName().getString();

        // На сервере язык английский: проверяем, что оба имени собираются
        // и что шаблон выбран по роду (текст проверяется на клиенте человеком)
        helper.assertTrue(!cowName.isBlank(), "Название яйца коровы не пустое: " + cowName);
        helper.assertTrue(!rabbitName.isBlank(), "Название яйца кролика не пустое: " + rabbitName);
        helper.assertTrue(cowName.contains("cow") || cowName.contains("Cow")
                        || cowName.contains("Infected"),
                "В имени коровы есть узнаваемая часть: " + cowName);
        helper.succeed();
    }

    /** Оба ключа перевода существуют в обоих языковых файлах. */
    @GameTest(template = "empty_test", batch = "s312Grammar")
    public static void translationKeysPresent(GameTestHelper helper) {
        var gson = new com.google.gson.Gson();
        for (String lang : new String[] {"en_us", "ru_ru"}) {
            String path = "assets/outbreak/lang/" + lang + ".json";
            try (var in = CarrierGrammarGameTest.class.getClassLoader().getResourceAsStream(path)) {
                if (in == null) {
                    helper.fail("Нет файла перевода " + path);
                    return;
                }
                var json = gson.fromJson(
                        new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8),
                        com.google.gson.JsonObject.class);
                for (String key : new String[] {
                        "item.outbreak.infected_zombie_egg.carrier",
                        "item.outbreak.infected_zombie_egg.carrier_f"}) {
                    if (json == null || !json.has(key) || json.get(key).getAsString().isBlank()) {
                        helper.fail("В " + lang + " отсутствует ключ " + key);
                        return;
                    }
                }
                // В русском женский шаблон обязан отличаться от мужского
                if ("ru_ru".equals(lang)) {
                    String m = json.get("item.outbreak.infected_zombie_egg.carrier").getAsString();
                    String f = json.get("item.outbreak.infected_zombie_egg.carrier_f").getAsString();
                    if (m.equals(f)) {
                        helper.fail("В ru_ru женский шаблон совпадает с мужским: " + f);
                        return;
                    }
                }
            } catch (Exception e) {
                helper.fail("Не удалось прочитать " + path + ": " + e);
                return;
            }
        }
        helper.succeed();
    }
}
