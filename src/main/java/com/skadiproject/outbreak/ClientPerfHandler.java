package com.skadiproject.outbreak;

import com.mojang.brigadier.arguments.IntegerArgumentType;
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
 * считает кадры за окно и печатает результат в чат.
 *
 * <p>Зачем своя команда, а не F3: человек должен прогнать один и тот же
 * сценарий дважды — с {@code customModels=true} и {@code false} — и получить
 * числа, которые можно записать в «Измерения производительности». F3 даёт
 * мгновенное значение, а нужен диапазон за фиксированное окно.
 *
 * <p>Считаем <b>время кадра</b> ({@link Minecraft#getFrameTimeNs()}), а не
 * {@code getFps()}: целые FPS округляются, и на большой частоте разница в
 * 2-3% теряется. Вдобавок {@code getFps()} обновляется раз в секунду и
 * никогда не превышает лимит кадров.
 *
 * <p>Если оба замера упёрлись в лимит FPS (VSync или «Макс. FPS»), сравнение
 * ничего не измеряет — команда прямо об этом говорит и просит снять лимит.
 * Дополнительно {@code /outbreak perf models on|off} переключает вид на лету,
 * чтобы сценарий совпадал по всем прочим условиям.
 */
@EventBusSubscriber(modid = Outbreak.MODID, value = Dist.CLIENT)
public final class ClientPerfHandler {

    private ClientPerfHandler() {
    }

    /** Значение «без ограничения» в окне Minecraft. */
    private static final int UNLIMITED = 260;

    /** Окно замера (тиков); 0 — замер не идёт. */
    private static int ticksLeft;
    private static int seconds;
    /** Сумма и число замеров времени кадра (наносекунды). */
    private static long frameTimeSumNs;
    private static int frameSamples;
    private static long frameTimeMaxNs;
    private static int zombieCount;
    private static boolean modelsAtStart;
    /** Лимит кадров на момент запуска (0 — без ограничения). */
    private static int framerateLimitAtStart;
    /** Результаты двух замеров: наносекунды на кадр (0 — не было). */
    private static long lastNsModelsOn;
    private static long lastNsModelsOff;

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
        zombieCount = mc.level.getEntitiesOfClass(InfectedZombie.class, box).size();
        modelsAtStart = !ClientConfig.SPEC.isLoaded() || ClientConfig.CUSTOM_MODELS.get();
        framerateLimitAtStart = mc.getWindow().getFramerateLimit();
        if (framerateLimitAtStart >= UNLIMITED) {
            framerateLimitAtStart = 0;
        }
        seconds = secs;
        ticksLeft = secs * 20;
        frameTimeSumNs = 0;
        frameSamples = 0;
        frameTimeMaxNs = 0;
        String cap = framerateLimitAtStart > 0
                ? "§cВНИМАНИЕ: лимит FPS " + framerateLimitAtStart + " — замер упрётся в потолок. "
                  + "Снимите ограничение (Настройки → Графика → Макс. FPS: без ограничений, VSync выкл)."
                : "§7Лимит FPS снят — замер честный.";
        source.sendSuccess(() -> Component.literal("§eЗамер " + secs + " с, зомби рядом: "
                + zombieCount + ", собственные модели: " + (modelsAtStart ? "вкл" : "выкл")
                + ". Не двигайтесь и не открывайте инвентарь. " + cap), false);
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
        // Время кадра точнее целых FPS: 4.2 мс и 4.0 мс дают 238 и 250 FPS,
        // а getFps() вернёт одинаковое округлённое значение.
        long ns = mc.getFrameTimeNs();
        if (ns > 0) {
            frameTimeSumNs += ns;
            frameSamples++;
            frameTimeMaxNs = Math.max(frameTimeMaxNs, ns);
        }
        ticksLeft--;
        if (ticksLeft > 0) {
            return;
        }
        finish(mc);
    }

    private static void finish(Minecraft mc) {
        long avgNs = frameSamples == 0 ? 0 : frameTimeSumNs / frameSamples;
        int avgFps = avgNs <= 0 ? 0 : (int) Math.round(1_000_000_000.0 / avgNs);
        int minFps = frameTimeMaxNs <= 0 ? 0
                : (int) Math.round(1_000_000_000.0 / frameTimeMaxNs);
        double avgMs = avgNs / 1_000_000.0;
        String mode = modelsAtStart ? "customModels=true" : "customModels=false";

        String line = String.format(
                "§aFPS (%s, %d с, зомби %d): мин %d, средн %d, кадр %.2f мс (замеров %d)",
                mode, seconds, zombieCount, minFps, avgFps, avgMs, frameSamples);
        String capNote = framerateLimitAtStart > 0
                ? " §c(лимит " + framerateLimitAtStart + " FPS — числа недостоверны)"
                : "";
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal(line + capNote));
        }
        Outbreak.LOGGER.info("FPS замер: {} | мин {}, средн {}, кадр {} мс, лимит {}",
                mode, minFps, avgFps, String.format("%.2f", avgMs),
                framerateLimitAtStart > 0 ? framerateLimitAtStart : "нет");

        if (modelsAtStart) {
            lastNsModelsOn = avgNs;
            String next = framerateLimitAtStart > 0
                    ? "§cСначала снимите лимит FPS, иначе сравнение бессмысленно."
                    : "§eТеперь: §f/outbreak perf models off§e, затем §f/outbreak perf measure " + seconds;
            if (mc.player != null) {
                mc.player.sendSystemMessage(Component.literal(next));
            }
            return;
        }

        lastNsModelsOff = avgNs;
        if (lastNsModelsOn <= 0) {
            if (mc.player != null) {
                mc.player.sendSystemMessage(Component.literal(
                        "§eНет первого замера с моделями — начните с §f/outbreak perf models on"));
            }
            return;
        }
        String verdict = verdictText(lastNsModelsOn, lastNsModelsOff, framerateLimitAtStart > 0);
        if (mc.player != null) {
            mc.player.sendSystemMessage(Component.literal(verdict));
        }
        Outbreak.LOGGER.info("FPS вердикт: {}", verdict.replaceAll("§.", ""));
    }

    /** Текст вердикта для чата, с цветом по категории. */
    static String verdictText(long nsOn, long nsOff, boolean capped) {
        int limit = ClientConfig.SPEC.isLoaded()
                ? ClientConfig.MAX_FPS_DROP_PERCENT.get() : 15;
        PerfVerdict.Verdict v = PerfVerdict.evaluate(nsOn, nsOff, capped, limit);
        String color = switch (v.kind()) {
            case WITHIN, IDENTICAL, FASTER -> "§a";
            case OVER -> "§c";
            case CAPPED -> "§c";
            case NO_DATA -> "§e";
        };
        return color + v.message();
    }

    /** Идёт ли замер (для тестов и других подписчиков). */
    public static boolean measuring() {
        return ticksLeft > 0;
    }
}
