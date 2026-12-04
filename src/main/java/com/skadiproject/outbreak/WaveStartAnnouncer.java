package com.skadiproject.outbreak;

import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;

/**
 * При начале волны показывает крупную надпись (title) всем игрокам
 * в Верхнем мире и играет звуковой сигнал (ванильный звук с изменённым тоном).
 * Регистрируется вручную через WaveEvents.register в Outbreak.commonSetup.
 */
public class WaveStartAnnouncer implements WaveEventListener {

    /** Ванильный звук рога рейда как сигнал начала волны. */
    private static final Holder.Reference<SoundEvent> WAVE_SOUND = SoundEvents.RAID_HORN;

    @Override
    public void onWaveStart(ServerLevel world, int wave) {
        // Только Верхний мир
        if (world.dimension() != Level.OVERWORLD) {
            return;
        }

        Component title = Component.translatable(
                Config.FORCED_MADNESS.get()
                        || WaveState.get(world.getServer().overworld()).isMadness()
                        ? "outbreak.wave_start.madness"
                        : "outbreak.wave_start",
                wave);

        for (ServerPlayer player : world.players()) {
            // Крупная надпись на экране
            player.connection.send(
                    new net.minecraft.network.protocol.game.ClientboundSetTitlesAnimationPacket(
                            10, 70, 20));
            player.connection.send(
                    new net.minecraft.network.protocol.game.ClientboundSetSubtitleTextPacket(
                            Component.translatable("outbreak.wave_start.subtitle")));
            player.connection.send(
                    new net.minecraft.network.protocol.game.ClientboundSetTitleTextPacket(title));

            // S11.1: сирена волны — событие мода outbreak:wave_siren
            // (звучание задаёт sounds.json), прямой пакет volume 64.
            OutbreakSounds.playForPlayer(OutbreakSounds.WAVE_SIREN, player,
                    SoundSource.NEUTRAL, 64.0F, 0.6F);

            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[WaveStartAnnouncer] Wave {} announced to {}", wave,
                        player.getName().getString());
            }
        }
    }

    @Override
    public void onDayStart(ServerLevel world, int day) {
        // Начало суток не анонсируется
    }
}
