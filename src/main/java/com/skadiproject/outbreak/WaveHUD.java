package com.skadiproject.outbreak;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.level.Level;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * Renders the wave HUD on the client side.
 */
@EventBusSubscriber(modid = Outbreak.MODID, value = Dist.CLIENT)
public class WaveHUD {

    @SubscribeEvent
    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) {
            return;
        }
        // Индикатор волны — только для Верхнего мира
        if (mc.level.dimension() != Level.OVERWORLD) {
            return;
        }
        // При открытом экране отладки (F3) HUD не рисуем поверх него
        if (mc.getDebugOverlay().showDebugScreen()) {
            return;
        }

        GuiGraphics guiGraphics = event.getGuiGraphics();
        WaveState waveState = WaveHUDPacketHandler.getCurrentState();
        WaveHUDRenderer.render(guiGraphics, waveState);
    }
}
