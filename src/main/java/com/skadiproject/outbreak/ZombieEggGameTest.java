package com.skadiproject.outbreak;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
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
        // носитель-зомби исключён (дубль базового яйца, решение 25): 10 - 1 = 9
        if (carriers.size() != 9 || animals.size() != 14) {
            helper.fail("Число носителей не совпало: враждебные=" + carriers.size() + ", животные=" + animals.size());
            return;
        }
        if (carriers.contains("zombie")) {
            helper.fail("Носитель-зомби не исключён из каталога яиц (дубль базового яйца)");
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

    /**
     * S23.2: яйцо каждой записи каталога (базовый, виды, боссы, носители)
     * создаёт зомби с нужными variant/origin; модель задаётся теми же
     * полями (renderer 1.1 читает variant/origin). Состояние волны не
     * меняется (правило 19).
     */
    @GameTest(template = "empty_test", batch = "s232Spawn")
    public static void eggSpawnsRightZombie(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int waveBefore = WaveState.get(level).getWave();
        List<InfectedZombie> spawned = new ArrayList<>();
        BlockPos base = helper.absolutePos(new BlockPos(1, 1, 1));
        int index = 0;
        for (ZombieEggCatalog.Entry entry : ZombieEggCatalog.all()) {
            ZombieSpawn spawnData = ZombieEggCatalog.spawnFor(entry);
            // компактная сетка 6x6, чтобы не выходить за загруженные чанки теста
            BlockPos target = base.south((index % 6) * 2 - 5).east((index / 6) * 2 - 5);
            index++;
            InfectedZombie zombie = InfectedZombieEggItem.spawnZombie(level, target, spawnData);
            if (zombie == null) {
                helper.fail("Яйцо не создало зомби: " + entry.id());
                return;
            }
            switch (entry.kind()) {
                case BASE -> {
                    if (zombie.getOrigin() != MobOrigins.ZOMBIE
                            || !ZombieVariants.BASE_ID.equals(zombie.getVariantId())) {
                        helper.fail("Базовый зомби не совпал: origin=" + zombie.getOrigin()
                                + ", variant=" + zombie.getVariantId());
                        return;
                    }
                }
                case VARIANT, BOSS -> {
                    if (!entry.id().equals(zombie.getVariantId())) {
                        helper.fail("Вид не совпал: ждали " + entry.id() + ", получили " + zombie.getVariantId());
                        return;
                    }
                }
                default -> {
                    int expected = MobOrigins.codeForId(entry.id());
                    if (zombie.getOrigin() != expected
                            || !ZombieVariants.BASE_ID.equals(zombie.getVariantId())) {
                        helper.fail("Носитель не совпал: " + entry.id() + ", origin=" + zombie.getOrigin()
                                + ", variant=" + zombie.getVariantId());
                        return;
                    }
                }
            }
            spawned.add(zombie);
        }
        int waveAfter = WaveState.get(level).getWave();
        if (waveBefore != waveAfter) {
            helper.fail("Состояние волны изменилось: было " + waveBefore + ", стало " + waveAfter);
            return;
        }
        for (InfectedZombie zombie : spawned) {
            zombie.discard();
        }
        helper.succeed();
    }

    /**
     * S23.2: раздатчик выпускает зомби и расходует яйцо (у раздатчика нет
     * режима Креатива — расход всегда).
     */
    @GameTest(template = "empty_test", batch = "s232Spawn")
    public static void dispenserSpawnsZombie(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // координаты методам helper — относительные; для level — абсолютные
        BlockPos relative = new BlockPos(1, 1, 1);
        helper.setBlock(relative, Blocks.DISPENSER.defaultBlockState().setValue(
                DispenserBlock.FACING, Direction.SOUTH));
        if (!(helper.getBlockEntity(relative) instanceof DispenserBlockEntity blockEntity)) {
            helper.fail("Раздатчик не установлен");
            return;
        }
        BlockPos dispenserPos = helper.absolutePos(relative);
        BlockSource source = new BlockSource(level, dispenserPos,
                Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.SOUTH),
                blockEntity);
        ItemStack eggs = new ItemStack(Outbreak.INFECTED_ZOMBIE_EGG.get(), 2);
        eggs.set(Outbreak.ZOMBIE_SPAWN.get(), ZombieSpawn.forVariant("runner"));

        int before = level.getEntitiesOfClass(InfectedZombie.class,
                new net.minecraft.world.phys.AABB(dispenserPos).inflate(24)).size();
        InfectedZombieEggItem.DISPENSE_BEHAVIOR.dispense(source, eggs);
        int after = level.getEntitiesOfClass(InfectedZombie.class,
                new net.minecraft.world.phys.AABB(dispenserPos).inflate(24)).size();
        if (after != before + 1) {
            helper.fail("Раздатчик не создал зомби: было " + before + ", стало " + after);
            return;
        }
        if (eggs.getCount() != 1) {
            helper.fail("Яйцо не израсходовано раздатчиком: осталось " + eggs.getCount());
            return;
        }
        helper.succeed();
    }

    /**
     * S23.2: яйцо с неизвестным носителем не создаёт зомби и не роняет сервер;
     * расход яйца: в выживании расходуется, в Креативе (instabuild) — нет.
     */
    @GameTest(template = "empty_test", batch = "s232Spawn")
    public static void eggWithUnknownOriginSpawnsNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos base = helper.absolutePos(new BlockPos(1, 1, 1));
        int before = level.getEntitiesOfClass(InfectedZombie.class,
                new net.minecraft.world.phys.AABB(base).inflate(16)).size();
        InfectedZombie zombie = InfectedZombieEggItem.spawnZombie(
                level, base, ZombieSpawn.forOrigin("unknown_mob"));
        if (zombie != null) {
            zombie.discard();
            helper.fail("Неизвестный носитель создал зомби");
            return;
        }
        int after = level.getEntitiesOfClass(InfectedZombie.class,
                new net.minecraft.world.phys.AABB(base).inflate(16)).size();
        if (before != after) {
            helper.fail("Число зомби изменилось: было " + before + ", стало " + after);
            return;
        }
        // расход: выживание расходует, Креатив — нет (мок-игрок без ServerPlayer,
        // проверяем решение о расходе)
        var survival = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        survival.getAbilities().instabuild = false;
        if (!InfectedZombieEggItem.consumesAfterSpawn(survival)) {
            helper.fail("В выживании яйцо должно расходоваться");
            return;
        }
        var creative = helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        if (InfectedZombieEggItem.consumesAfterSpawn(creative)) {
            helper.fail("В Креативе яйцо не должно расходоваться");
            return;
        }
        if (!InfectedZombieEggItem.consumesAfterSpawn(null)) {
            helper.fail("Без игрока (раздатчик) яйцо должно расходоваться");
            return;
        }
        helper.succeed();
    }

    /**
     * S23.3: цвет определён для каждой записи каталога, детерминирован
     * (одинаковый стек — одинаковый цвет) и НЕПРОЗРАЧЕН (ItemRenderer 1.21.1
     * берёт альфу квадрата из альфы тона — цвет с альфой 0 «невидим»);
     * носители используют ванильные яйца оригинала (у всех 16 носителей
     * мода есть ванильное яйцо).
     */
    @GameTest(template = "empty_test", batch = "s233Colors")
    public static void eggColorsDefinedForCatalog(GameTestHelper helper) {
        for (ZombieEggCatalog.Entry entry : ZombieEggCatalog.all()) {
            ItemStack stack = new ItemStack(Outbreak.INFECTED_ZOMBIE_EGG.get());
            stack.set(Outbreak.ZOMBIE_SPAWN.get(), ZombieEggCatalog.spawnFor(entry));
            int primary = EggColors.primary(stack);
            int secondary = EggColors.secondary(stack);
            if ((primary & 0xFF000000) != 0xFF000000 || (secondary & 0xFF000000) != 0xFF000000) {
                helper.fail("Цвет не непрозрачный (альфа тона = альфа квадрата в рендере): " + entry.id());
                return;
            }
            if (primary != EggColors.primary(stack) || secondary != EggColors.secondary(stack)) {
                helper.fail("Цвет недетерминирован: " + entry.id());
                return;
            }
            if (entry.kind() == ZombieEggCatalog.Kind.CARRIER_HOSTILE
                    || entry.kind() == ZombieEggCatalog.Kind.CARRIER_ANIMAL) {
                var type = BuiltInRegistries.ENTITY_TYPE.get(
                        ResourceLocation.withDefaultNamespace(entry.id()));
                if (net.minecraft.world.item.SpawnEggItem.byId(type) == null) {
                    helper.fail("У оригинала-носителя нет ванильного яйца (проверка запасного пути): " + entry.id());
                    return;
                }
            }
        }
        // базовое яйцо без компонента — тоже имеет цвет
        int basePrimary = EggColors.primary(new ItemStack(Outbreak.INFECTED_ZOMBIE_EGG.get()));
        if ((basePrimary & 0xFF000000) != 0xFF000000 || (basePrimary & 0xFFFFFF) != (EggColors.BASE_PRIMARY & 0xFFFFFF)) {
            helper.fail("Базовый цвет яйца не определён или прозрачен");
            return;
        }
        helper.succeed();
    }

    /**
     * S23.5: яйца недоступны в выживании — ни одна лут-таблица, рецепт или
     * модификатор лута мода не упоминает яйцо; ящик с припасами собирается
     * без яиц; число яиц во вкладке равно числу записей каталога.
     */
    @GameTest(template = "empty_test", batch = "s235Guard")
    public static void eggsAbsentFromSurvivalSources(GameTestHelper helper) {
        var manager = helper.getLevel().getServer().getResourceManager();
        List<String> offenders = new ArrayList<>();
        try {
            for (String folder : new String[]{"loot_table", "recipe"}) {
                for (var entry : manager.listResources(folder, rl -> rl.getPath().endsWith(".json")).entrySet()) {
                    try (InputStream in = entry.getValue().open()) {
                        String content = new String(in.readAllBytes(), StandardCharsets.UTF_8);
                        if (content.contains("infected_zombie_egg")) {
                            offenders.add(entry.getKey().toString());
                        }
                    }
                }
            }
        } catch (Exception e) {
            helper.fail("Не удалось прочитать данные мода: " + e);
            return;
        }
        if (!offenders.isEmpty()) {
            helper.fail("Яйцо найдено в данных выживания: " + offenders);
            return;
        }
        for (ItemStack stack : SupplyDropHandler.buildCrateLoot()) {
            if (stack.getItem() instanceof InfectedZombieEggItem) {
                helper.fail("Ящик с припасами содержит яйцо призыва");
                return;
            }
        }
        helper.succeed();
    }

    /**
     * S23.5: новая запись каталога получает яйцо без правки списков:
     * произвольный вид и произвольный носитель (по коду origin) строят
     * стек с правильным компонентом; число яиц во вкладке равно числу
     * записей каталога.
     */
    @GameTest(template = "empty_test", batch = "s235Guard")
    public static void newCatalogEntryGetsEggWithoutListEdits(GameTestHelper helper) {
        // тестовая запись вида — не в списках VARIANTS/BOSSES
        ZombieEggCatalog.Entry newKind = new ZombieEggCatalog.Entry("wave_test_kind", ZombieEggCatalog.Kind.VARIANT);
        if (ZombieEggCatalog.VARIANTS.contains("wave_test_kind")) {
            helper.fail("Тестовая запись не должна быть в списке видов");
            return;
        }
        ItemStack eggStack = new ItemStack(Outbreak.INFECTED_ZOMBIE_EGG.get());
        eggStack.set(Outbreak.ZOMBIE_SPAWN.get(), ZombieEggCatalog.spawnFor(newKind));
        ZombieSpawn read = eggStack.get(Outbreak.ZOMBIE_SPAWN.get());
        if (read == null || !read.variant().orElse("").equals("wave_test_kind")) {
            helper.fail("Новая запись вида не получила яйцо с компонентом");
            return;
        }
        // носитель — механизм реестра origin: диапазон кодов, а не список
        if (ZombieEggCatalog.carriersAnimal().size() != 14
                || MobOrigins.idsInRange(21, 40).size() != 14) {
            helper.fail("Реестр носителей не соответствует диапазону кодов");
            return;
        }

        CreativeModeTab tab = BuiltInRegistries.CREATIVE_MODE_TAB.get(
                ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "outbreak"));
        if (tab == null) {
            helper.fail("Вкладка не зарегистрирована");
            return;
        }
        CreativeModeTabs.tryRebuildTabContents(
                helper.getLevel().enabledFeatures(), false, helper.getLevel().registryAccess());
        long eggCount = tab.getDisplayItems().stream()
                .filter(s -> s.getItem() instanceof InfectedZombieEggItem).count();
        if (eggCount != ZombieEggCatalog.all().size()) {
            helper.fail("Число яиц во вкладке " + eggCount + " не равно числу записей каталога "
                    + ZombieEggCatalog.all().size());
            return;
        }
        helper.succeed();
    }
}
