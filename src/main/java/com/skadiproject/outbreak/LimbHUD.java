package com.skadiproject.outbreak;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * 1.4.0 (S47.2): HUD-силуэт состояния частей тела.
 *
 * <p>Шесть полей (голова, торс, руки, ноги) в сетке 3×4, цвет по доле
 * прочности: зелёный ≥ 50 %, жёлтый &lt; 50 %, красный &lt; 25 %, серый —
 * сломана. Кровотечение — мигание поля торса красным/тёмным. Вспышка
 * белой рамки при получении урона (10 тиков, {@code LimbHUDState}).
 *
 * <p>Данные — из {@link LimbHUDState} (копия сервера через
 * {@code LimbSyncPacket}); позиция/масштаб — клиентский конфиг
 * (S47.3, до его появления — константы по образцу WaveHUD).
 * Скрытие при F3 и {@code hideGui} — как у волны.
 */
@EventBusSubscriber(modid = Outbreak.MODID, value = Dist.CLIENT)
public class LimbHUD {

    /** Зелёный: ≥ 50 % (injuredThreshold). */
    private static final int COLOR_HEALTHY = 0xFF3FBF3F;
    /** Жёлтый: ранена (< 50 %). */
    private static final int COLOR_INJURED = 0xFFFFD139;
    /** Красный: тяжело ранена (< 25 %). */
    private static final int COLOR_CRITICAL = 0xFFE04747;
    /** Серый: сломана. */
    private static final int COLOR_BROKEN = 0xFF7A7A7A;
    /** Тёмная фаза мигания кровотечения (контраст к красному). */
    private static final int COLOR_BLEED_DARK = 0xFF3A3A3A;
    /** Фон вспышки урона. */
    private static final int COLOR_FLASH = 0xFFFFFFFF;
    /** Полупрозрачная подложка силуэта. */
    private static final int COLOR_BACKGROUND = 0x50000000;

    /** Размер «пикселя» сетки в GUI-единицах. */
    private static final int CELL = 3;
    /** Отступ между полями. */
    private static final int GAP = 1;
    /** Колонок в сетке (указание человека: 4). */
    private static final int COLUMNS = 4;
    /** Рядов в сетке (указание человека: 8). */
    private static final int ROWS = 8;

    @SubscribeEvent
    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        if (!ClientConfig.LIMB_HUD_ENABLED.get()) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null || mc.options.hideGui) {
            return;
        }
        // При открытом экране отладки (F3) HUD не рисуем поверх него
        if (mc.getDebugOverlay().showDebugScreen()) {
            return;
        }
        // Данные пришли с сервера (первый пакет — при входе)
        if (!LimbHUDState.isReceived()) {
            return;
        }

        GuiGraphics guiGraphics = event.getGuiGraphics();
        render(guiGraphics);
    }

    /** Рисование силуэта: вызывающий (S47.3) задаёт позицию из конфига. */
    static void render(GuiGraphics guiGraphics) {
        Minecraft mc = Minecraft.getInstance();
        int posX = Mth.clamp(ClientConfig.LIMB_HUD_X.get(), 0,
                mc.getWindow().getGuiScaledWidth() - WIDTH());
        int posY = Mth.clamp(ClientConfig.LIMB_HUD_Y.get(), 0,
                mc.getWindow().getGuiScaledHeight() - HEIGHT());

        float scale = ClientConfig.LIMB_HUD_SCALE.get().floatValue();
        guiGraphics.pose().pushPose();
        guiGraphics.pose().translate(posX, posY, 0);
        guiGraphics.pose().scale(scale, scale, 1.0F);

        // Подложка силуэта
        guiGraphics.fill(-GAP, -GAP, WIDTH() + GAP, HEIGHT() + GAP, COLOR_BACKGROUND);

        // Сетка 4×8 (геометрия по указанию человека, fix hud-silhouette-layout):
        //   ряды 0–1: голова 2×2 по центру (колонки 1–2)
        //   ряды 2–4: торс 2×3 по центру; руки 1×3 по бокам (колонки 0 и 3)
        //   ряды 5–7: ноги 1×3 под торсом (колонки 1 и 2)
        drawPart(guiGraphics, Limb.HEAD, 1, 0, 2, 2);
        drawPart(guiGraphics, Limb.ARM_LEFT, 0, 2, 1, 3);
        drawPart(guiGraphics, Limb.ARM_RIGHT, 3, 2, 1, 3);
        drawPart(guiGraphics, Limb.TORSO, 1, 2, 2, 3);
        drawPart(guiGraphics, Limb.LEG_LEFT, 1, 5, 1, 3);
        drawPart(guiGraphics, Limb.LEG_RIGHT, 2, 5, 1, 3);

        guiGraphics.pose().popPose();
    }

    /** Поле части: цвет по состоянию, мигание кровотечения, вспышка урона. */
    private static void drawPart(GuiGraphics guiGraphics, Limb limb, int column, int row,
            int widthCells, int heightCells) {
        int x = column * (CELL + GAP);
        int y = row * (CELL + GAP);
        int w = widthCells * CELL + (widthCells - 1) * GAP;
        int h = heightCells * CELL + (heightCells - 1) * GAP;

        int color = colorFor(limb);
        guiGraphics.fill(x, y, x + w, y + h, color);

        // Вспышка урона: белая рамка поверх поля
        if (LimbHUDState.isFlashing(limb)) {
            guiGraphics.renderOutline(x, y, w, h, COLOR_FLASH);
        }
    }

    /** Цвет части по доле прочности и спец-состояниям. */
    private static int colorFor(Limb limb) {
        // Кровотечение ПЕРВЫМ: оно возможно только при сломанном торсе (hp=0),
        // а проверка «сломан → серый» ниже перекрывала мигание (fix
        // torso-no-blink: ветка была недостижима, торс всегда был серым)
        if (limb == Limb.TORSO && LimbHUDState.isBleeding()) {
            Minecraft mc = Minecraft.getInstance();
            long time = mc.level != null ? mc.level.getGameTime() : 0L;
            return time % 20L < 10L ? COLOR_CRITICAL : COLOR_BLEED_DARK;
        }
        if (LimbHUDState.hp(limb) <= 0) {
            return COLOR_BROKEN;
        }
        int max = Math.max(1, LimbHUDState.maxHp(limb));
        double fraction = (double) LimbHUDState.hp(limb) / max;
        if (fraction < LimbData.CRITICAL_FRACTION) {
            return COLOR_CRITICAL;
        }
        if (fraction < Config.LIMB_INJURED_THRESHOLD.get()) {
            return COLOR_INJURED;
        }
        return COLOR_HEALTHY;
    }

    /** Ширина силуэта в GUI-единицах (4 колонки, без масштаба). */
    static int WIDTH() {
        return COLUMNS * CELL + (COLUMNS - 1) * GAP;
    }

    /** Высота силуэта (6 рядов). */
    static int HEIGHT() {
        return ROWS * CELL + (ROWS - 1) * GAP;
    }
}
