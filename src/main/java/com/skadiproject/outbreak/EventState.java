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

    /** Активные события: тип -> оставшиеся дни. */
    private final java.util.Map<String, Integer> active = new java.util.HashMap<>();

    public static EventState get(ServerLevel world) {
        return world.getServer().overworld().getDataStorage()
                .computeIfAbsent(new SavedData.Factory<>(EventState::new, EventState::load), DATA_NAME);
    }

    public EventState() {}

    // ------------------------------------------------------------------
    // Конфликты и продолжительность
    // ------------------------------------------------------------------

    /** Конфликтует ли событие с кем-то из активных. */
    public boolean conflicts(String type) {
        List<String> bad = CONFLICTS.get(type);
        if (bad == null) return false;
        for (String other : bad) {
            if (active.containsKey(other)) return true;
        }
        return false;
    }

    /** S68.1: взаимоисключение лун — конфликт в обе стороны (a конфликтует с b и наоборот). */
    private static boolean conflictsPair(String a, String b) {
        List<String> aBad = CONFLICTS.get(a);
        if (aBad != null && aBad.contains(b)) return true;
        List<String> bBad = CONFLICTS.get(b);
        return bBad != null && bBad.contains(a);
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
        if (active.containsKey(type)) return false;
        // S68.1: взаимоисключение лун. Запуск второго штатно завершает первое
        // (замена) с одним анонсом перехода — это анонс уходящего события не
        // дублируется (stop без анонса), новый анонсируется один раз ниже.
        java.util.List<String> replaced = new java.util.ArrayList<>();
        for (String t : active.keySet()) {
            if (conflictsPair(t, type)) {
                replaced.add(t);
            }
        }
        for (String t : replaced) {
            active.remove(t);
        }
        if (!replaced.isEmpty()) {
            setDirty();
            Outbreak.LOGGER.info("[Events] S68.1 replaced conflicting {} with {}", replaced, type);
        }
        int days = effectiveDurationDays(world, type);
        active.put(type, Math.max(1, days));
        setDirty();
        Outbreak.LOGGER.info("[Events] Started {} for {} day(s)", type, days);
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
                    "§6[Outbreak]§f Событие началось: §e" + type + "§f (осталось " + days + " дн.)"));
        }
        // S9.3: синхронизация событий с клиентами (визуальные эффекты)
        EventSyncPacket.sendToAll(world);
        return true;
    }

    /** Остановить событие (все, если тип не задан). */
    public boolean stop(String type) {
        if (type == null || type.isEmpty()) {
            boolean any = !active.isEmpty();
            active.clear();
            if (any) setDirty();
            return any;
        }
        boolean removed = active.remove(type) != null;
        if (removed) setDirty();
        return removed;
    }

    public boolean isActive(String type) {
        return active.containsKey(type);
    }

    /** Активные события (копия). */
    public List<String> activeTypes() {
        return new ArrayList<>(active.keySet());
    }

    /** Status for an arriving player, without replaying any start effects. */
    List<Component> activeNotices() {
        return ALL_TYPES.stream().filter(active::containsKey)
                .map(type -> (Component) Component.translatable("event.outbreak.active",
                        Component.translatable("event.outbreak.name." + type), active.get(type)))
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
        // 1. Тикаем длительность активных
        boolean ended = false;
        var it = active.entrySet().iterator();
        while (it.hasNext()) {
            var e = it.next();
            int left = e.getValue() - 1;
            if (left <= 0) {
                it.remove();
                ended = true;
                Outbreak.LOGGER.info("[Events] Ended {}", e.getKey());
                for (ServerPlayer p : world.getServer().overworld().players()) {
                    p.sendSystemMessage(Component.literal(
                            "§6[Outbreak]§f Событие закончилось: §e" + e.getKey()));
                }
            } else {
                e.setValue(left);
            }
        }
        setDirty();
        if (ended) EventSyncPacket.sendToAll(world);

        if (!rollChances) return;

        // 2. Бросок шанса по каждому событию
        int wave = WaveState.get(world).getWave();
        java.util.Random random = new java.util.Random();
        for (String type : ALL_TYPES) {
            if (active.containsKey(type)) continue;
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
            if (parts.length != 2) {
                continue;
            }
            // S31.4: мусор в сохранении не должен давать активных событий.
            // Известный тип, остаток дней больше нуля — иначе запись мусорная
            // (например «fog:-5» или «unknown_type:2»).
            if (!ALL_TYPES.contains(parts[0])) {
                continue;
            }
            try {
                int days = Integer.parseInt(parts[1]);
                if (days > 0) {
                    state.active.put(parts[0], days);
                }
            } catch (NumberFormatException ignored) {
                // Нечисловой остаток дней — запись мусорная
            }
        }
        // S68.1: наследие — обе луны в одном сохранении. Держим одну активную:
        // больший остаток дней; при равенстве — Кровавую (записано в допущения).
        if (state.active.containsKey(BLOOD_MOON) && state.active.containsKey(BLUE_MOON)) {
            int bloodDays = state.active.get(BLOOD_MOON);
            int blueDays = state.active.get(BLUE_MOON);
            String keep = blueDays > bloodDays ? BLUE_MOON : BLOOD_MOON;
            state.active.remove(BLOOD_MOON);
            state.active.remove(BLUE_MOON);
            state.active.put(keep, Math.max(bloodDays, blueDays));
            Outbreak.LOGGER.info("[Events] S68.1 both moons in save, kept {} (blood {}d, blue {}d)", keep, bloodDays, blueDays);
        }
        return state;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        ListTag list = new ListTag();
        for (var e : active.entrySet()) {
            list.add(StringTag.valueOf(e.getKey() + ":" + e.getValue()));
        }
        tag.put("active", list);
        return tag;
    }
}
