package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки планировщика событий (S9.1).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class EventSchedulerGameTest {

    private static EventState events(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        return EventState.get(overworld);
    }

    private static void stopAll(EventState events) {
        events.stop(null);
    }

    @GameTest(template = "empty_test", batch = "s91Events")
    public static void startStopByCommandLogic(GameTestHelper helper) {
        EventState events = events(helper);
        stopAll(events);
        ServerLevel overworld = helper.getLevel().getServer().overworld();

        helper.assertTrue(events.start(overworld, EventState.SUPPLY_DROP), "supply_drop должен запуститься");
        helper.assertTrue(events.isActive(EventState.SUPPLY_DROP), "supply_drop должен быть активен");
        helper.assertTrue(events.activeTypes().size() == 1, "Должно быть ровно 1 активное событие");

        // Повторный запуск того же события отклоняется
        helper.assertTrue(!events.start(overworld, EventState.SUPPLY_DROP),
                "Повторный запуск того же события должен отклоняться");

        // Остановка конкретного события
        helper.assertTrue(events.stop(EventState.SUPPLY_DROP), "stop должен вернуть true при активном событии");
        helper.assertTrue(!events.isActive(EventState.SUPPLY_DROP), "После stop событие не должно быть активно");
        helper.assertTrue(!events.stop(EventState.SUPPLY_DROP), "stop несуществующего события возвращает false");

        // stop(null) без активных событий возвращает false
        helper.assertTrue(!events.stop(null), "stop(null) без активных событий возвращает false");

        // Неизвестный тип отклоняется
        helper.assertTrue(!events.start(overworld, "not_an_event"), "Неизвестный тип должен отклоняться");

        stopAll(events);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s91Events")
    public static void bloodAndBlueMoonConflict(GameTestHelper helper) {
        EventState events = events(helper);
        stopAll(events);
        ServerLevel overworld = helper.getLevel().getServer().overworld();

        helper.assertTrue(events.start(overworld, EventState.BLOOD_MOON), "Кровавая луна должна запуститься");
        helper.assertTrue(!events.start(overworld, EventState.BLUE_MOON),
                "Голубая луна не должна запуститься при активной Кровавой");
        helper.assertTrue(events.conflicts(EventState.BLUE_MOON),
                "conflicts(blue_moon) должен быть true при активной Кровавой луне");
        helper.assertTrue(!events.conflicts(EventState.BLOOD_MOON),
                "conflicts(своего типа) должен быть false — конфликт только с чужими событиями");

        // После остановки Кровавой Голубая запускается
        events.stop(EventState.BLOOD_MOON);
        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON),
                "После остановки Кровавой Голубая луна должна запуститься");
        helper.assertTrue(!events.start(overworld, EventState.BLOOD_MOON),
                "Кровавая луна не должна запуститься при активной Голубой");

        stopAll(events);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s91Events")
    public static void nonConflictingEventsCoexist(GameTestHelper helper) {
        EventState events = events(helper);
        stopAll(events);
        ServerLevel overworld = helper.getLevel().getServer().overworld();

        helper.assertTrue(events.start(overworld, EventState.FOG), "fog должен запуститься");
        helper.assertTrue(events.start(overworld, EventState.SUPPLY_DROP), "supply_drop должен запуститься рядом с fog");
        helper.assertTrue(events.activeTypes().size() == 2, "Несовместимые с разными событиями должны идти вместе");

        stopAll(events);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s91Events")
    public static void onNewDayTicksDuration(GameTestHelper helper) {
        EventState events = events(helper);
        stopAll(events);
        ServerLevel overworld = helper.getLevel().getServer().overworld();

        helper.assertTrue(events.start(overworld, EventState.FOG), "fog должен запуститься");
        helper.assertTrue(events.isActive(EventState.FOG), "fog активен перед тиком дня");

        // onNewDay уменьшает длительность: fog длится 1 день — должен закончиться.
        // Без броска шанса (rollChances=false): случайные старты событий внутри
        // onNewDay делали тест недетерминированным (blue_moon мог запуститься
        // броском до явного start в тесте).
        events.onNewDay(overworld, false);
        helper.assertTrue(!events.isActive(EventState.FOG), "Однодневное событие должно закончиться после onNewDay");

        // Длительное событие живёт несколько дней. Берём фактическую
        // длительность из эффективной формулы (волна в Test Level может
        // отличаться от 1 — состояние мира сохраняется между прогонами).
        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON), "blue_moon должен запуститься");
        int base = events.effectiveDurationDays(overworld, EventState.BLUE_MOON);
        for (int i = 0; i < base - 1; i++) {
            events.onNewDay(overworld, false);
            helper.assertTrue(events.isActive(EventState.BLUE_MOON),
                    "blue_moon должен остаться активным после " + (i + 1) + "-го дня (длительность " + base + ")");
        }
        events.onNewDay(overworld, false);
        helper.assertTrue(!events.isActive(EventState.BLUE_MOON), "blue_moon должен закончиться по истечении срока");

        stopAll(events);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s91Events")
    public static void chanceScalesWithWave(GameTestHelper helper) {
        // Шанс растёт линейно с волной и зажимается максимумом
        int wave1 = EventState.chanceFor(EventState.BLOOD_MOON, 1);
        int wave5 = EventState.chanceFor(EventState.BLOOD_MOON, 5);
        int wave100 = EventState.chanceFor(EventState.BLOOD_MOON, 100);

        helper.assertTrue(wave1 > 0, "Шанс на волне 1 должен быть положительным");
        helper.assertTrue(wave5 > wave1, "Шанс на волне 5 должен быть выше, чем на волне 1: " + wave1 + " vs " + wave5);
        helper.assertTrue(wave100 <= 100 && wave100 >= wave5, "Шанс должен расти и не превышать 100: " + wave100);
        helper.assertTrue(wave100 == 100 || wave100 <= 100, "Шанс должен быть в диапазоне 0..100");

        // Разные события имеют независимые базовые шансы из конфига
        int supply = EventState.chanceFor(EventState.SUPPLY_DROP, 1);
        helper.assertTrue(supply >= 0 && supply <= 100, "Шанс supply_drop в диапазоне 0..100");

        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s91Events")
    public static void nbtRoundtripPreservesEvents(GameTestHelper helper) {
        EventState events = events(helper);
        stopAll(events);
        ServerLevel overworld = helper.getLevel().getServer().overworld();

        events.start(overworld, EventState.BLOOD_MOON);
        events.start(overworld, EventState.FOG);

        // Сохранение и восстановление через NBT
        net.minecraft.nbt.CompoundTag saved = events.save(new net.minecraft.nbt.CompoundTag(),
                helper.getLevel().registryAccess());
        EventState restored = EventState.load(saved, helper.getLevel().registryAccess());

        helper.assertTrue(restored.isActive(EventState.BLOOD_MOON), "Кровавая луна не сохранилась в NBT");
        helper.assertTrue(restored.isActive(EventState.FOG), "Туман не сохранился в NBT");
        helper.assertTrue(restored.activeTypes().size() == 2, "Должно быть 2 события в NBT: " + restored.activeTypes());

        stopAll(events);
        helper.succeed();
    }
}
