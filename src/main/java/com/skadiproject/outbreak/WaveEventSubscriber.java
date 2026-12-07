package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Subscriber for wave events.
 * Listens to day changes and wave changes.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class WaveEventSubscriber {

    private static long lastDay = -1;

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel world = event.getServer().overworld();
        if (world == null) return;

        long currentDay = world.getDayTime() / 24000L;
        if (currentDay != lastDay) {
            lastDay = currentDay;
            WaveState state = WaveState.get(world);
            int oldWave = state.getWave();
            state.notifyDayStart(world);
            // После смены суток рассылаем обновление HUD всем игрокам
            CommandHandler.syncToAll(world);
            // S9.1: утренний бросок шанса по каждому событию + тик длительности
            EventState.get(world).onNewDay(world);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        lastDay = -1;
    }

    /** S28.2: сброс «последних суток» при старте и остановке сервера. */
    public static void resetForTests() {
        lastDay = -1;
    }
}
