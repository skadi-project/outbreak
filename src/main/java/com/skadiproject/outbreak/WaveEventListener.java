package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;

/**
 * Listener interface for wave events.
 * Implement this to react to wave starts and day starts.
 */
public interface WaveEventListener {
    /**
     * Called when a new wave begins.
     * @param world The server world
     * @param wave The new wave number
     */
    void onWaveStart(ServerLevel world, int wave);

    /**
     * Called when a new day begins.
     * @param world The server world
     * @param day The new day number
     */
    void onDayStart(ServerLevel world, int day);
}
