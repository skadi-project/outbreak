package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Subscriber for wave events.
 * Listens to day changes and wave changes.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class WaveEventSubscriber {

    private static final DayTracker DAYS = new DayTracker();

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel world = event.getServer().overworld();
        if (world == null) return;

        long currentDay = world.getDayTime() / 24000L;
        if (!DAYS.advance(currentDay)) return;

        WaveState.get(world).notifyDayStart(world);
        CommandHandler.syncToAll(world);
        // Existing events expire even if nobody is online to see a new start.
        EventState.get(world).onNewDay(world, !world.players().isEmpty());
    }

    /** S28.2: сброс «последних суток» при старте и остановке сервера. */
    public static void resetForTests() {
        DAYS.lastDay = -1;
    }

    static final class DayTracker {
        private long lastDay = -1;

        boolean advance(long day) {
            // Loading (or rewinding time) establishes a baseline, not a dawn.
            boolean dawn = lastDay >= 0 && day > lastDay;
            lastDay = day;
            return dawn;
        }
    }
}
