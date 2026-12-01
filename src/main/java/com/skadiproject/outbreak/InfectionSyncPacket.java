package com.skadiproject.outbreak;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * S4.6: синхронизация стадии заражения игрока с его клиентом (сервер → клиент).
 * Нужна для симптомов: сердцебиение, эффекты экрана, значок в HUD.
 */
public record InfectionSyncPacket(int stage) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "infection_sync");

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static final StreamCodec<FriendlyByteBuf, InfectionSyncPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        InfectionSyncPacket::stage,
        InfectionSyncPacket::new
    );

    public static final CustomPacketPayload.Type<InfectionSyncPacket> TYPE = new CustomPacketPayload.Type<>(ID);

    /**
     * Отправляет клиенту игрока его текущую стадию заражения.
     */
    public static void send(ServerPlayer player, int stage) {
        PacketDistributor.sendToPlayer(player, new InfectionSyncPacket(stage));
    }

    /**
     * Отправляет текущую стадию из данных игрока.
     */
    public static void sendCurrent(ServerPlayer player) {
        send(player, InfectionData.get(player).getStage());
    }

    @EventBusSubscriber(modid = Outbreak.MODID)
    public static class Registration {
        @SubscribeEvent
        public static void onRegisterPayloadHandlers(RegisterPayloadHandlersEvent event) {
            PayloadRegistrar registrar = event.registrar("1");
            registrar.playToClient(
                TYPE,
                STREAM_CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    InfectionSymptomsHandler.clientStage = Math.max(0, Math.min(InfectionData.MAX_STAGE, payload.stage()));
                }).exceptionally(e -> {
                    Outbreak.LOGGER.error("[InfectionSync] Error processing packet on client", e);
                    return null;
                })
            );
        }
    }
}
