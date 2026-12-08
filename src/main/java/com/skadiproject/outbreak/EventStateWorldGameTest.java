package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S28.3: состояние событий привязано к миру, статические кэши сбрасываются,
 * старый формат данных читается ({@code PLAN.md} 1.2.1, раздел 3).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class EventStateWorldGameTest {

    private static EventState eventsIn(ServerLevel level) {
        return EventState.get(level);
    }

    /** Сброс статики очищает «исполнено в эти сутки», боссбары и лимит. */
    @GameTest(template = "empty_test", batch = "s283World")
    public static void resetClearsStaticWorldState(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();

        // Готовим «загрязнение»: событие, исполненная орда, лимит из команды
        HordeHandler.resetForTests();
        HordeHandler.executeOnStart(overworld);
        helper.assertFalse(HordeHandler.executedDayForTests() == -1,
                "Подготовка: орда должна быть исполнена");
        ZombieCapHandler.setPerPlayerCap(7);
        helper.assertTrue(ZombieCapHandler.getPerPlayerCap() == 7, "Подготовка: лимит изменён");

        OutbreakStateReset.resetAll();

        helper.assertTrue(HordeHandler.executedDayForTests() == -1,
                "После сброса орда снова может выйти: executedDay = -1");
        // S30.7: командное поле после сброса пустое (0), действует конфиг
        helper.assertTrue(ZombieCapHandler.getPerPlayerCap() == 0,
                "После сброса командный лимит снят, действует конфиг");
        helper.assertTrue(ZombieLimits.perPlayer() == Math.max(0, Config.MAX_ZOMBIES_PER_PLAYER.get()),
                "Действующий лимит после сброса — из конфига, а не из прошлого мира");

        helper.succeed();
    }

    /** Клиентские флаги событий очищаются сбросом. */
    @GameTest(template = "empty_test", batch = "s283World")
    public static void clientFlagsCleared(GameTestHelper helper) {
        EventClientState.bloodMoon = true;
        EventClientState.blueMoon = true;
        EventClientState.fog = true;
        EventClientState.received = true;

        EventClientState.clear();

        helper.assertFalse(EventClientState.bloodMoon, "Флаг кровавой луны сброшен");
        helper.assertFalse(EventClientState.blueMoon, "Флаг голубой луны сброшен");
        helper.assertFalse(EventClientState.fog, "Флаг тумана сброшен");
        helper.assertFalse(EventClientState.received, "Флаг получения данных сброшен");
        helper.succeed();
    }

    /**
     * Событие Верхнего мира не действует в другом измерении: гейты
     * {@code isBloodMoon}/{@code isBlueMoon}/{@code isHorde} проверяют измерение.
     */
    @GameTest(template = "empty_test", batch = "s283World")
    public static void eventDoesNotLeakToNether(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        ServerLevel nether = helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        if (nether == null) {
            helper.fail("Нижний мир не загружен в тестовом сервере");
            return;
        }
        EventState events = eventsIn(overworld);
        events.stop(null);

        helper.assertTrue(events.start(overworld, EventState.BLOOD_MOON),
                "Кровавая луна запускается в Верхнем мире");
        helper.assertTrue(BloodMoonHandler.isBloodMoon(overworld),
                "В Верхнем мире событие активно");
        helper.assertFalse(BloodMoonHandler.isBloodMoon(nether),
                "В Нижнем мире кровавой луны нет");

        events.stop(null);
        helper.assertTrue(events.start(overworld, EventState.HORDE), "Орда запускается в Верхнем мире");
        helper.assertTrue(HordeHandler.isHorde(overworld), "В Верхнем мире орда активна");
        helper.assertFalse(HordeHandler.isHorde(nether), "В Нижнем мире орды нет");

        events.stop(null);
        helper.succeed();
    }

    /**
     * Старый формат данных читается: {@code active} — список строк
     * {@code тип:дни}, как писал 1.2.0.
     */
    @GameTest(template = "empty_test", batch = "s283World")
    public static void legacyEventDataReads(GameTestHelper helper) {
        CompoundTag tag = new CompoundTag();
        var list = new net.minecraft.nbt.ListTag();
        list.add(net.minecraft.nbt.StringTag.valueOf("fog:2"));
        list.add(net.minecraft.nbt.StringTag.valueOf("blood_moon:1"));
        tag.put("active", list);

        EventState loaded = EventState.load(tag, helper.getLevel().registryAccess());

        helper.assertTrue(loaded.isActive(EventState.FOG), "Старое событие fog прочитано");
        helper.assertTrue(loaded.isActive(EventState.BLOOD_MOON), "Старое событие blood_moon прочитано");
        helper.assertTrue(loaded.activeTypes().size() == 2,
                "Прочитано ровно два события, а не " + loaded.activeTypes().size());
        helper.succeed();
    }

    /** Мусор в сохранённых данных не роняет загрузку. */
    @GameTest(template = "empty_test", batch = "s283World")
    public static void garbageEventDataIgnored(GameTestHelper helper) {
        CompoundTag tag = new CompoundTag();
        var list = new net.minecraft.nbt.ListTag();
        list.add(net.minecraft.nbt.StringTag.valueOf("fog"));
        list.add(net.minecraft.nbt.StringTag.valueOf("fog:not_a_number"));
        list.add(net.minecraft.nbt.StringTag.valueOf("unknown_type:5"));
        tag.put("active", list);

        EventState loaded = EventState.load(tag, helper.getLevel().registryAccess());
        helper.assertFalse(loaded.isActive(EventState.FOG),
                "Строка без числа и с мусором вместо числа не даёт активного события");
        helper.succeed();
    }

    /**
     * Активное событие сохранения остаётся активным после повторного чтения
     * тех же данных (имитация перезагрузки мира): формат не теряет состояние.
     */
    @GameTest(template = "empty_test", batch = "s283World")
    public static void activeEventSurvivesSaveLoad(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = eventsIn(overworld);
        events.stop(null);
        helper.assertTrue(events.start(overworld, EventState.FOG), "Событие запущено");

        CompoundTag saved = events.save(new CompoundTag(), helper.getLevel().registryAccess());
        EventState reloaded = EventState.load(saved, helper.getLevel().registryAccess());

        helper.assertTrue(reloaded.isActive(EventState.FOG),
                "Активное событие сохраняется и читается обратно");

        events.stop(null);
        helper.succeed();
    }

    /**
     * События живут в данных Верхнего мира: {@code EventState.get} для любого
     * измерения возвращает один и тот же объект Верхнего мира.
     */
    @GameTest(template = "empty_test", batch = "s283World")
    public static void eventStateBelongsToOverworld(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        ServerLevel nether = helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        if (nether == null) {
            helper.fail("Нижний мир не загружен в тестовом сервере");
            return;
        }
        helper.assertTrue(EventState.get(nether) == EventState.get(overworld),
                "Состояние событий всегда принадлежит Верхнему миру (PLAN.md 3.3)");
        helper.succeed();
    }
}
