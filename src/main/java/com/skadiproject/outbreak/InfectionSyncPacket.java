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
 * <p>S63.1: вместе со стадией синхронизируются остаток времени стадии в тиках
 * реального серверного времени ({@code ticksLeft}) и счётчик пребывания в
 * Нижнем мире в тиках ({@code netherTicks}) — источник для индикатора
 * «таймер Nether exposure до первого заражения» в Нижнем мире. Источник истины
 * — серверные данные игрока {@link InfectionData}; на клиенте только отображение.
 */
public record InfectionSyncPacket(int stage, int ticksLeft, int netherTicks) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "infection_sync");

    public InfectionSyncPacket(int stage, int ticksLeft) {
        this(stage, ticksLeft, 0);
    }

    public InfectionSyncPacket(int stage) {
        this(stage, 0, 0);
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
        ByteBufCodecs.VAR_INT,
        InfectionSyncPacket::netherTicks,
        InfectionSyncPacket::new
    );

    public static final CustomPacketPayload.Type<InfectionSyncPacket> TYPE = new CustomPacketPayload.Type<>(ID);

    /**
     * Отправляет клиенту игрока стадию, остаток тиков стадии и счётчик Нижнего мира.
     */
    public static void send(ServerPlayer player, int stage, int ticksLeft, int netherTicks) {
        PacketDistributor.sendToPlayer(player, new InfectionSyncPacket(
                Math.max(0, Math.min(InfectionData.MAX_STAGE, stage)),
                Math.max(0, ticksLeft),
                Math.max(0, netherTicks)));
    }

    /**
     * Отправляет текущие значения из данных игрока (источник истины).
     */
    public static void sendCurrent(ServerPlayer player) {
        InfectionData data = InfectionData.get(player);
        send(player, data.getStage(), data.getStageTicksLeft(), data.getNetherTicks());
    }

    /**
     * Отправляет стадию, остаток тиков и счётчик из данных игрока (обратная
     * совместимость точек, где таймер/счётчик не менялись на месте вызова).
     */
    public static void sendStage(ServerPlayer player, int stage) {
        InfectionData data = InfectionData.get(player);
        send(player, stage, data.getStageTicksLeft(), data.getNetherTicks());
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
                    InfectionSymptomsHandler.clientNetherTicks = Math.max(0, payload.netherTicks());
                }).exceptionally(e -> {
                    Outbreak.LOGGER.error("[InfectionSync] Error processing packet on client", e);
                    return null;
                })
            );
        }
    }
}