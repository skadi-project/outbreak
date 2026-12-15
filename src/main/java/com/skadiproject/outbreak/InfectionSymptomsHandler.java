package com.skadiproject.outbreak;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

/**
 * S4.6: симптомы заражения на клиенте.
 *
 * <ul>
 *   <li>сердцебиение — звук сердца Вардена, чаще и громче с каждой стадией;</li>
 *   <li>стадии 1–2 — лёгкое пульсирующее затемнение экрана;</li>
 *   <li>стадия 3 — красное пульсирующее затемнение;</li>
 *   <li>значок стадии в HUD под индикатором волны.</li>
 * </ul>
 *
 * <p>Стадия приходит с сервера пакетом {@link InfectionSyncPacket}
 * (сервер — источник истины), на клиенте только отображение.
 * Видимой разницы между стадиями добиваемся частотой/громкостью звука,
 * силой затемнения и цветом (серый → тёмный → красный).
 */
@EventBusSubscriber(modid = Outbreak.MODID, value = Dist.CLIENT)
public class InfectionSymptomsHandler {

    /** Стадия заражения локального игрока (синхронизируется сервером). */
    public static int clientStage;

    /** S63.1: остаток времени текущей стадии в тиках (сервер → клиент). */
    public static int clientStageTicksLeft;

    /** Тик клиента, когда в последний раз играл звук сердцебиения. */
    private static long lastHeartbeatTick;

    // Интервалы сердцебиения по стадиям (в тиках клиента) и громкость
    private static final int[] HEARTBEAT_INTERVALS = {0, 45, 28, 15};
    private static final float[] HEARTBEAT_VOLUMES = {0.0F, 0.45F, 0.7F, 1.0F};
    private static final float[] HEARTBEAT_PITCHES = {1.0F, 0.9F, 1.0F, 1.15F};

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.isPaused()) {
            return;
        }
        int stage = clientStage;
        if (stage <= 0 || !ClientConfig.HEARTBEAT_ENABLED.get()) {
            return;
        }
        long tick = mc.level.getGameTime();
        if (tick - lastHeartbeatTick >= HEARTBEAT_INTERVALS[stage]) {
            lastHeartbeatTick = tick;
            // S11.1: событие мода outbreak:heartbeat (звучание задаёт sounds.json)
            mc.getSoundManager().play(SimpleSoundInstance.forUI(
                    OutbreakSounds.HEARTBEAT.value(), HEARTBEAT_PITCHES[stage], HEARTBEAT_VOLUMES[stage]));
        }
    }

    @SubscribeEvent
    public static void onRenderGuiPost(RenderGuiEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.level == null) {
            return;
        }
        int stage = clientStage;
        if (stage <= 0) {
            return;
        }

        GuiGraphics gui = event.getGuiGraphics();
        int width = gui.guiWidth();
        int height = gui.guiHeight();
        // Пульсация: период ~2 секунды, привязана к игровому времени
        float pulse = 0.5F + 0.5F * Mth.sin((mc.level.getGameTime() % 24000) * 0.1F);

        if (ClientConfig.SCREEN_EFFECTS_ENABLED.get()) {
            int alpha;
            switch (stage) {
                case 1 -> alpha = (int) Mth.lerp(pulse, 12, 26);
                case 2 -> alpha = (int) Mth.lerp(pulse, 30, 60);
                default -> alpha = (int) Mth.lerp(pulse, 70, 110); // стадия 3
            }
            int color = stage >= 3
                    ? (alpha << 24) | 0x9E1414 // красное затемнение
                    : (alpha << 24);           // тёмное затемнение (чёрный)
            gui.fill(0, 0, width, height, color);
        }

        renderStageBadge(gui, mc, stage);
        renderInfectionTimer(gui, mc);
    }

    /**
     * S63.1: индикатор заражения в Нижнем мире — таймер до перехода стадии
     * (секунды). Показывается только при идущем заражении и (по умолчанию)
     * только в {@code minecraft:the_nether}; значение берётся из
     * {@link #clientStageTicksLeft}, приходящего с сервера.
     */
    private static void renderInfectionTimer(GuiGraphics gui, Minecraft mc) {
        if (!ClientConfig.INFECTION_TIMER_ENABLED.get()) {
            return;
        }
        if (ClientConfig.INFECTION_TIMER_NETHER_ONLY.get()
                && mc.level != null
                && mc.level.dimension() != net.minecraft.world.level.Level.NETHER) {
            return;
        }
        if (clientStage <= 0) {
            return;
        }
        int posX = Mth.clamp(ClientConfig.HUD_X.get(), 0, gui.guiWidth() - 16);
        int posY = Mth.clamp(ClientConfig.HUD_Y.get() + 24, 0, gui.guiHeight() - 24);

        int secondsLeft = Math.max(0, (clientStageTicksLeft + 19) / 20);
        String label = net.minecraft.network.chat.Component.translatable("hud.outbreak.infection_timer", secondsLeft).getString();
        int color = 0xFFFF4040;

        gui.pose().pushPose();
        gui.pose().translate(posX, posY, 0);
        gui.pose().scale(ClientConfig.HUD_SCALE.get().floatValue(), ClientConfig.HUD_SCALE.get().floatValue(), 1.0F);
        int textWidth = mc.font.width(label);
        gui.fill(-2, -2, textWidth + 2, 10, 0x80000000);
        gui.drawString(mc.font, label, 0, 0, color, true);
        gui.pose().popPose();
    }

    /**
     * Значок стадии в HUD: под индикатором волны, цвет по стадии.
     */
    private static void renderStageBadge(GuiGraphics gui, Minecraft mc, int stage) {
        if (!ClientConfig.SYMPTOMS_BADGE_ENABLED.get()) {
            return;
        }
        int posX = Mth.clamp(ClientConfig.HUD_X.get(), 0, gui.guiWidth() - 16);
        int posY = Mth.clamp(ClientConfig.HUD_Y.get() + 12, 0, gui.guiHeight() - 24);

        String label = "♥ " + net.minecraft.network.chat.Component.translatable(
                "hud.outbreak.infection_stage", stage).getString();
        int color = switch (stage) {
            case 1 -> 0xFFE0C060; // тускло-жёлтый
            case 2 -> 0xFFFF9040; // оранжевый
            default -> 0xFFFF4040; // красный
        };

        gui.pose().pushPose();
        gui.pose().translate(posX, posY, 0);
        gui.pose().scale(ClientConfig.HUD_SCALE.get().floatValue(), ClientConfig.HUD_SCALE.get().floatValue(), 1.0F);
        int textWidth = mc.font.width(label);
        gui.fill(-2, -2, textWidth + 2, 10, 0x80000000);
        gui.drawString(mc.font, label, 0, 0, color, true);
        gui.pose().popPose();
    }
}
