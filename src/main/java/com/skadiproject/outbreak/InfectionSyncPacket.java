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
 *
 * <p>S63.1: вместе со стадией синхронизируется остаток времени стадии в тиках
 * реального серверного времени ({@code ticksLeft}) — источник для индикатора
 * «таймер до заражения» в Нижнем мире. Источник истины — серверные данные
 * игрока {@link InfectionData}; на клиенте только отображение.
 */
public record InfectionSyncPacket(int stage, int ticksLeft) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "infection_sync");

    public InfectionSyncPacket(int stage) {
        this(stage, 0);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static final StreamCodec<FriendlyByteBuf, InfectionSyncPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.VAR_INT,
        InfectionSyncPacket::stage,
        ByteBufCodecs.VAR_INT,
        InfectionSyncPacket::ticksLeft,
        InfectionSyncPacket::new
    );

    public static final CustomPacketPayload.Type<InfectionSyncPacket> TYPE = new CustomPacketPayload.Type<>(ID);

    /**
     * Отправляет клиенту игрока его текущую стадию заражения и остаток тиков.
     */
    public static void send(ServerPlayer player, int stage, int ticksLeft) {
        PacketDistributor.sendToPlayer(player, new InfectionSyncPacket(
                Math.max(0, Math.min(InfectionData.MAX_STAGE, stage)),
                Math.max(0, ticksLeft)));
    }

    /**
     * Отправляет стадию из данных игрока (остаток тиков — тоже из данных).
     */
    public static void sendCurrent(ServerPlayer player) {
        InfectionData data = InfectionData.get(player);
        send(player, data.getStage(), data.getStageTicksLeft());
    }

    /**
     * Отправляет стадию без смены остатка (обратная совместимость точек,
     * где таймер не менялся).
     */
    public static void sendStage(ServerPlayer player, int stage) {
        send(player, stage, InfectionData.get(player).getStageTicksLeft());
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
                    InfectionSymptomsHandler.clientStageTicksLeft = Math.max(0, payload.ticksLeft());
                }).exceptionally(e -> {
                    Outbreak.LOGGER.error("[InfectionSync] Error processing packet on client", e);
                    return null;
                })
            );
        }
    }
}