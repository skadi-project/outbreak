package com.skadiproject.outbreak;

import io.netty.buffer.ByteBuf;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Пакет для синхронизации данных волны с клиентом.
 * Отправляется только с сервера на клиент (playToClient).
 */
public record WaveSyncPacket(int wave, int day, int timeToNextWave, boolean madness) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "wave_sync");

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static final StreamCodec<FriendlyByteBuf, WaveSyncPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        WaveSyncPacket::wave,
        ByteBufCodecs.VAR_INT,
        WaveSyncPacket::day,
        ByteBufCodecs.VAR_INT,
        WaveSyncPacket::timeToNextWave,
        ByteBufCodecs.BOOL,
        WaveSyncPacket::madness,
        WaveSyncPacket::new
    );

    public static final CustomPacketPayload.Type<WaveSyncPacket> TYPE = new CustomPacketPayload.Type<>(ID);

    /**
     * Регистрирует обработчик на сервере.
     */
    @EventBusSubscriber(modid = Outbreak.MODID)
    public static class Registration {
        @SubscribeEvent
        public static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
            PayloadRegistrar registrar = event.registrar("1");
            // Регистрируем обработчик только на клиенте: пакет ходит сервер → клиент
            registrar.playToClient(
                TYPE,
                STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (Config.DEBUG.get()) {
                        Outbreak.LOGGER.info("[WaveSync] Received: wave={}, day={}, timeToNextWave={}, madness={}",
                            payload.wave(),
                            payload.day(),
                            payload.timeToNextWave(),
                            payload.madness()
                        );
                    }
                    // Обновляем клиентские значения для HUD
                    WaveHUDPacketHandler.clientWave = payload.wave();
                    WaveHUDPacketHandler.clientDay = payload.day();
                    WaveHUDPacketHandler.clientTimeToNextWave = payload.timeToNextWave();
                    WaveHUDPacketHandler.clientMadness = payload.madness();
                    WaveHUDPacketHandler.received = true;
                }).exceptionally(e -> {
                    Outbreak.LOGGER.error("[WaveSync] Error processing packet on client", e);
                    return null;
                })
            );
        }
    }
}
