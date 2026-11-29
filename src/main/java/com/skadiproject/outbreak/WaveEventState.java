package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;

/**
 * State for wave event tracking.
 * Used between server ticks to detect changes.
 */
public class WaveEventState {
    private static ServerLevel lastWorld = null;
    private static int lastDay = 0;
    private static int lastWave = 0;

    public static ServerLevel getLastWorld() {
        return lastWorld;
    }

    public static void setLastWorld(ServerLevel world) {
        lastWorld = world;
    }

    public static int getLastDay() {
        return lastDay;
    }

    public static void setLastDay(int day) {
        lastDay = day;
    }

    public static int getLastWave() {
        return lastWave;
    }

    public static void setLastWave(int wave) {
        lastWave = wave;
    }
}
