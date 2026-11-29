package com.skadiproject.outbreak;

import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/**
 * Saved data for wave and day progression.
 * Persisted across world reloads and server restarts.
 */
public class WaveState extends SavedData {
    private static final String DATA_NAME = "outbreak_wave_state";

    private int day;
    private int wave;
    private boolean madness;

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

    public int getWave() {
        return wave;
    }

    public void setWave(int wave) {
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
     * Get wave state from server level.
     */
    public static WaveState get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(WaveState::new, WaveState::load, null),
                DATA_NAME
        );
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
    }
}
