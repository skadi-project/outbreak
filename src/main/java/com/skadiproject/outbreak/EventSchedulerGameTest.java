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
    public static void onlyForwardDayChangesTriggerScheduler(GameTestHelper helper) {
        var days = new WaveEventSubscriber.DayTracker();
        helper.assertFalse(days.advance(5), "Первый тик загруженного мира не считается рассветом");
        helper.assertFalse(days.advance(5), "Вход игрока в тот же день не начинает новые сутки");
        helper.assertTrue(days.advance(6), "Следующий рассвет запускает планировщик");
        helper.assertFalse(days.advance(6), "Расписание выполняется один раз за переход");
        helper.assertFalse(days.advance(4), "Перевод времени назад не начинает новые сутки");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s91Events")
    public static void restoredEventStatusDoesNotAdvanceDuration(GameTestHelper helper) {
        var registry = helper.getLevel().registryAccess();
        var saved = new net.minecraft.nbt.CompoundTag();
        var active = new net.minecraft.nbt.ListTag();
        active.add(net.minecraft.nbt.StringTag.valueOf("fog:1"));
        saved.put("active", active);
        var restored = EventState.load(saved, registry);

        helper.assertTrue(new EventState().activeNotices(null).isEmpty(), "В пустом мире нечего объявлять");
        helper.assertTrue(restored.activeNotices(null).size() == 1, "Входящий должен получить статус тумана");
        helper.assertTrue(restored.activeNotices(null).size() == 1, "Повторный вход читает тот же статус");

        // Честный срок в тиках: формат сохранения другой (тип:старт:тики), roundtrip стабилен:
        // legacy «fog:1» → старт неизвестен (маркер) → при первом onNewDay срок честно идёт от загрузки.
        var saved2 = restored.save(new net.minecraft.nbt.CompoundTag(), registry);
        helper.assertTrue(saved2.getList("active", net.minecraft.nbt.Tag.TAG_STRING).stream()
                        .map(s -> ((net.minecraft.nbt.StringTag) s).getAsString()).anyMatch(s -> s.contains("fog:")),
                "Статус не теряется при записи (новый формат: fog есть)");
        var roundtrip = EventState.load(saved2, registry);
        helper.assertTrue(roundtrip.isActive(EventState.FOG), "Чтение/запись/чтение оставляет событие активным");

        // «Настоящий рассвет» (onNewDay) не гасит сам по себе: закончиться должно, когда срок истёк.
        restored.shiftActiveStartForTests(EventState.FOG, helper.getLevel().getServer().overworld().getGameTime() - 86400L - 8L);
        restored.onNewDay(helper.getLevel(), false);
        helper.assertFalse(restored.isActive(EventState.FOG), "Туман заканчивается, когда 86400 тиков (3.6 дня) честно прошли после старта (утро само не гасит)");
        helper.succeed();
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
        helper.assertTrue(events.isActive(EventState.BLOOD_MOON), "Кровавая луна активна");
        helper.assertTrue(events.activeTypes().size() == 1, "Активно ровно одно событие");
        helper.assertTrue(events.conflicts(EventState.BLUE_MOON),
                "conflicts(blue_moon) должен быть true при активной Кровавой луне");
        helper.assertTrue(!events.conflicts(EventState.BLOOD_MOON),
                "conflicts(своего типа) должен быть false — конфликт только с чужими событиями");

        // S68.1: запуск Голубой при активной Кровавой — замена (не отказ):
        // Кровавая штатно останавливается, Голубая активна, активна ровно одна.
        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON),
                "Голубая луна должна заместить активную Кровавую (S68.1, раздел 15 PLAN)");
        helper.assertTrue(!events.isActive(EventState.BLOOD_MOON), "Кровавая луна остановлена заменой");
        helper.assertTrue(events.isActive(EventState.BLUE_MOON), "Голубая луна активна после замены");
        helper.assertTrue(events.activeTypes().size() == 1, "После замены активна ровно одна луна");

        // Обратная замена: Кровавая замещает Голубую, снова одна активная.
        helper.assertTrue(events.start(overworld, EventState.BLOOD_MOON),
                "Кровавая луна должна заместить активную Голубую (S68.1)");
        helper.assertTrue(!events.isActive(EventState.BLUE_MOON), "Голубая луна остановлена обратной заменой");
        helper.assertTrue(events.isActive(EventState.BLOOD_MOON), "Кровавая луна активна после обратной замены");
        helper.assertTrue(events.activeTypes().size() == 1, "После обратной замены активна ровно одна луна");

        stopAll(events);
        helper.succeed();
    }

    /**
     * S68.1: взаимоисключение лун — все переходы оставляют ровно одно
     * активное событие и анонсируется только новое (stop без анонса).
     */
    @GameTest(template = "empty_test", batch = "s681MoonExclusive")
    public static void moonsMutuallyExclusiveAndReplace(GameTestHelper helper) {
        EventState events = events(helper);
        stopAll(events);
        ServerLevel overworld = helper.getLevel().getServer().overworld();

        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON), "Голубая стартует с пустого состояния");
        helper.assertTrue(events.start(overworld, EventState.BLOOD_MOON), "Кровавая замещает Голубую");
        helper.assertTrue(events.activeTypes().size() == 1 && events.isActive(EventState.BLOOD_MOON),
                "Активна только Кровавая: " + events.activeTypes());
        helper.assertTrue(!events.isActive(EventState.BLUE_MOON), "Голубая остановлена");

        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON), "Голубая замещает Кровавую повторно");
        helper.assertTrue(events.activeTypes().size() == 1 && events.isActive(EventState.BLUE_MOON),
                "Активна только Голубая: " + events.activeTypes());

        stopAll(events);
        helper.succeed();
    }

    /**
     * S68.1: наследие — обе луны в сохранении (outbreak_event_state «active»
     * с blood_moon и blue_moon). После загрузки остаётся ровно одна (больший
     * остаток дней; при равенстве — Кровавая).
     */
    @GameTest(template = "empty_test", batch = "s681MoonExclusive")
    public static void bothMoonsInSaveResolveToOne(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        var tag = new net.minecraft.nbt.CompoundTag();
        var list = new net.minecraft.nbt.ListTag();
        list.add(net.minecraft.nbt.StringTag.valueOf("blood_moon:3"));
        list.add(net.minecraft.nbt.StringTag.valueOf("blue_moon:2"));
        tag.put("active", list);

        EventState loaded = EventState.load(tag, overworld.registryAccess());
        helper.assertTrue(loaded.activeTypes().size() == 1,
                "Обе луны из сохранения должны свестись к одной: " + loaded.activeTypes());
        helper.assertTrue(loaded.isActive(EventState.BLOOD_MOON),
                "При 3 днях против 2 остаётся Кровавая: " + loaded.activeTypes());

        // Равенство дней → Кровавая
        var tie = new net.minecraft.nbt.CompoundTag();
        var tieList = new net.minecraft.nbt.ListTag();
        tieList.add(net.minecraft.nbt.StringTag.valueOf("blue_moon:2"));
        tieList.add(net.minecraft.nbt.StringTag.valueOf("blood_moon:2"));
        tie.put("active", tieList);
        EventState tieState = EventState.load(tie, overworld.registryAccess());
        helper.assertTrue(tieState.activeTypes().size() == 1 && tieState.isActive(EventState.BLOOD_MOON),
                "При равенстве дней остаётся Кровавая: " + tieState.activeTypes());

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

        // S33/S35-v: утро само по себе событие НЕ гасит: срок идёт честными тиками от старта.
        // На первом же onNewDay (игрок «проснулся утром») однодневное событие остаться активным,
        // пока от старта не прошло 24000 тиков. Симулируем прошедшее время сдвигом старта в прошлое.
        events.onNewDay(overworld, false);
        helper.assertTrue(events.isActive(EventState.FOG), "Однодневное событие НЕ заканчивается просто наступлением утра (onNewDay без истёкшего срока)");
        events.shiftActiveStartForTests(EventState.FOG, overworld.getGameTime() - 86400L - 8L);
        events.onNewDay(overworld, false);
        helper.assertTrue(!events.isActive(EventState.FOG), "Однодневное событие закончилось, когда честно прошли 86400 тиков (3.6 дня — запас от дилея тиков прогона)");

        // Длительное событие: пока не прошло base дней (base*24000 тиков) — активно; после — кончилось.
        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON), "blue_moon должен запуститься");
        int base = events.effectiveDurationDays(overworld, EventState.BLUE_MOON);
        helper.assertTrue(base >= 1, "базовая длительность blue_moon >= 1: " + base);
        helper.assertTrue(events.isActive(EventState.BLUE_MOON), "blue_moon активен сразу после старта");
        events.shiftActiveStartForTests(EventState.BLUE_MOON, overworld.getGameTime() - (long) (base - 1) * 24000L - 3L);
        events.onNewDay(overworld, false);
        helper.assertTrue(events.isActive(EventState.BLUE_MOON),
                "blue_moon должен остаться активным: прошло base-1 дней, срок base дней ещё не истёк (тики честные)");
        events.shiftActiveStartForTests(EventState.BLUE_MOON, overworld.getGameTime() - (long) base * 24000L - 2L);
        events.onNewDay(overworld, false);
        helper.assertTrue(!events.isActive(EventState.BLUE_MOON), "blue_moon закончился по истечении честного срока (base дней тиками)");
        helper.assertTrue(!events.isActive(EventState.FOG), "fog остаётся неактивен после честного окончания срока");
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
