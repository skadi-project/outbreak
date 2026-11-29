package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;

/**
 * Debug listener that logs wave and day events.
 * This listener satisfies the S1.4 criterion: "при debug: true в логе видна запись о начале каждой волны".
 */
public class DebugLogListener implements WaveEventListener {
    @Override
    public void onWaveStart(ServerLevel world, int wave) {
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Wave {} started (listener called)", wave);
        }
    }

    @Override
    public void onDayStart(ServerLevel world, int day) {
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Day {} started (listener called)", day);
        }
    }
}
