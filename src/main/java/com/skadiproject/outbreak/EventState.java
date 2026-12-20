package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * S9.1: планировщик случайных событий.
 *
 * Каждое утро (смена дня) выполняется бросок шанса по каждому событию:
 * шанс растёт с волной (базовый + прирост за волну, из конфига).
 * Несовместимые события (Кровавая и Голубая луна) не идут одновременно.
 * Событие длится заданное число дней; состояние хранится в данных мира
 * и переживает перезапуск сервера (правило 5 AGENTS.md).
 *
 * Команды: /outbreak event start <тип>, /outbreak event stop [тип].
 */
public class EventState extends SavedData {
    private static final String DATA_NAME = "outbreak_event_state";

    /** Типы событий (PLAN.md раздел 11). */
    public static final String SUPPLY_DROP = "supply_drop";
    public static final String BLOOD_MOON = "blood_moon";
    public static final String BLUE_MOON = "blue_moon";
    public static final String HORDE = "horde";
    public static final String FOG = "fog";

    /** Все события. */
    public static final List<String> ALL_TYPES = List.of(SUPPLY_DROP, BLOOD_MOON, BLUE_MOON, HORDE, FOG);

    /**
     * Несовместимые события: событие -> список конфликтующих.
     * Кровавая и Голубая луна не идут одновременно (PLAN.md раздел 11).
     */
    private static final java.util.Map<String, List<String>> CONFLICTS = java.util.Map.of(
            BLOOD_MOON, List.of(BLUE_MOON),
            BLUE_MOON, List.of(BLOOD_MOON));

    /** Активные события: тип -> абсолютный gameTime старта (монотонный, не время суток,
     *  не «осталось дней»; смена дня/утро НЕ гасит событие — только истёкший срок в тиках от старта). */
    private final java.util.Map<String, Long> activeStart = new java.util.HashMap<>();
    /** Активные события: тип -> длительность в тиках (дни конфига * 24000). */
    private final java.util.Map<String, Long> activeTicks = new java.util.HashMap<>();

    /** Метка «старт неизвестен» — наследие сохранений со счётом «осталось дней» (S33/S35):
     *  срок такого события идёт от первой проверки (первое наступление дня после загрузки). */
    private static final long START_UNKNOWN = -1L; // -1 в NBT = «старт неизвестен/legacy» (срок идёт от первого наступления дня после)

    private java.util.Set<String> keys() {
        return activeStart.keySet();
    }

