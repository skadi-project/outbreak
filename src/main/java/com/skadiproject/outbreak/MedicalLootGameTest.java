package com.skadiproject.outbreak;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.3.1 (S41.4): тесты лута данжей — содержимое под-таблицы
 * {@code outbreak:chests/medical_loot} (мясо и сыворотка, только предметы
 * мода, старые записи на месте), веса JSON против эталонных ключей конфига
 * (решение 22), покрытие таблиц модификаторами без дублей (PLAN.md 5).
 *
 * <p>Данные читаются из classpath (фактические JSON), не из памяти — тест
 * ловит рассинхон файлов и регистрации.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class MedicalLootGameTest {

    private static JsonElement resource(String path) {
        try (InputStream in = MedicalLootGameTest.class.getResourceAsStream(path);
                var reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader);
        } catch (Exception e) {
            return null;
        }
    }

    /** Все значения loot_table_id в JSON (рекурсивно). */
    private static List<String> tableIds(JsonElement element, List<String> acc) {
        if (element == null) {
            return acc;
        }
        if (element.isJsonObject()) {
            for (var entry : element.getAsJsonObject().entrySet()) {
                if (entry.getKey().equals("loot_table_id")) {
                    acc.add(entry.getValue().getAsString());
                } else {
                    tableIds(entry.getValue(), acc);
                }
            }
        } else if (element.isJsonArray()) {
            for (var item : element.getAsJsonArray()) {
                tableIds(item, acc);
            }
        }
        return acc;
    }

    /**
     * Под-таблица не пуста; за 10000 бросков выпадают все 8 записей —
     * включая новые заражённое мясо и редкую сыворотку; всё, что
     * выпадает, — предметы мода (старые записи не пропали).
     */
    @GameTest(template = "empty_test", batch = "s414Loot", timeoutTicks = 200)
    public static void medicalLootSubtableContents(GameTestHelper helper) {
        var level = helper.getLevel();
        var medicalTable = level.getServer().reloadableRegistries().getLootTable(
                ResourceKey.create(Registries.LOOT_TABLE,
                        ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "chests/medical_loot")));
        helper.assertTrue(medicalTable != LootTable.EMPTY,
                "Под-таблица medical_loot существует и загружена");

        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                        helper.absolutePos(new BlockPos(1, 1, 1)).getCenter())
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);

        Map<Item, Integer> seen = new HashMap<>();
        for (int i = 0; i < 10000; i++) {
            for (ItemStack stack : medicalTable.getRandomItems(params)) {
                seen.merge(stack.getItem(), 1, Integer::sum);
            }
        }
        helper.assertTrue(!seen.isEmpty(), "Под-таблица не пуста");
        var expected = List.of(
                Outbreak.BANDAGE.get(), Outbreak.PILLS.get(), Outbreak.ANTISEPTIC.get(),
                Outbreak.MEDKIT.get(), Outbreak.EMPTY_SYRINGE.get(), Outbreak.ANTIDOTE_SYRINGE.get(),
                Outbreak.INFECTED_MEAT.get(), Outbreak.BOSS_SERUM.get(),
                // 1.4.0 (S46.1): шина (PLAN 5)
                Outbreak.SPLINT.get());
        for (Item item : expected) {
            helper.assertTrue(seen.containsKey(item),
                    "Запись выпадает из medical_loot: " + item + " (выпало " + seen.keySet() + ")");
        }
        for (Item item : seen.keySet()) {
            helper.assertTrue(expected.contains(item),
                    "В medical_loot только предметы мода, а выпало " + item);
        }
        helper.succeed();
    }

    /**
     * Веса infected_meat и boss_serum в статичном JSON совпадают с
     * эталонными ключами конфига loot.*Weight (решение 22: рассинхрон — ошибка).
     */
    @GameTest(template = "empty_test", batch = "s414Loot")
    public static void lootWeightsMatchConfigReferences(GameTestHelper helper) {
        var root = resource("/data/outbreak/loot_table/chests/medical_loot.json");
        helper.assertTrue(root != null && root.isJsonObject(), "Файл medical_loot.json читается из classpath");
        if (root == null) {
            return;
        }
        Map<String, Integer> weights = new HashMap<>();
        for (var pool : root.getAsJsonObject().getAsJsonArray("pools")) {
            for (var entry : pool.getAsJsonObject().getAsJsonArray("entries")) {
                JsonObject obj = entry.getAsJsonObject();
                if (obj.has("name") && obj.has("weight")) {
                    weights.put(obj.get("name").getAsString(), obj.get("weight").getAsInt());
                }
            }
        }
        helper.assertTrue(weights.getOrDefault("outbreak:infected_meat", -1)
                        .equals(Config.LOOT_INFECTED_MEAT_WEIGHT.get()),
                "Вес infected_meat в JSON (" + weights.get("outbreak:infected_meat")
                        + ") совпадает с loot.infectedMeatWeight (" + Config.LOOT_INFECTED_MEAT_WEIGHT.get() + ")");
        helper.assertTrue(weights.getOrDefault("outbreak:boss_serum", -1)
                        .equals(Config.LOOT_BOSS_SERUM_WEIGHT.get()),
                "Вес boss_serum в JSON (" + weights.get("outbreak:boss_serum")
                        + ") совпадает с loot.bossSerumWeight (" + Config.LOOT_BOSS_SERUM_WEIGHT.get() + ")");
        helper.succeed();
    }

    /**
     * Каждая таблица из зарегистрированных модификаторов покрыта ровно
     * один раз (нет дублей), существует в реестре лут-таблиц; новые
     * таблицы подводных руин и бастиона зарегистрированы и покрыты.
     */
    @GameTest(template = "empty_test", batch = "s414Loot", timeoutTicks = 200)
    public static void modifierCoverageNoDuplicates(GameTestHelper helper) {
        var level = helper.getLevel();

        var global = resource("/data/neoforge/loot_modifiers/global_loot_modifiers.json");
        helper.assertTrue(global != null, "global_loot_modifiers.json читается");
        List<String> registered = new ArrayList<>();
        if (global != null) {
            for (var entry : global.getAsJsonObject().getAsJsonArray("entries")) {
                registered.add(entry.getAsString());
            }
        }
        helper.assertTrue(registered.contains("outbreak:medical_underwater_ruins"),
                "Модификатор medical_underwater_ruins зарегистрирован");
        helper.assertTrue(registered.contains("outbreak:medical_bastion"),
                "Модификатор medical_bastion зарегистрирован");

        Map<String, String> owner = new HashMap<>();
        for (String id : registered) {
            if (!id.startsWith("outbreak:medical_")) {
                continue;
            }
            String path = "/data/outbreak/loot_modifiers/" + id.substring("outbreak:".length()) + ".json";
            var json = resource(path);
            helper.assertTrue(json != null, "Файл модификатора читается: " + path);
            if (json == null) {
                continue;
            }
            for (String table : tableIds(json, new ArrayList<>())) {
                String previous = owner.put(table, id);
                helper.assertTrue(previous == null,
                        "Таблица " + table + " покрыта дважды: " + previous + " и " + id);
            }
        }
        helper.assertTrue(owner.size() >= 40,
                "Покрыто таблиц: " + owner.size() + " (ожидается не меньше 40 по LOOT.md)");

        // Новые таблицы 1.3.1 покрыты и существуют в реестре
        var expectedNew = List.of(
                "minecraft:chests/underwater_ruin_big", "minecraft:chests/underwater_ruin_small",
                "minecraft:chests/bastion_treasure", "minecraft:chests/bastion_other",
                "minecraft:chests/bastion_bridge", "minecraft:chests/bastion_hoglin_stable");
        for (String table : expectedNew) {
            helper.assertTrue(owner.containsKey(table), "Новая таблица покрыта модификатором: " + table);
            var key = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(table));
            helper.assertTrue(level.getServer().reloadableRegistries().getLootTable(key) != LootTable.EMPTY,
                    "Таблица существует в реестре: " + table);
        }
        // Каждая покрытая таблица существует в реестре
        for (String table : new HashSet<>(owner.keySet())) {
            var key = ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.parse(table));
            helper.assertTrue(level.getServer().reloadableRegistries().getLootTable(key) != LootTable.EMPTY,
                    "Таблица модификатора существует в реестре: " + table);
        }
        helper.succeed();
    }
}
