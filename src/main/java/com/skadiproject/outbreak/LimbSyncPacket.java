package com.skadiproject.outbreak;

import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.network.FriendlyByteBuf;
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
 * 1.4.0 (S47.1): синхронизация состояния частей тела игрока с его клиентом
 * (сервер → клиент) для HUD-силуэта.
 *
 * <p>Отправляется **только при изменении** прочности любой части или флага
 * кровотечения (правило 7 AGENT_PLAN: без спама пакетами). Сервер хранит
 * снапшот последнего отправленного значения per-игрок (слабая карта —
 * не переживает перезапуск, при входе игрока пакет уходит принудительно).
 *
 * <p>Порядок прочностей — канонический {@link Limb#values()} (как в
 * {@code LimbData}).
 */
public record LimbSyncPacket(int[] hp, int[] maxHp, boolean bleeding) implements CustomPacketPayload {

    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "limb_sync");

    // Record с массивами: канонический equals сравнивает ссылки — переопределяем
    // содержательно (нужно фильтру «отправлять только при изменении»)
    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof LimbSyncPacket other)) {
            return false;
        }
        return bleeding == other.bleeding
                && java.util.Arrays.equals(hp, other.hp)
                && java.util.Arrays.equals(maxHp, other.maxHp);
    }

    @Override
    public int hashCode() {
        int result = java.util.Arrays.hashCode(hp);
        result = 31 * result + java.util.Arrays.hashCode(maxHp);
        return 31 * result + Boolean.hashCode(bleeding);
    }

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    /** Ручной кодек: composite ограничен числом полей, массивы пишем сами. */
    public static final StreamCodec<FriendlyByteBuf, LimbSyncPacket> STREAM_CODEC =
            new StreamCodec<>() {
                @Override
                public LimbSyncPacket decode(FriendlyByteBuf buf) {
                    int[] hp = new int[Limb.COUNT];
                    int[] maxHp = new int[Limb.COUNT];
                    for (int i = 0; i < Limb.COUNT; i++) {
                        hp[i] = buf.readVarInt();
                        maxHp[i] = buf.readVarInt();
                    }
                    boolean bleeding = buf.readBoolean();
                    return new LimbSyncPacket(hp, maxHp, bleeding);
                }

                @Override
                public void encode(FriendlyByteBuf buf, LimbSyncPacket packet) {
                    for (int i = 0; i < Limb.COUNT; i++) {
                        buf.writeVarInt(packet.hp[i]);
                        buf.writeVarInt(packet.maxHp[i]);
                    }
                    buf.writeBoolean(packet.bleeding);
                }
            };

    public static final CustomPacketPayload.Type<LimbSyncPacket> TYPE = new CustomPacketPayload.Type<>(ID);

    /** Последний отправленный снапшот (сервер): для фильтра «без изменений». */
    private static final WeakHashMap<UUID, LimbSyncPacket> LAST_SENT = new WeakHashMap<>();

    /**
     * Отправляет состояние частей игрока, если оно изменилось с прошлого
     * раза. Вызывается из тик-обработчика после пересчёта и из точек
     * мгновенного изменения (смерть, лечение, команды).
     */
    public static void sendIfChanged(ServerPlayer player) {
        LimbData data = LimbData.get(player);
        LimbSyncPacket snapshot = snapshot(player, data);
        LimbSyncPacket last = LAST_SENT.get(player.getUUID());
        if (last != null && last.equals(snapshot)) {
            return;
        }
        LAST_SENT.put(player.getUUID(), snapshot);
        PacketDistributor.sendToPlayer(player, snapshot);
    }

    /** Принудительная отправка (вход игрока, сброс): без фильтра изменений. */
    public static void sendCurrent(ServerPlayer player) {
        LimbSyncPacket snapshot = snapshot(player, LimbData.get(player));
        LAST_SENT.put(player.getUUID(), snapshot);
        PacketDistributor.sendToPlayer(player, snapshot);
    }

    /** Сборка снапшота из данных игрока. */
    private static LimbSyncPacket snapshot(ServerPlayer player, LimbData data) {
        int[] hp = new int[Limb.COUNT];
        int[] maxHp = new int[Limb.COUNT];
        for (Limb limb : Limb.values()) {
            hp[limb.ordinal()] = data.hp(limb);
            maxHp[limb.ordinal()] = limb.maxHp();
        }
        return new LimbSyncPacket(hp, maxHp, data.isBleeding());
    }

    /** Серверные тесты: сброс кэша «последний отправленный». */
    public static void clearCacheForTests() {
        LAST_SENT.clear();
    }

    /** Серверные тесты: последний отправленный снапшот игрока (null — не было). */
    public static LimbSyncPacket lastSentForTests(UUID player) {
        return LAST_SENT.get(player);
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
                    LimbHUDState.accept(payload.hp(), payload.maxHp(), payload.bleeding());
                }).exceptionally(e -> {
                    Outbreak.LOGGER.error("[LimbSync] Error processing packet on client", e);
                    return null;
                })
            );
        }
    }
}
