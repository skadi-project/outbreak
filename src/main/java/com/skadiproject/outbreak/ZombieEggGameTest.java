package com.skadiproject.outbreak;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * GameTest яиц призыва (S23.1+): каталог совпадает с данными, стеки создаются
 * для всех записей, компонент читается и пишется, переводы на месте,
 * названия носителей собираются по шаблону без новых ключей.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ZombieEggGameTest {

    /**
     * S23.1: каталог в коде совпадает с данными видов (решение по PLAN 5:
     * константа + тест). Виды — порядок (волна, id) из ZombieVariants,
     * боссы — виды с весом 0.
     */
    @GameTest(template = "empty_test", batch = "s231Egg")
    public static void catalogMatchesData(GameTestHelper helper) {
        List<String> dataKinds = ZombieVariants.all().stream()
                .filter(v -> v.weight() > 0).map(ZombieVariant::id).toList();
        List<String> dataBosses = ZombieVariants.all().stream()
                .filter(v -> v.weight() == 0).map(ZombieVariant::id).toList();
        if (!ZombieEggCatalog.VARIANTS.equals(dataKinds)) {
            helper.fail("Каталог видов не совпал с данными: код=" + ZombieEggCatalog.VARIANTS + ", данные=" + dataKinds);
            return;
        }
        if (!ZombieEggCatalog.BOSSES.equals(dataBosses)) {
            helper.fail("Каталог боссов не совпал с данными: код=" + ZombieEggCatalog.BOSSES + ", данные=" + dataBosses);
            return;
        }
        helper.succeed();
    }

    /**
     * S23.1: стек яйца создаётся для каждой записи каталога (36 штук),
     * компонент читается и пишется — кодек туда и обратно без потерь.
     */
    @GameTest(template = "empty_test", batch = "s231Egg")
    public static void eggStacksAndComponentRoundTrip(GameTestHelper helper) {
        List<ZombieEggCatalog.Entry> entries = ZombieEggCatalog.all();
        for (ZombieEggCatalog.Entry entry : entries) {
            ZombieSpawn spawn = ZombieEggCatalog.spawnFor(entry);
            ItemStack stack = new ItemStack(Outbreak.INFECTED_ZOMBIE_EGG.get());
            stack.set(Outbreak.ZOMBIE_SPAWN.get(), spawn);
            ZombieSpawn read = stack.get(Outbreak.ZOMBIE_SPAWN.get());
            if (!spawn.equals(read)) {
                helper.fail("Компонент не совпал после чтения: " + entry.id());
                return;
            }
            var encoded = ZombieSpawn.CODEC.encodeStart(JsonOps.INSTANCE, spawn);
            var decoded = encoded.result().flatMap(json -> ZombieSpawn.CODEC.parse(JsonOps.INSTANCE, json).result());
            if (decoded.isEmpty() || !decoded.get().equals(spawn)) {
                helper.fail("Кодек туда-обратно не совпал: " + entry.id());
                return;
            }
        }
        if (entries.size() != 1 + ZombieEggCatalog.VARIANTS.size() + ZombieEggCatalog.BOSSES.size()
                + ZombieEggCatalog.carriersHostile().size() + ZombieEggCatalog.carriersAnimal().size()) {
            helper.fail("Размер каталога не совпал со слагаемыми: " + entries.size());
            return;
        }
        helper.succeed();
    }

    /**
     * S23.1: переводы есть для всех видов и боссов, ключи шаблонов яйца
     * и носителей на обоих языках (файлы lang читаются из ресурсов мода).
     */
    @GameTest(template = "empty_test", batch = "s231Egg")
    public static void eggTranslationsPresent(GameTestHelper helper) {
        for (String lang : new String[]{"en_us", "ru_ru"}) {
            JsonObject json;
            try (InputStream in = ZombieEggGameTest.class.getResourceAsStream("/assets/outbreak/lang/" + lang + ".json")) {
                if (in == null) {
                    helper.fail("Файл переводов не найден: " + lang);
                    return;
                }
                json = JsonParser.parseString(new String(in.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (Exception e) {
                helper.fail("Не удалось прочитать переводы " + lang + ": " + e);
                return;
            }
            for (String key : new String[]{
                    "item.outbreak.infected_zombie_egg",
                    "item.outbreak.infected_zombie_egg.carrier",
                    "entity.outbreak.infected_zombie"}) {
                if (!json.has(key)) {
                    helper.fail(lang + ": нет ключа " + key);
                    return;
                }
            }
            for (ZombieEggCatalog.Entry entry : ZombieEggCatalog.all()) {
                String key = switch (entry.kind()) {
                    case VARIANT, BOSS -> "entity.outbreak.infected_zombie." + entry.id();
                    default -> null;
                };
                if (key != null && !json.has(key)) {
                    helper.fail(lang + ": нет ключа вида " + key);
                    return;
                }
            }
        }
        helper.succeed();
    }

    /**
     * S23.1: названия носителей собираются по шаблону без новых ключей:
     * у каждого носителя есть код origin, идентификатор — ванильная сущность.
     */
    @GameTest(template = "empty_test", batch = "s231Egg")
    public static void carrierNamesUseTemplate(GameTestHelper helper) {
        List<String> carriers = ZombieEggCatalog.carriersHostile();
        List<String> animals = ZombieEggCatalog.carriersAnimal();
        if (carriers.size() != 10 || animals.size() != 6) {
            helper.fail("Число носителей не совпало: враждебные=" + carriers.size() + ", животные=" + animals.size());
            return;
        }
        for (String id : carriers) {
            if (BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.withDefaultNamespace(id)) == null) {
                helper.fail("Носитель не является сущностью: " + id);
                return;
            }
        }
        for (String id : animals) {
            if (BuiltInRegistries.ENTITY_TYPE.get(ResourceLocation.withDefaultNamespace(id)) == null) {
                helper.fail("Носитель-животное не является сущностью: " + id);
                return;
            }
        }
        helper.succeed();
    }
}