    public static EventState get(ServerLevel world) {
        return world.getServer().overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(EventState::new, EventState::load), DATA_NAME);
    }

    public EventState() {}

    // ------------------------------------------------------------------
    // Конфликты и продолжительность
    // ------------------------------------------------------------------

    /** Конфликтует ли событие с кем-то из активных. */
    private static boolean conflictsPair(String a, String b) {
        List<String> aBad = CONFLICTS.get(a);
        if (aBad != null && aBad.contains(b)) return true;
        List<String> bBad = CONFLICTS.get(b);
        return bBad != null && bBad.contains(a);
    }

    public boolean conflicts(String type) {
        List<String> bad = CONFLICTS.get(type);
        if (bad == null) return false;
        for (String other : bad) {
            if (keys().contains(other)) return true;
        }
        return false;
    }

    /** Длительность события в днях (правило 4: числа в конфиге). */
    public static int durationDays(String type) {
        return switch (type) {
            case BLOOD_MOON -> Config.EVENT_BLOOD_MOON_DAYS.get();
            case BLUE_MOON -> Config.EVENT_BLUE_MOON_DAYS.get();
            case FOG -> Config.EVENT_FOG_DAYS.get();
            // Разовые события: ящик и орда длятся один игровой день
            case SUPPLY_DROP, HORDE -> 1;
            default -> 1;
        };
    }

    /**
     * Голубая луна (S9.4, PLAN): чем выше волна, тем короче передышка —
     * 3 суток на ранних волнах, 1 в Безумии. По умолчанию линейно:
     * от базового значения на волне 1 до минимума к волне 9+.
     */
    public int effectiveDurationDays(ServerLevel world, String type) {
        if (!BLUE_MOON.equals(type)) return durationDays(type);
        int wave = WaveState.get(world).getWave();
        if (WaveState.get(world).isMadness()) return 1;
        int base = Config.EVENT_BLUE_MOON_DAYS.get();
        // От base на волне 1 до 1 на волне 9+
        return Math.max(1, base - Math.max(0, wave - 1) / 2);
    }

    // ------------------------------------------------------------------
    // Запуск / остановка
    // ------------------------------------------------------------------

    /**
     * Запустить событие. Возвращает false, если событие уже активно
     * или конфликтует с активным.
     */
    public boolean start(ServerLevel world, String type) {
        if (!ALL_TYPES.contains(type)) return false;
        if (keys().contains(type)) return false;
        // S68.1: взаимоисключение лун. Запуск второго штатно завершает первое
        // (замена) с одним анонсом перехода — это анонс уходящего события не
        // дублируется (stop без анонса), новый анонсируется один раз ниже.
        java.util.List<String> replaced = new java.util.ArrayList<>();
        for (String t : keys()) {
            if (conflictsPair(t, type)) {
                replaced.add(t);
            }
        }
        for (String t : replaced) {
            activeStart.remove(t);
            activeTicks.remove(t);
        }
        if (!replaced.isEmpty()) {
            setDirty();
            Outbreak.LOGGER.info("[Events] S68.1 replaced conflicting {} with {}", replaced, type);
        }
        int days = Math.max(1, effectiveDurationDays(world, type));
        activeStart.put(type, world.getGameTime());
        activeTicks.put(type, days * 24000L);
        setDirty();
        Outbreak.LOGGER.info("[Events] Started {} for {} day(s) ({} ticks honest game-time)", type, days, days * 24000L);
        // S9.2: при старте supply_drop ставим ящик с припасами и сообщаем координаты
        if (SUPPLY_DROP.equals(type)) {
            BlockPos cratePos = SupplyDropHandler.spawnCrate(world);
            if (cratePos == null) {
                Outbreak.LOGGER.warn("[Events] supply_drop started, but no crate spot found (no players or no safe spot)");
            }
        }
        // S9.5: при старте horde орда выходит сразу (команда или утренний бросок)
        if (HORDE.equals(type)) {
            HordeHandler.executeOnStart(world);
        }
        // S11.1: немедленный анонс лун при старте (титул+звук без ожидания ночи)
        if (BLOOD_MOON.equals(type)) {
            BloodMoonHandler.announceOnStart(world);
        }
        if (BLUE_MOON.equals(type)) {
            BlueMoonHandler.announceOnStart(world);
        }
        for (ServerPlayer p : world.getServer().overworld().players()) {
            p.sendSystemMessage(Component.literal(
                    "§6[Outbreak]§f Событие началось: §e" + type + "§f (осталось " + Math.max(1, remainingWholeDays(world, type)) + " дн.)"));
        }
        // S9.3: синхронизация событий с клиентами (визуальные эффекты)
        EventSyncPacket.sendToAll(world);
        return true;
    }

    /** Остановить событие (все, если тип не задан). */
    public boolean stop(String type) {
        if (type == null || type.isEmpty()) {
            boolean any = !keys().isEmpty();
            activeStart.clear();
            activeTicks.clear();
            if (any) setDirty();
            return any;
        }
        boolean removed = activeStart.remove(type) != null;
        activeTicks.remove(type);
        if (removed) setDirty();
        return removed;
    }

    public boolean isActive(String type) {
        return keys().contains(type);
    }

    /** Активные события (копия). */
    public java.util.List<String> activeTypes() {
        return new java.util.ArrayList<>(keys());
    }

    /** Оставшиеся целые дни по честному сроку (тики от старта; START_UNKNOWN → 1 на первый день). */
    public long remainingWholeDays(ServerLevel world, String type) {
        Long start = activeStart.get(type);
        Long ticks = activeTicks.get(type);
        if (start == null || ticks == null) return 0;
        if (start == START_UNKNOWN) return 1;
        long left = start + ticks - world.getGameTime();
        return Math.max(0L, (left + 23999L) / 24000L);
    }

    /** Только тесты: сдвиг старта активного события в прошлое (симуляция истёкших честных тиков). */
    public void shiftActiveStartForTests(String type, long gameTimeStart) {
        if (activeStart.containsKey(type)) {
            activeStart.put(type, gameTimeStart);
            setDirty();
        }
    }

    /** Только тесты (обёртка от storage-синглтона мира). */
    public static void setActiveStartForTests(ServerLevel world, String type, long gameTimeStart) {
        get(world).shiftActiveStartForTests(type, gameTimeStart);
    }

    /** Status for an arriving player, without replaying any start effects. */
    java.util.List<Component> activeNotices(ServerLevel world) {
        return ALL_TYPES.stream().filter(keys()::contains)
                .map(type -> (Component) Component.translatable("event.outbreak.active",
                        Component.translatable("event.outbreak.name." + type), remainingWholeDays(world, type)))
                .toList();
    }

    // ------------------------------------------------------------------
    // Утренний бросок шанса (вызывается при смене дня)
    // ------------------------------------------------------------------

    /**
     * Утренний тик: уменьшить длительность активных событий,
     * затем бросить шанс по каждому неактивному событию.
     * Шанс = base + perWave * (волна - 1), ограничен max.
     */
    public void onNewDay(ServerLevel world) {
        onNewDay(world, true);
    }

    /**
     * Утренний тик с управлением броском шанса. Вариант без броска —
     * для GameTest (проверка тикера длительности изолированно от случайных
     * стартов событий и их побочных эффектов: ящик/орда).
     */
    public void onNewDay(ServerLevel world, boolean rollChances) {
        // 1. Честный срок в тиках от старта: смена дня/утро само по себе событие НЕ гасит.
        //    Событие заканчивается, когда от старта прошло durationTicks (дни конфига * 24000)
        //    монотонно по gameTime мира — без пауз по фазам суток.
        boolean ended = false;
        long now = world.getGameTime();
        var it = activeStart.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            String type = e.getKey();
            long start = e.getValue();
            Long ticks = activeTicks.get(type);
            if (ticks == null) {
                continue;
            }
            if (start == START_UNKNOWN) {
                // наследие «осталось дней» (маркер -1 из NBT): срок честно от первого дня после загрузки.
                // F14: не считать любые отрицательные значения legacy — тестовый сдвиг старта
                // в прошлое при малом gameTime может дать отрицательный start, но срок уже истёк.
                e.setValue(now);
                continue;
            }
            if (now - start >= ticks) {
                it.remove();
                activeTicks.remove(type);
                ended = true;
                Outbreak.LOGGER.info("[Events] Ended {} (honest {} ticks elapsed)", type, now - start);
                for (ServerPlayer p : world.getServer().overworld().players()) {
                    p.sendSystemMessage(Component.literal(
                            "§6[Outbreak]§f Событие закончилось: §e" + type));
                }
            }
        }
        setDirty();
        if (ended) EventSyncPacket.sendToAll(world);

        if (!rollChances) return;

        // 2. Бросок шанса по каждому событию
        int wave = WaveState.get(world).getWave();
        java.util.Random random = new java.util.Random();
        for (String type : ALL_TYPES) {
            if (keys().contains(type)) continue;
            // S68.1: конфликтующее активное событие заменяется в start() (один анонс перехода)
            int chance = chanceFor(type, wave);
            if (chance <= 0) continue;
            int roll = random.nextInt(100);
            if (roll < chance) {
                start(world, type);
            }
        }
    }

    /** Шанс события в процентах: base + perWave * (волна - 1), ограничен max. */
    public static int chanceFor(String type, int wave) {
        int base = switch (type) {
            case SUPPLY_DROP -> Config.EVENT_SUPPLY_DROP_BASE.get();
            case BLOOD_MOON -> Config.EVENT_BLOOD_MOON_BASE.get();
            case BLUE_MOON -> Config.EVENT_BLUE_MOON_BASE.get();
            case HORDE -> Config.EVENT_HORDE_BASE.get();
            case FOG -> Config.EVENT_FOG_BASE.get();
            default -> 0;
        };
        int perWave = Config.EVENT_CHANCE_PER_WAVE.get();
        int max = Config.EVENT_CHANCE_MAX.get();
        return Math.min(max, base + perWave * Math.max(0, wave - 1));
    }

    // ------------------------------------------------------------------
    // Сохранение / загрузка
    // ------------------------------------------------------------------

    public static EventState load(CompoundTag tag, HolderLookup.Provider provider) {
        EventState state = new EventState();
        ListTag list = tag.getList("active", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            String[] parts = list.getString(i).split(":");
            if (parts.length < 2 || parts.length > 3) {
                continue;
            }
            // S31.4: мусор в сохранении не должен давать активных событий.
            // Известный тип, срок больше нуля — иначе запись мусорная
            // (например «fog:-5», «unknown_type:2» или неизвестные части).
            if (!ALL_TYPES.contains(parts[0])) {
                continue;
            }
            try {
                if (parts.length == 3) {
                    // новый формат: тип:gameTimeСтарта:тики
                    long start = Long.parseLong(parts[1]);
                    long ticks = Long.parseLong(parts[2]);
                    if (ticks > 0) {
                        state.activeStart.put(parts[0], start);
                        state.activeTicks.put(parts[0], ticks);
                    }
                } else {
                    // наследие S33/S35: «тип:осталось дней» — срок идёт от первого дня после загрузки
                    int days = Integer.parseInt(parts[1]);
                    if (days > 0) {
                        state.activeStart.put(parts[0], START_UNKNOWN);
                        state.activeTicks.put(parts[0], days * 24000L);
                    }
                }
            } catch (NumberFormatException ignored) {
                // Нечисловая часть (старта/дней/тиков) — запись мусорная
            }
        }
        // S68.1: наследие — обе луны в одном сохранении. Держим одну активную:
        // больший честный срок (тики); при равенстве — Кровавую (записано в допущения).
        if (state.keys().contains(BLOOD_MOON) && state.keys().contains(BLUE_MOON)) {
            long bloodTicks = state.activeTicks.getOrDefault(BLOOD_MOON, 0L);
            long blueTicks = state.activeTicks.getOrDefault(BLUE_MOON, 0L);
            String keep = blueTicks > bloodTicks ? BLUE_MOON : BLOOD_MOON;
            state.activeStart.remove(BLOOD_MOON);
            state.activeTicks.remove(BLOOD_MOON);
            state.activeStart.remove(BLUE_MOON);
            state.activeTicks.remove(BLUE_MOON);
            state.activeStart.put(keep, START_UNKNOWN);
            state.activeTicks.put(keep, Math.max(bloodTicks, blueTicks));
            Outbreak.LOGGER.info("[Events] S68.1 both moons in save, kept {} (blood {}t, blue {}t)", keep, bloodTicks, blueTicks);
        }
        return state;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (String type : keys()) {
            Long start = activeStart.get(type);
            Long ticks = activeTicks.get(type);
            if (start == null || ticks == null) {
                continue;
            }
            // START_UNKNOWN (-1 и legacy MIN_VALUE) пишется как «-1»: roundtrip не теряет активность,
            // первый onNewDay после загрузки начинает честный срок от этого дня (не мгновенный конец).
            long writeStart = start == START_UNKNOWN || start < 0 ? START_UNKNOWN : start;
            list.add(StringTag.valueOf(type + ":" + writeStart + ":" + ticks));
        }
        tag.put("active", list);
        return tag;
    }
}
