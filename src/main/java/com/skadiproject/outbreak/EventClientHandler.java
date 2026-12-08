package com.skadiproject.outbreak;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.FogRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

/**
 * S9.3/S9.4/S9.5: клиентские визуальные эффекты событий.
 *
 * <p>Кровавая луна — красный оттенок тумана/неба ({@code ComputeFogColor}
 * работает и на цвет неба в сумерках, и на дымку), тревожный звук при
 * наступлении ночи события. Голубая луна — синий оттенок. Туман —
 * сокращение дальности прорисовки ({@code RenderFog}).
 *
 * <p>Данные приходят пакетом {@link EventSyncPacket} (сервер → клиент).
 */
@EventBusSubscriber(modid = Outbreak.MODID, value = Dist.CLIENT)
public final class EventClientHandler {

    private EventClientHandler() {
    }

    /** Ночь, на которую уже прозвучал сигнал кровавой луны. */
    private static long lastBloodNight = -1;

    // ------------------------------------------------------------------
    // Цвет тумана/неба
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void onComputeFogColor(ViewportEvent.ComputeFogColor event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return;
        }
        if (EventClientState.bloodMoon) {
            // Красный оттенок: сильнее ночью, мягче днём
            float strength = nightStrength(mc);
            event.setRed(Mth.lerp(strength * 0.55F, event.getRed(), 0.85F));
            event.setGreen(Mth.lerp(strength * 0.45F, event.getGreen(), 0.18F));
            event.setBlue(Mth.lerp(strength * 0.45F, event.getBlue(), 0.12F));
        } else if (EventClientState.blueMoon) {
            float strength = nightStrength(mc);
            event.setRed(Mth.lerp(strength * 0.45F, event.getRed(), 0.15F));
            event.setGreen(Mth.lerp(strength * 0.40F, event.getGreen(), 0.35F));
            event.setBlue(Mth.lerp(strength * 0.55F, event.getBlue(), 0.95F));
        }
    }

    /**
     * Сила оттенка: 1.0 ночью, ~0.35 днём (кровавая/голубая луна видна
     * и днём, но слабее — событие длится сутки).
     */
    private static float nightStrength(Minecraft mc) {
        if (mc.level == null) return 0.5F;
        long time = mc.level.getDayTime() % 24000L;
        boolean night = time >= 13000L && time < 22500L;
        return night ? 1.0F : 0.35F;
    }

    // ------------------------------------------------------------------
    // Туман (S9.5 заранее: сокращение дальности прорисовки)
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void onRenderFog(ViewportEvent.RenderFog event) {
        if (!EventClientState.fog) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return;
        }
        // Сжимаем видимую дистанцию и отменяем событие — ванильные значения
        // применяются только если событие НЕ отменено (ICancellableEvent)
        event.setNearPlaneDistance(event.getNearPlaneDistance() * 0.6F);
        event.setFarPlaneDistance(event.getFarPlaneDistance() * 0.35F);
        event.setCanceled(true);
    }

    // ------------------------------------------------------------------
    // Звук начала ночи кровавой луны
    // ------------------------------------------------------------------

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || mc.level == null) return;
        if (!EventClientState.bloodMoon) return;
        long time = mc.level.getDayTime() % 24000L;
        boolean nightStart = time >= 13000L && time < 13050L;
        if (!nightStart) return;
        long nightKey = mc.level.getDayTime() / 24000L;
        if (lastBloodNight == nightKey) return;
        lastBloodNight = nightKey;
        player.playNotifySound(SoundEvents.BELL_BLOCK, SoundSource.HOSTILE, 1.0F, 0.6F);
    }

    /** Сброс (для смены мира на клиенте). */
    public static void resetClient() {
        lastBloodNight = -1;
    }

    /**
     * S28.2: выход клиента из мира и вход в новый. Клиент живёт в том же
     * процессе, что и встроенный сервер, поэтому статическое состояние
     * прошлого мира остаётся, пока его не сбросить ({@code PLAN.md} 3.2).
     */
    @SubscribeEvent
    public static void onLoggingOut(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingOut event) {
        EventClientState.clear();
        resetClient();
    }

    @SubscribeEvent
    public static void onLoggingIn(net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent.LoggingIn event) {
        // Новый мир не наследует события прошлого: данные придут пакетом
        // EventSyncPacket, а до него небо должно быть обычным
        EventClientState.clear();
        resetClient();
    }
}
