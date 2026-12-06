package com.skadiproject.outbreak;

import java.util.List;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.client.Minecraft;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;

/**
 * Замер FPS клиента (S19.1): команда {@code /outbreak perf measure <секунды>}
 * считает минимум, среднее и максимум кадров и печатает результат в чат.
 *
 * <p>Зачем своя команда, а не F3: человек должен прогнать один и тот же
 * сценарий дважды — с {@code customModels=true} и {@code false} — и получить
 * числа, которые можно записать в «Измерения производительности». F3 даёт
 * мгновенное значение, а нужен диапазон за фиксированное окно.
 *
 * <p>Дополнительно {@code /outbreak perf models on|off} переключает вид
 * на лету, чтобы сценарий совпадал по всем прочим условиям.
 */
@EventBusSubscriber(modid = Outbreak.MODID, value = Dist.CLIENT)
public final class ClientPerfHandler {

    private ClientPerfHandler() {
    }

    /** Окно замера (тиков); 0 — замер не идёт. */
    private static int ticksLeft;
    private static int seconds;
    private static int frames;
    private static int minFps = Integer.MAX_VALUE;
    private static int maxFps;
    private static int zombieCount;
    private static boolean modelsAtStart;
    /** Средний FPS прошлых замеров: сначала модели вкл, потом выкл. */
    private static int lastAvgModelsOn = -1;
    private static int lastAvgModelsOff = -1;

    @SubscribeEvent
    public static void onRegisterCommands(RegisterClientCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("outbreak")
                .then(Commands.literal("perf")
                        .then(Commands.literal("measure")
                                .then(Commands.argument("seconds", IntegerArgumentType.integer(1, 120))
                                        .executes(ctx -> start(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(Commands.literal("models")
                                .then(Commands.literal("on").executes(ctx -> setModels(ctx.getSource(), true)))
                                .then(Commands.literal("off").executes(ctx -> setModels(ctx.getSource(), false))))));
    }

    private static int setModels(CommandSourceStack source, boolean on) {
        if (!ClientConfig.SPEC.isLoaded()) {
            source.sendFailure(Component.literal("§cКлиентский конфиг ещё не загружен"));
            return 0;
        }
        ClientConfig.CUSTOM_MODELS.set(on);
        ClientConfig.SPEC.save();
        source.sendSuccess(() -> Component.literal(
                "§aСобственные модели: " + (on ? "включены" : "§eВЫКЛЮЧЕНЫ (вид 1.0)")), false);
        return 1;
    }

    private static int start(CommandSourceStack source, int secs) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) {
            source.sendFailure(Component.literal("§cНужно быть в мире"));
            return 0;
        }
        AABB box = mc.player.getBoundingBox().inflate(64.0);
        List<InfectedZombie> nearby = mc.level.getEntitiesOfClass(InfectedZombie.class, box);
        zombieCount = nearby.size();
        modelsAtStart = !ClientConfig.SPEC.isLoaded() || ClientConfig.CUSTOM_MODELS.get();
        seconds = secs;
        ticksLeft = secs * 20;
        frames = 0;
        minFps = Integer.MAX_VALUE;
        maxFps = 0;
        source.sendSuccess(() -> Component.literal("§eЗамер FPS: " + secs + " с, зомби рядом: "
                + zombieCount + ", собственные модели: " + (modelsAtStart ? "вкл" : "выкл")
                + ". Не двигайтесь и не открывайте инвентарь."), false);
        return 1;
    }

    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        if (ticksLeft <= 0) {
            return;
        }
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            ticksLeft = 0;
            return;
        }
        int fps = mc.getFps();
        minFps = Math.min(minFps, fps);
        maxFps = Math.max(maxFps, fps);
        frames += fps;
        ticksLeft--;
        if (ticksLeft > 0) {
            return;
        }
        int ticks = seconds * 20;
        int avg = frames / Math.max(1, ticks);
        int min = minFps == Integer.MAX_VALUE ? 0 : minFps;
        String mode = modelsAtStart ? "customModels=true" : "customModels=false";
        String line = String.format(
                "§aFPS (%s, %d с, зомби %d): мин %d, средн %d, макс %d",
                mode, seconds, zombieCount, min, avg, maxFps);
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal(line));
        }
        Outbreak.LOGGER.info("FPS замер: {} | мин {}, средн {}, макс {}",
                mode, min, avg, maxFps);

        // Сравнение с порогом, когда есть оба замера: сначала модели вкл,
        // потом выкл — иначе просим второй замер.
        String verdict = "";
        if (modelsAtStart) {
            lastAvgModelsOn = avg;
            verdict = "§eТеперь выключите модели и повторите: "
                    + "§f/outbreak perf models off§e, затем §f/outbreak perf measure " + seconds;
        } else if (lastAvgModelsOn > 0) {
            lastAvgModelsOff = avg;
            int drop = Math.max(0, (lastAvgModelsOn - lastAvgModelsOff) * 100
                    / Math.max(1, lastAvgModelsOn));
            int limit = ClientConfig.SPEC.isLoaded()
                    ? ClientConfig.MAX_FPS_DROP_PERCENT.get() : 15;
            verdict = drop <= limit
                    ? String.format("§aПотеря FPS %d%% при пороге %d%% — в пределах бюджета", drop, limit)
                    : String.format("§cПотеря FPS %d%% при пороге %d%% — СВЕРХ бюджета", drop, limit);
        }
        if (!verdict.isEmpty() && mc.player != null) {
            mc.player.sendSystemMessage(Component.literal(verdict));
        }
    }

    /** Идёт ли замер (для тестов и других подписчиков). */
    public static boolean measuring() {
        return ticksLeft > 0;
    }
}
