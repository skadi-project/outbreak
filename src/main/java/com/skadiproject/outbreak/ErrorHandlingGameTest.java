package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки обработки ошибок (S11.7): битый конфиг, отсутствие
 * данных мира, смена версии мода на существующем мире — ни одна ситуация
 * не роняет игру.
 *
 * <p>Проверяем загрузку SavedData (EventState, WaveState) и InfectionData
 * на пустом NBT (нет данных мира), NBT без новых ключей (старая версия
 * мира) и с мусорными значениями (битые данные). Конфиг: NeoForge сам
 * перезаписывает невалидный TOML дефолтами (тестируем читаемость гейтов).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ErrorHandlingGameTest {

    private static ServerLevel overworld(GameTestHelper helper) {
        return helper.getLevel().getServer().overworld();
    }

    /**
     * Пустой NBT (нет данных мира): EventState.load и WaveState.load не
     * бросают, события/волна получают дефолты.
     */
    @GameTest(template = "empty_test", batch = "s117Errors")
    public static void emptyNbtLoadsDefaults(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);

        EventState emptyEvents = EventState.load(new CompoundTag(), overworld.registryAccess());
        helper.assertTrue(emptyEvents.activeTypes().isEmpty(), "Пустой NBT: событий нет, не падает");

        WaveState emptyWaves = WaveState.load(new CompoundTag(), overworld.registryAccess());
        helper.assertTrue(emptyWaves.getWave() == 0, "Пустой NBT: волна 0");
        helper.assertTrue(emptyWaves.getDay() == 0, "Пустой NBT: день 0");
        helper.assertTrue(!emptyWaves.isMadness(), "Пустой NBT: безумие выключено");
        helper.succeed();
    }

    /**
     * NBT старой версии мира (без ключа bossWave): загрузка не падает,
     * недостающие ключи получают дефолты.
     */
    @GameTest(template = "empty_test", batch = "s117Errors")
    public static void oldVersionNbtWithoutNewKeys(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);

        // «Старый» формат: только day/wave, без bossWave и madness
        CompoundTag old = new CompoundTag();
        old.putInt("day", 5);
        old.putInt("wave", 3);
        WaveState loaded = WaveState.load(old, overworld.registryAccess());
        helper.assertTrue(loaded.getWave() == 3, "Волна из старого NBT читается");
        helper.assertTrue(loaded.getDay() == 5, "День из старого NBT читается");
        helper.assertTrue(loaded.getBossWave() == 0, "bossWave по умолчанию 0 (ключ отсутствовал)");
        helper.assertTrue(!loaded.isMadness(), "madness по умолчанию false");

        // EventState старого формата: список "active" без тега StringTag
        CompoundTag oldEvents = new CompoundTag();
        oldEvents.put("active", new ListTag()); // пустой список — валидный старый формат
        EventState events = EventState.load(oldEvents, overworld.registryAccess());
        helper.assertTrue(events.activeTypes().isEmpty(), "Старый EventState: пусто, не падает");
        helper.succeed();
    }

    /**
     * Мусорные значения в NBT (битые данные): строка вместо числа в
     * списке активных событий — NumberFormatException перехватывается.
     */
    @GameTest(template = "empty_test", batch = "s117Errors")
    public static void garbageNbtDoesNotCrash(GameTestHelper helper) {
        ServerLevel overworld = overworld(helper);

        CompoundTag garbage = new CompoundTag();
        ListTag list = new ListTag();
        list.add(StringTag.valueOf("blood_moon:not_a_number")); // битая пара
        list.add(StringTag.valueOf("fog:2"));                    // валидная пара
        garbage.put("active", list);
        EventState events = EventState.load(garbage, overworld.registryAccess());
        helper.assertTrue(events.isActive(EventState.FOG),
                "Валидная пара после битой загрузилась");
        helper.assertTrue(!events.isActive(EventState.BLOOD_MOON),
                "Битая пара пропущена без падения");
        helper.succeed();
    }

    /**
     * InfectionData на пустом/битом NBT: стадии зажимаются в 0..MAX,
     * дебаффы с мусором не роняют загрузку.
     */
    @GameTest(template = "empty_test", batch = "s117Errors")
    public static void infectionDataClampsGarbage(GameTestHelper helper) {
        var data = new InfectionData();

        // Пустой NBT
        data.deserializeNBT(overworld(helper).registryAccess(), new CompoundTag());
        helper.assertTrue(data.getStage() == 0, "Пустой NBT: стадия 0");

        // Мусорная стадия — зажимается
        CompoundTag garbage = new CompoundTag();
        garbage.putInt("Stage", 999);
        data.deserializeNBT(overworld(helper).registryAccess(), garbage);
        helper.assertTrue(data.getStage() == InfectionData.MAX_STAGE,
                "Стадия 999 зажата в MAX (" + InfectionData.MAX_STAGE + ")");

        CompoundTag negative = new CompoundTag();
        negative.putInt("Stage", -5);
        data.deserializeNBT(overworld(helper).registryAccess(), negative);
        helper.assertTrue(data.getStage() == 0, "Стадия -5 зажата в 0");
        helper.succeed();
    }

    /**
     * Конфиг: гейты читаются после (пере)загрузки — битый TOML NeoForge
     * перезаписывает дефолтами; здесь проверяем, что все гейты возвращают
     * валидные значения (не бросают).
     */
    @GameTest(template = "empty_test", batch = "s117Errors")
    public static void configGatesReadable(GameTestHelper helper) {
        helper.assertTrue(Config.END_BLOCKED.get() || !Config.END_BLOCKED.get(),
                "endBlocked читается");
        int threshold = Config.NETHER_INFECTION_THRESHOLD_MINUTES.get();
        helper.assertTrue(threshold >= 1, "Порог заражения валиден: " + threshold);
        int maxZ = Config.MAX_ZOMBIES_PER_WORLD.get();
        // S30.7: 0 = без лимита, допустимое значение
        helper.assertTrue(maxZ >= 0, "Лимит мира валиден: " + maxZ);
        double mult = Config.BLOOD_MOON_HEALTH_MULT.get();
        helper.assertTrue(mult >= 1.0, "Множитель кровавой луны валиден: " + mult);
        helper.succeed();
    }
}
