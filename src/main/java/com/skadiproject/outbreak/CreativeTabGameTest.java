package com.skadiproject.outbreak;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;

/**
 * GameTest вкладки Креатива (S22.1+, S22.6 расширяет): вкладка зарегистрирована,
 * иконка создаётся без ошибок, содержимое совпадает с реестром за вычетом
 * исключений из TAB_SPEC.md.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class CreativeTabGameTest {

    /** Идентификатор вкладки мода. */
    private static final ResourceLocation TAB_ID =
            ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "outbreak");

    /**
     * Ожидаемое ядро вкладки (до яиц): группы и порядок внутри групп
     * по TAB_SPEC.md, состав — из реестра (INVENTORY.md).
     * Яйца (36 штук) проверяются по каталогу отдельно.
     */
    private static final String[] EXPECTED_CORE = {
            "outbreak:bandage", "outbreak:pills", "outbreak:medkit", "outbreak:splint",
            "outbreak:empty_syringe", "outbreak:antidote_syringe", "outbreak:antiseptic",
            "outbreak:infected_meat",
            "outbreak:boss_serum",
            "outbreak:supply_crate",
    };

    /**
     * S22.1: вкладка outbreak:outbreak зарегистрирована в реестре,
     * иконка создаётся (лениво) без исключений.
     */
    @GameTest(template = "empty_test", batch = "s221Tab")
    public static void tabRegisteredAndIconBuilds(GameTestHelper helper) {
        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(TAB_ID);
        if (tab == null) {
            helper.fail("Вкладка outbreak:outbreak не зарегистрирована");
            return;
        }
        try {
            // Иконка строится лениво при построении вкладки; здесь проверяем,
            // что создание ItemStack не бросает и не роняет сервер.
            tab.getIconItem();
        } catch (Exception e) {
            helper.fail("Иконка вкладки упала: " + e);
            return;
        }
        helper.succeed();
    }

    /**
     * S22.2 + S23.4: перестроенное содержимое вкладки совпадает с ожиданием:
     * ядро (состав из реестра, группы и порядок по TAB_SPEC.md), затем 36 яиц
     * по каталогу в порядке TAB_SPEC (базовый, виды, боссы, носители враждебные,
     * животные), у каждого яйца правильный компонент; дублей нет.
     */
    @GameTest(template = "empty_test", batch = "s222Fill")
    public static void tabContentsMatchRegistryInGroupOrder(GameTestHelper helper) {
        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(TAB_ID);
        if (tab == null) {
            helper.fail("Вкладка outbreak:outbreak не зарегистрирована");
            return;
        }
        // Перестроение содержимого всех вкладок (как у клиента при перезагрузке
        // ресурсов). Если параметры не менялись, содержимое уже построено.
        CreativeModeTabs.tryRebuildTabContents(
                helper.getLevel().enabledFeatures(), false, helper.getLevel().registryAccess());

        List<ItemStack> display = List.copyOf(tab.getDisplayItems());
        List<ZombieEggCatalog.Entry> catalog = ZombieEggCatalog.all();
        int core = EXPECTED_CORE.length;
        if (display.size() != core + catalog.size()) {
            helper.fail("Размер вкладки не совпал: ждали " + (core + catalog.size())
                    + ", получили " + display.size() + ": " + ids(display));
            return;
        }

        // Ядро: идентификаторы в порядке групп TAB_SPEC.md
        for (int i = 0; i < core; i++) {
            String id = BuiltInRegistries.ITEM.getKey(display.get(i).getItem()).toString();
            if (!EXPECTED_CORE[i].equals(id)) {
                helper.fail("Порядок ядра нарушен на позиции " + i + ": ждали " + EXPECTED_CORE[i] + ", получили " + id);
                return;
            }
        }

        // Яйца: по стеку на запись каталога, порядок каталога, компоненты верны
        for (int i = 0; i < catalog.size(); i++) {
            ItemStack stack = display.get(core + i);
            ZombieEggCatalog.Entry entry = catalog.get(i);
            if (!(stack.getItem() instanceof InfectedZombieEggItem)) {
                helper.fail("Позиция " + (core + i) + " не яйцо призыва: " + stack.getItem());
                return;
            }
            ZombieSpawn expected = ZombieEggCatalog.spawnFor(entry);
            ZombieSpawn actual = stack.get(Outbreak.ZOMBIE_SPAWN.get());
            if (actual == null) {
                actual = ZombieSpawn.BASE;
            }
            if (!expected.equals(actual)) {
                helper.fail("Яйцо не совпало на позиции " + (core + i) + ": запись каталога "
                        + entry.id() + " (" + entry.kind() + "), компонент " + actual);
                return;
            }
        }

        // Дублей нет: идентификаторы ядра уникальны, компоненты яиц уникальны
        List<String> coreIds = new ArrayList<>(new LinkedHashSet<>(ids(display.subList(0, core))));
        if (coreIds.size() != core) {
            helper.fail("Дубли в ядре вкладки: " + coreIds);
            return;
        }
        List<ZombieSpawn> eggSpawns = new ArrayList<>();
        for (int i = 0; i < catalog.size(); i++) {
            ZombieSpawn spawn = display.get(core + i).get(Outbreak.ZOMBIE_SPAWN.get());
            if (eggSpawns.contains(spawn == null ? ZombieSpawn.BASE : spawn)) {
                helper.fail("Дубль яйца с компонентом " + spawn);
                return;
            }
            eggSpawns.add(spawn == null ? ZombieSpawn.BASE : spawn);
        }
        helper.succeed();
    }

    private static List<String> ids(List<ItemStack> stacks) {
        List<String> result = new ArrayList<>();
        for (ItemStack stack : stacks) {
            result.add(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString());
        }
        return result;
    }

    /**
     * S22.3: ни одна ванильная вкладка-категория не содержит предметов мода
     * (предметы мода только во вкладке «Outbreak»; поисковая вкладка ванили
     * агрегирует чужие вкладки и не считается).
     */
    @GameTest(template = "empty_test", batch = "s223Vanilla")
    public static void vanillaTabsHaveNoModItems(GameTestHelper helper) {
        CreativeModeTabs.tryRebuildTabContents(
                helper.getLevel().enabledFeatures(), false, helper.getLevel().registryAccess());
        List<String> offenders = new ArrayList<>();
        for (Map.Entry<ResourceKey<CreativeModeTab>, CreativeModeTab> entry
                : BuiltInRegistries.CREATIVE_MODE_TAB.entrySet()) {
            if (!"minecraft".equals(entry.getKey().location().getNamespace())) {
                continue;
            }
            if (entry.getValue().getType() != CreativeModeTab.Type.CATEGORY) {
                continue;
            }
            for (ItemStack stack : entry.getValue().getDisplayItems()) {
                if (Outbreak.MODID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) {
                    offenders.add(entry.getKey().location() + " содержит " + stack.getItem());
                }
            }
        }
        if (!offenders.isEmpty()) {
            helper.fail("Предметы мода в ванильных вкладках: " + offenders);
            return;
        }
        helper.succeed();
    }

    /**
     * S22.6: во вкладке мода нет ванильных предметов — только реестр мода
     * за вычетом исключений TAB_SPEC.md (поиск, модели и текстуры предметов
     * проверяет scripts/creative_inventory.py check: на выделенном сервере
     * язык мода не загружается, клиентские ресурсы тесту недоступны).
     */
    @GameTest(template = "empty_test", batch = "s226Tests")
    public static void modTabHasNoVanillaItems(GameTestHelper helper) {
        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(TAB_ID);
        if (tab == null) {
            helper.fail("Вкладка outbreak:outbreak не зарегистрирована");
            return;
        }
        CreativeModeTabs.tryRebuildTabContents(
                helper.getLevel().enabledFeatures(), false, helper.getLevel().registryAccess());
        for (ItemStack stack : tab.getDisplayItems()) {
            if (!Outbreak.MODID.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace())) {
                helper.fail("Во вкладке мода ванильный предмет: " + stack.getItem());
                return;
            }
        }
        helper.succeed();
    }
}
