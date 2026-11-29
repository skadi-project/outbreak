package com.skadiproject.outbreak;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Пакет для синхронизации лимита зомби с клиента.
 */
public record ZombieSyncPacket(int maxZombiesPerPlayer) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "zombie_sync");

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static final StreamCodec<FriendlyByteBuf, ZombieSyncPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        ZombieSyncPacket::maxZombiesPerPlayer,
        ZombieSyncPacket::new
    );

    public static final CustomPacketPayload.Type<ZombieSyncPacket> TYPE = new CustomPacketPayload.Type<>(ID);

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
                        Outbreak.LOGGER.info("[ZombieSync] Received: maxZombiesPerPlayer={}", payload.maxZombiesPerPlayer());
                    }
                    WaveHUDPacketHandler.clientMaxZombies = payload.maxZombiesPerPlayer();
                }).exceptionally(e -> {
                    Outbreak.LOGGER.error("[ZombieSync] Error processing packet on client", e);
                    return null;
                })
            );
        }
    }
}
