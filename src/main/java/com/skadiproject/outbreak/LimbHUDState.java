package com.skadiproject.outbreak;

import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.EventBusSubscriber;

/**
 * 1.4.0 (S47.1): клиентское состояние частей локального игрока.
 *
 * <p>Копия данных сервера, обновляется пакетом {@link LimbSyncPacket}
 * (сервер — источник истины). Читается рендером HUD (S47.2). Вспышка
 * при уроне: пакет с уменьшенной прочностью включает подсветку поля
 * на 10 тиков.
 *
 * <p>Аналог {@code InfectionSymptomsHandler.clientStage} для частей.
 * Класс загружается только на клиенте ({@code Dist.CLIENT}), сервер его
 * не трогает; {@code accept} вызывается из обработчика пакета.
 */
@EventBusSubscriber(modid = Outbreak.MODID, value = Dist.CLIENT)
public final class LimbHUDState {

    /** Прочности частей локального игрока (порядок Limb.values()). */
    private static int[] hp = new int[Limb.COUNT];
    /** Максимумы (могут меняться с конфигом — шлём с каждым пакетом). */
    private static int[] maxHp = new int[Limb.COUNT];
    /** Кровотечение торса (мигание поля в HUD). */
    private static boolean bleeding;
    /** Данные получены хотя бы раз (до входа HUD не рисуем). */
    private static boolean received;
    /** Игровой тик последнего урона по каждой части (вспышка). */
    private static final long[] lastDamageTick = new long[Limb.COUNT];

    private LimbHUDState() {
    }

    /** Обновление из пакета (вызывается обработчиком на клиенте). */
    public static void accept(int[] newHp, int[] newMaxHp, boolean newBleeding) {
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level != null ? mc.level.getGameTime() : 0L;
        for (int i = 0; i < Limb.COUNT; i++) {
            if (received && newHp[i] < hp[i]) {
                lastDamageTick[i] = now;
            }
        }
        hp = newHp.clone();
        maxHp = newMaxHp.clone();
        bleeding = newBleeding;
        received = true;
    }

    /** Были ли данные (HUD рисуем только после первого пакета). */
    public static boolean isReceived() {
        return received;
    }

    /** Прочность части для HUD. */
    public static int hp(Limb limb) {
        return hp[limb.ordinal()];
    }

    /** Максимум части для HUD. */
    public static int maxHp(Limb limb) {
        return maxHp[limb.ordinal()];
    }

    /** Кровотечение (мигание торса). */
    public static boolean isBleeding() {
        return bleeding;
    }

    /** Вспышка урона активна (10 тиков после уменьшения прочности). */
    public static boolean isFlashing(Limb limb) {
        Minecraft mc = Minecraft.getInstance();
        long now = mc.level != null ? mc.level.getGameTime() : 0L;
        return now - lastDamageTick[limb.ordinal()] <= 10L;
    }
}
