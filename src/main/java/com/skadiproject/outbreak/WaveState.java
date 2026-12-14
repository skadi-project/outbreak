package com.skadiproject.outbreak;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Saved data for wave and day progression.
 * Persisted across world reloads and server restarts.
 */
public class WaveState extends SavedData {
    private static final String DATA_NAME = "outbreak_wave_state";
    static final int DAYS_PER_WAVE = 10;

    private int day;
    private int wave;
    private boolean madness;
    private int bossWave;
    private final java.util.List<WaveEventListener> listeners = new java.util.ArrayList<>();

    public WaveState(int day, int wave, boolean madness) {
        this.day = day;
        this.wave = wave;
        this.madness = madness;
    }

    public WaveState() {
        this(0, 0, false);
    }

    public int getDay() {
        return day;
    }

    public void setDay(int day) {
        this.day = day;
        this.setDirty();
    }

    public void setDay(ServerLevel world, int day) {
        this.day = day;
        this.setDirty();
    }

    public int getTimeToNextWave() {
        // Calculate time to next wave (days remaining until day % 10 == 0)
        int daysToNextWave = DAYS_PER_WAVE - (day % DAYS_PER_WAVE);
        if (daysToNextWave == DAYS_PER_WAVE) daysToNextWave = 0;
        return daysToNextWave;
    }

    public int getWave() {
        return wave;
    }

    public void setWave(ServerLevel world, int wave) {
        if (wave != this.wave) {
            this.wave = wave;
            this.setDirty();
            // S10/S11: команда /outbreak wave set — тестовый сценарий. Если
            // босс этой волны уже приходил в прошлой сессии (bossWave >= wave,
            // например после проверки S8), защита от повторного спавна
            // навсегда заблокирует босса. Сбрасываем, чтобы боссовая волна
            // всегда выдавала босса при явной установке волны.
            if (this.bossWave >= wave) {
                this.bossWave = 0;
                this.setDirty();
            }
            this.notifyWaveStart(world);
        }
    }

    /**
     * Задаёт волну без события начала волны (замены мобов и анонсы не
     * запускаются). Для тестов GameTest: параллельные тесты читают
     * глобальное состояние волны, а событие заменило бы их мобов.
     */
    public void setWaveSilent(ServerLevel world, int wave) {
        this.wave = wave;
        this.setDirty();
    }

    public boolean isMadness() {
        return madness;
    }

    public void setMadness(boolean madness) {
        this.madness = madness;
        this.setDirty();
    }

    /**
     * Add a listener to receive wave events.
     */
    public void addListener(WaveEventListener listener) {
        listeners.add(listener);
    }

    /**
     * Remove a listener.
     */
    public void removeListener(WaveEventListener listener) {
        listeners.remove(listener);
    }

    /**
     * Notify all listeners that a wave has started.
     * Uses WaveEvents registry to avoid storing listeners in SavedData.
     */
    public void notifyWaveStart(ServerLevel world) {
        WaveEvents.fireWaveStart(world, wave);
    }

    /**
     * Notify all listeners that a day has started.
     * Uses WaveEvents registry to avoid storing listeners in SavedData.
     * Waves increase every 10 days (240,000 game ticks).
     */
    public void notifyDayStart(ServerLevel world) {
        // Смена суток: если день не изменился (повторный вызов в тот же день,
        // например перезаход в мир), волна не пересчитывается. Иначе каждый
        // перезапуск мира в день, кратный 10, накручивал волну ещё раз.
        int newDay = (int) (world.getDayTime() / 24000L);
        if (newDay == this.day) {
            WaveEvents.fireDayStart(world, day);
            return;
        }
        this.day = newDay;
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[WaveState] Day {} started, wave {}", day, wave);
        }
        setDirty();

        // Increase wave every 10 days (starting from day 0)
        if (this.day % DAYS_PER_WAVE == 0 && this.day > 0) {
            this.wave++;
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[WaveState] Wave increased to {}", wave);
            }
            WaveEvents.fireWaveStart(world, wave);
        }

        WaveEvents.fireDayStart(world, day);
    }

    /**
     * Get wave state from server level.
     */
    public static WaveState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(WaveState::new, WaveState::load, null),
                DATA_NAME
        );
    }

    /**
     * Get wave state from generic level (for compatibility).
     * Note: This will only work for ServerLevel.
     */
    public static WaveState get(Level level) {
        if (level instanceof ServerLevel serverLevel) {
            return get(serverLevel);
        }
        throw new IllegalArgumentException("Level must be ServerLevel, not " + level.getClass().getSimpleName());
    }

    /**
     * Load existing wave state from tags.
     * Static method called by Minecraft to deserialize data.
     */
    public static WaveState load(CompoundTag tag, HolderLookup.Provider provider) {
        WaveState state = new WaveState();
        state.load(tag);
        return state;
    }

    /**
     * Save wave state to tags.
     * Called by Minecraft when data needs to be persisted.
     */
    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider provider) {
        tag.putInt("day", day);
        tag.putInt("wave", wave);
        tag.putBoolean("madness", madness);
        tag.putInt("bossWave", bossWave);
        return tag;
    }

    /**
     * Load wave state from tags.
     * Called by Minecraft to deserialize data.
     */
    public void load(CompoundTag tag) {
        day = tag.getInt("day");
        wave = tag.getInt("wave");
        madness = tag.getBoolean("madness");
        bossWave = tag.getInt("bossWave");
    }

    /**
     * S8.3: последняя волна, на которую уже приходил босс (босс один раз
     * на свою волну; переживает перезапуск — правило 5).
     */
    public int getBossWave() {
        return bossWave;
    }

    public void setBossWave(int bossWave) {
        this.bossWave = bossWave;
        this.setDirty();
    }
}
