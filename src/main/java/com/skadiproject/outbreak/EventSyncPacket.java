package com.skadiproject.outbreak;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * S9.3/S9.4/S9.5: синхронизация активных событий с клиентом (сервер → клиент).
 * Клиент использует флаги для визуальных эффектов: красный оттенок неба
 * (кровавая луна), синий (голубая луна), туман.
 */
public record EventSyncPacket(boolean bloodMoon, boolean blueMoon, boolean fog)
        implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "event_sync");

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    public static final StreamCodec<FriendlyByteBuf, EventSyncPacket> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.BOOL,
        EventSyncPacket::bloodMoon,
        ByteBufCodecs.BOOL,
        EventSyncPacket::blueMoon,
        ByteBufCodecs.BOOL,
        EventSyncPacket::fog,
        EventSyncPacket::new
    );

    public static final CustomPacketPayload.Type<EventSyncPacket> TYPE = new CustomPacketPayload.Type<>(ID);

    /**
     * Собрать пакет из EventState Верхнего мира.
     */
    public static EventSyncPacket current(ServerLevel overworld) {
        EventState events = EventState.get(overworld);
        return new EventSyncPacket(
                events.isActive(EventState.BLOOD_MOON),
                events.isActive(EventState.BLUE_MOON),
                events.isActive(EventState.FOG));
    }

    /**
     * Отправить пакет всем игрокам измерения, которому принадлежат события
     * (S28.2: не всем игрокам сервера — эффект рисуется только в Верхнем).
     */
    public static void sendToAll(ServerLevel overworld) {
        PacketDistributor.sendToPlayersInDimension(overworld, current(overworld));
    }

    /**
     * Отправить пакет одному игроку.
     */
    public static void sendToPlayer(ServerPlayer player, ServerLevel overworld) {
        var state = player.serverLevel() == overworld
                ? current(overworld) : new EventSyncPacket(false, false, false);
        PacketDistributor.sendToPlayer(player, state);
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
                    EventClientState.bloodMoon = payload.bloodMoon();
                    EventClientState.blueMoon = payload.blueMoon();
                    EventClientState.fog = payload.fog();
                    EventClientState.received = true;
                }).exceptionally(e -> {
                    Outbreak.LOGGER.error("[EventSync] Error processing packet on client", e);
                    return null;
                })
            );
        }
    }
}
