package com.skadiproject.outbreak;

import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * S22.2: генератор содержимого вкладки Креатива «Outbreak».
 *
 * <p>Содержимое строится из реестров мода (правило 13 AGENT_PLAN 1.2), а не из
 * ручного списка: перебираются все предметы с namespace {@code outbreak}.
 * Ручные списки задают только порядок внутри групп и исключения
 * (TAB_SPEC.md, разделы 4–5). Новый предмет мода попадает во вкладку
 * автоматически по своей классификации (BlockItem → «Блоки», MedicalItem →
 * «Лечение», SERUM → «Трофеи», еда → «Еда и материалы»); яйца добавит S23.
 *
 * <p>Группы в порядке PLAN.md 1.2, раздел 2: Лечение, Еда и материалы,
 * Трофеи, Блоки.
 */
public final class CreativeTabContent {

    /** Исключения из вкладки (TAB_SPEC.md, раздел 5): шаблонные предметы MDK. */
    public static final Set<String> EXCLUDED = Set.of("example_item", "example_block");

    /** Порядок внутри групп (TAB_SPEC.md, раздел 4); предметы вне списка — в конец группы. */
    private static final List<String> TREATMENT_ORDER = List.of(
            "bandage", "pills", "medkit", "empty_syringe", "antidote_syringe", "antiseptic");
    private static final List<String> FOOD_ORDER = List.of("infected_meat");
    private static final List<String> TROPHY_ORDER = List.of("boss_serum");
    private static final List<String> BLOCK_ORDER = List.of("supply_crate");

    /** Идентификатор предмета-яйца: его содержимое строит каталог (не реестр). */
    public static final String EGG_ID = "infected_zombie_egg";

    /** Группы по PLAN 2; порядок перечисления = порядок групп во вкладке. */
    public enum Group {
        TREATMENT(TREATMENT_ORDER),
        FOOD(FOOD_ORDER),
        TROPHY(TROPHY_ORDER),
        BLOCKS(BLOCK_ORDER);

        private final List<String> order;

        Group(List<String> order) {
            this.order = order;
        }

        private int orderIndex(String path) {
            int index = order.indexOf(path);
            return index == -1 ? Integer.MAX_VALUE : index;
        }
    }

    private CreativeTabContent() {
    }

    /**
     * Классификация предмета реестра по коду. null — предмет не классифицирован
     * (служебный, не добавляем; предупреждение один раз на предмет).
     */
    public static Group groupOf(String path, Item item) {
        if (item instanceof BlockItem) {
            return Group.BLOCKS;
        }
        if (item instanceof MedicalItem medical) {
            return medical.useKind() == MedicalItem.UseKind.SERUM ? Group.TROPHY : Group.TREATMENT;
        }
        if (item.components().has(DataComponents.FOOD)) {
            return Group.FOOD;
        }
        return null;
    }

    /**
     * Генератор содержимого для {@link CreativeModeTab.Builder#displayItems}.
     * Стеки создаются как стеки по умолчанию: антисептик — с полной прочностью.
     * Яйца призыва — отдельная группа «Яйца призыва» (S23.4): по записи на
     * каждый пункт каталога, порядок каталога (TAB_SPEC.md, раздел 4).
     */
    public static void displayItems(CreativeModeTab.ItemDisplayParameters parameters, CreativeModeTab.Output output) {
        Map<Group, List<Map.Entry<String, ItemStack>>> grouped = new LinkedHashMap<>();
        for (Group group : Group.values()) {
            grouped.put(group, new ArrayList<>());
        }
        for (Map.Entry<ResourceKey<Item>, Item> entry : BuiltInRegistries.ITEM.entrySet()) {
            ResourceLocation id = entry.getKey().location();
            if (!Outbreak.MODID.equals(id.getNamespace()) || EXCLUDED.contains(id.getPath())) {
                continue;
            }
            if (EGG_ID.equals(id.getPath())) {
                // Яйца добавляются ниже из каталога — по стеку на каждую запись
                continue;
            }
            Group group = groupOf(id.getPath(), entry.getValue());
            if (group == null) {
                // S24.4 добавит структурированную обработку; сейчас — одно предупреждение
                Outbreak.LOGGER.warn("[Outbreak] Предмет {} не классифицирован для вкладки Креатива — пропущен", id);
                continue;
            }
            grouped.get(group).add(Map.entry(id.getPath(), new ItemStack(entry.getValue())));
        }
        for (Group group : Group.values()) {
            List<Map.Entry<String, ItemStack>> stacks = grouped.get(group);
            stacks.sort(Comparator
                    .comparingInt((Map.Entry<String, ItemStack> e) -> group.orderIndex(e.getKey()))
                    .thenComparing(Map.Entry::getKey));
            for (Map.Entry<String, ItemStack> e : stacks) {
                output.accept(e.getValue());
            }
        }
        // S23.4: группа «Яйца призыва» — базовый, виды по волнам, боссы,
        // носители враждебные, носители животные (порядок каталога)
        for (ZombieEggCatalog.Entry entry : ZombieEggCatalog.all()) {
            ItemStack egg = new ItemStack(Outbreak.INFECTED_ZOMBIE_EGG.get());
            egg.set(Outbreak.ZOMBIE_SPAWN.get(), ZombieEggCatalog.spawnFor(entry));
            output.accept(egg);
        }
    }
}
