package com.skadiproject.outbreak;

import io.netty.buffer.ByteBuf;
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
            // Регистрируем пакет для двусторонней связи
            // На клиенте обработчик будет вызван автоматически
            registrar.playBidirectional(
                TYPE,
                STREAM_CODEC,
                (payload, context) -> {
                    Outbreak.LOGGER.info("[WaveSync] Received: wave={}, day={}, timeToNextWave={}, madness={}",
                        payload.wave(),
                        payload.day(),
                        payload.timeToNextWave(),
                        payload.madness()
                    );
                    context.enqueueWork(() -> {
                        Outbreak.LOGGER.info("[WaveSync] Packet processed on client thread");
                    }).exceptionally(e -> {
                        Outbreak.LOGGER.error("[WaveSync] Error processing packet on client", e);
                        return null;
                    });
                }
            );
        }
    }
}
