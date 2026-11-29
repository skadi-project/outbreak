package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player.BedSleepingProblem;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.CanPlayerSleepEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Обработчик ограничений на сон во время эпидемии.
 * Блокирует использование кровати, если эпидемия активна.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class SleepRestrictionHandler {

    /**
     * Проверяет, можно ли игроку лечь в кровать.
     * Блокирует сон во время эпидемии (wave > 0 или madness).
     */
    @SubscribeEvent
    public static void onCanPlayerSleep(CanPlayerSleepEvent event) {
        ServerPlayer player = event.getEntity();
        var waveState = WaveState.get((ServerLevel) player.level());

        // Если эпидемия активна (волна > 0 или безумие), блокируем сон
        if (waveState.getWave() > 0 || waveState.isMadness()) {
            // Устанавливаем проблему сна
            event.setProblem(BedSleepingProblem.NOT_POSSIBLE_NOW);
        }
    }
}
