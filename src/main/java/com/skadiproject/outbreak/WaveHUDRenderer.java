package com.skadiproject.outbreak;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

/**
 * Renders the wave HUD on the screen.
 * Текст: «Волна N · Сутки D · до следующей: X суток».
 * В Безумии вместо номера показывается «Безумие».
 * Положение, масштаб и видимость настраиваются клиентским конфигом.
 */
public class WaveHUDRenderer {

    private static final int BG_COLOR = 0x80000000; // semi-transparent black
    private static final int MADNESS_COLOR = 0xFF5555;

    public static void render(GuiGraphics guiGraphics, WaveState waveState) {
        if (!ClientConfig.HUD_ENABLED.get()) {
            return;
        }
        if (!WaveHUDPacketHandler.received) {
            return; // данные ещё не пришли с сервера
        }

        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            return;
        }

        int wave = waveState.getWave();
        int day = waveState.getDay();
        int timeToNextWave = waveState.getTimeToNextWave();
        boolean madness = waveState.isMadness();

        Component hudText = Component.empty()
                .append(Component.translatable(
                        madness ? "hud.outbreak.wave_madness" : "hud.outbreak.wave",
                        wave, day, timeToNextWave))
                .withStyle(style -> madness
                        ? style.withColor(MADNESS_COLOR)
                        : style.withColor(0xFFFFFF));

        if (ClientConfig.HUD_SHOW_CAP.get()) {
            // S30.3: 0 означает «без лимита», в HUD показываем ∞
            String capText = WaveHUDPacketHandler.clientMaxZombies <= 0
                    ? "∞"
                    : String.valueOf(WaveHUDPacketHandler.clientMaxZombies);
            hudText = hudText.copy().append(Component.literal("  |  "))
                    .append(Component.translatable("hud.outbreak.cap", capText));
        }

        int posX = Mth.clamp(ClientConfig.HUD_X.get(), 0, mc.getWindow().getGuiScaledWidth() - 16);
        int posY = Mth.clamp(ClientConfig.HUD_Y.get(), 0, mc.getWindow().getGuiScaledHeight() - 16);

        float scale = ClientConfig.HUD_SCALE.get().floatValue();

        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(posX, posY, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);

        int textWidth = mc.font.width(hudText);
        // Фон под текстом
        guiGraphics.fill(-2, -2, textWidth + 2, 10, BG_COLOR);
        guiGraphics.drawString(mc.font, hudText, 0, 0, 0xFFFFFF, true);

        guiGraphics.pose().popPose();
    }
}
