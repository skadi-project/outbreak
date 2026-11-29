package com.skadiproject.outbreak;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Registry for wave event listeners.
 * Listeners are called when waves or days change.
 */
public final class WaveEvents {
    private static final List<WaveEventListener> LISTENERS = new CopyOnWriteArrayList<>();

    private WaveEvents() {}

    public static void register(WaveEventListener listener) {
        LISTENERS.add(listener);
    }

    public static void fireWaveStart(ServerLevel world, int wave) {
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[WaveEvents] Firing wave start event for wave {}", wave);
        }
        for (WaveEventListener l : LISTENERS) l.onWaveStart(world, wave);

        // Sync wave data to all players
        for (ServerPlayer player : world.players()) {
            Outbreak.sendToClient(player);
        }
    }

    public static void fireDayStart(ServerLevel world, int day) {
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[WaveEvents] Firing day start event for day {}", day);
        }
        for (WaveEventListener l : LISTENERS) l.onDayStart(world, day);

        // Sync wave data to all players
        for (ServerPlayer player : world.players()) {
            Outbreak.sendToClient(player);
        }
    }
}
