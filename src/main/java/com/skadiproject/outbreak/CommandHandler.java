package com.skadiproject.outbreak;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import org.slf4j.Logger;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import java.util.Arrays;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import com.skadiproject.outbreak.WaveSyncPacket;
import com.skadiproject.outbreak.ZombieSyncPacket;

/**
 * Обработчик команд для мода Outbreak.
 */
public class CommandHandler {

    private static final Logger LOGGER = Outbreak.LOGGER;

    /**
     * Регистрирует команды мода.
     */
    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        // Провайдер подсказок для номера волны (0-1000)
        var waveSuggestionProvider = (com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack>) (context, builder) -> {
            return SharedSuggestionProvider.suggest(Arrays.stream(waveRange(0, 1000)).mapToObj(String::valueOf), builder);
        };

        // Провайдер подсказок для номера дней (1-10000)
        var daySuggestionProvider = (com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack>) (context, builder) -> {
            return SharedSuggestionProvider.suggest(Arrays.stream(dayRange(1, 10000)).mapToObj(String::valueOf), builder);
        };

        // Проверяет подсказки для cap: без верхней границы, 0 = без лимита
        var capSuggestionProvider = (com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack>) (context, builder) -> {
            return SharedSuggestionProvider.suggest(Arrays.stream(capRange(0, 200)).mapToObj(String::valueOf), builder);
        };

        // Провайдер подсказок для madness (on/off, true/false)
        var madnessSuggestionProvider = (com.mojang.brigadier.suggestion.SuggestionProvider<CommandSourceStack>) (context, builder) -> {
            return SharedSuggestionProvider.suggest(Arrays.asList("on", "off", "true", "false"), builder);
        };

        // Команда: /outbreak wave <value>
        dispatcher.register(Commands.literal("outbreak")
            .requires(source -> source.hasPermission(2)) // Требует уровень оператора
            .then(Commands.literal("wave")
                .then(Commands.argument("value", IntegerArgumentType.integer(0))
                    .suggests(waveSuggestionProvider)
                    .executes(CommandHandler::setWave)
                )
                .then(Commands.literal("next")
                    .executes(CommandHandler::nextWave)
                )
            )
            .then(Commands.literal("day")
                .then(Commands.argument("value", IntegerArgumentType.integer(1))
                    .suggests(daySuggestionProvider)
                    .executes(CommandHandler::setDay)
                )
            )
            .then(Commands.literal("info")
                .executes(CommandHandler::info)
            )
            .then(Commands.literal("reload")
                .executes(CommandHandler::reload)
            )
            .then(Commands.literal("cap")
                .executes(CommandHandler::showCap)
                .then(Commands.argument("value", IntegerArgumentType.integer(0))
                    .suggests(capSuggestionProvider)
                    .executes(ctx -> setWorldCap(ctx, IntegerArgumentType.getInteger(ctx, "value")))
                )
                .then(Commands.literal("player")
                    .then(Commands.argument("value", IntegerArgumentType.integer(0))
                        .suggests(capSuggestionProvider)
                        .executes(CommandHandler::cap)
                    )
                )
            )
            .then(Commands.literal("madness")
                .then(Commands.argument("value", StringArgumentType.word())
                    .suggests(madnessSuggestionProvider)
                    .executes(CommandHandler::madness)
                )
            )
            // S4.8: заражение/излечение целевого игрока
            .then(Commands.literal("infect")
                .then(Commands.argument("player", EntityArgument.player())
                    .executes(ctx -> CommandHandler.infect(ctx, 1))
                    .then(Commands.argument("stage", IntegerArgumentType.integer(0, InfectionData.MAX_STAGE))
                        .executes(ctx -> CommandHandler.infect(ctx, IntegerArgumentType.getInteger(ctx, "stage")))
                    )
                )
            )
            .then(Commands.literal("cure")
                .then(Commands.argument("player", EntityArgument.player())
                    .executes(CommandHandler::cure)
                )
            )
            // 1.3.1 (S40.5): состояние иммунитета целей и снятие (д14)
            .then(Commands.literal("immunity")
                .then(Commands.argument("targets", EntityArgument.entities())
                    .executes(CommandHandler::immunity)
                )
                .then(Commands.literal("clear")
                    .then(Commands.argument("targets", EntityArgument.entities())
                        .executes(CommandHandler::immunityClear)
                    )
                )
            )
            // 1.4.0 (S44.4): прочность частей тела
            .then(Commands.literal("limbs")
                .then(Commands.argument("targets", EntityArgument.entities())
                    .executes(CommandHandler::limbs)
                )
                .then(Commands.literal("clear")
                    .then(Commands.argument("targets", EntityArgument.entities())
                        .executes(CommandHandler::limbsClear)
                    )
                )
                .then(Commands.literal("hurt")
                    .then(Commands.argument("part", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                java.util.Arrays.stream(Limb.values()).map(Limb::serialName).toList(),
                                builder))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000))
                            .executes(ctx -> limbsAdjust(ctx, false))
                            .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> limbsAdjust(ctx, false))
                            )
                        )
                    )
                )
                .then(Commands.literal("heal")
                    .then(Commands.argument("part", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                                java.util.Arrays.stream(Limb.values()).map(Limb::serialName).toList(),
                                builder))
                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 1000))
                            .executes(ctx -> limbsAdjust(ctx, true))
                            .then(Commands.argument("targets", EntityArgument.players())
                                .executes(ctx -> limbsAdjust(ctx, true))
                            )
                        )
                    )
                )
            )
            // S6.3: призыв зомби конкретного вида рядом с игроком
            .then(Commands.literal("summon")
                .then(Commands.argument("variant", StringArgumentType.word())
                    .suggests((context, builder) -> {
                        java.util.List<String> ids = new java.util.ArrayList<>(java.util.List.of(ZombieVariants.BASE_ID));
                        for (ZombieVariant variant : ZombieVariants.all()) {
                            ids.add(variant.id());
                        }
                        return SharedSuggestionProvider.suggest(ids, builder);
                    })
                    .executes(CommandHandler::summonVariant)
                )
            )
            // S14.6: стенд просмотра моделей
            .then(Commands.literal("gallery")
                .requires(source -> source.hasPermission(2))
                .then(Commands.literal("clear")
                    .executes(CommandHandler::galleryClear)
                )
                .then(Commands.argument("group", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                            java.util.Arrays.stream(ModelGallery.Group.values()).map(ModelGallery.Group::key).toList(),
                            builder))
                    .executes(CommandHandler::gallerySpawn)
                )
                .executes(ctx -> gallerySpawnGroup(ctx, ModelGallery.Group.ALL))
            )
            .then(Commands.literal("model")
                .requires(source -> source.hasPermission(2))
                .then(Commands.argument("id", StringArgumentType.word())
                    .suggests((context, builder) -> SharedSuggestionProvider.suggest(
                            ModelGallery.ids(ModelGallery.Group.ALL), builder))
                    .executes(ctx -> modelShow(ctx, 0))
                    .then(Commands.argument("round", IntegerArgumentType.integer(0, 5))
                        .executes(ctx -> modelShow(ctx,
                                IntegerArgumentType.getInteger(ctx, "round")))
                    )
                )
            )
            .then(Commands.literal("stress")
                .then(Commands.argument("count", IntegerArgumentType.integer(1, 300))
                    .executes(CommandHandler::stressZombies)
                )
            )
            // S9.1: ручное управление событиями
            .then(Commands.literal("event")
                .then(Commands.literal("start")
                    .then(Commands.argument("type", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(EventState.ALL_TYPES, builder))
                        .executes(CommandHandler::eventStart)
                    )
                )
                .then(Commands.literal("stop")
                    .executes(ctx -> CommandHandler.eventStop(ctx, null))
                    .then(Commands.argument("type", StringArgumentType.word())
                        .suggests((context, builder) -> SharedSuggestionProvider.suggest(EventState.ALL_TYPES, builder))
                        .executes(ctx -> CommandHandler.eventStop(ctx, StringArgumentType.getString(ctx, "type")))
                    )
                )
                .then(Commands.literal("list")
                    .executes(CommandHandler::eventList)
                )
            )
        );

        // S64.1: состояние своих конечностей и заражения без прав оператора.
        // Отдельный литерал (не под op-гейтом /outbreak, который требует
        // permission 2); цель всегда сам отправитель.
        dispatcher.register(Commands.literal("outbreakstate")
                .requires(source -> true)
                .executes(CommandHandler::showMyState));
    }

    /**
     * S64.1: /outbreakstate — состояние конечностей и заражения самого игрока,
     * без прав оператора (доступно обычному игроку и в одиночной игре).
     * Цель всегда отправитель; чужие данные не показывает и не принимает
     * аргумент цели. Ничего не меняет в мире и не запускает события.
     */
    private static int showMyState(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer self = source.getPlayer();
        if (self == null) {
            source.sendFailure(Component.literal("§cКоманда доступна игроку в мире (не консоли)."));
            return 0;
        }

        // Конечности — тот же формат, что /outbreak limbs, но только отправитель.
        LimbData limbs = LimbData.get(self);
        source.sendSuccess(() -> Component.literal("§e" + self.getName().getString()
                + (limbs.isBleeding() ? " §c(кровотечение!)" : "")), false);
        for (Limb limb : Limb.values()) {
            int hp = limbs.hp(limb);
            String color = limbs.isBroken(limb) ? "§c"
                    : limbs.isCriticallyInjured(limb) ? "§6"
                    : limbs.isInjured(limb) ? "§e" : "§a";
            String state = limbs.isBroken(limb) ? " СЛОМАНА"
                    : limbs.isCriticallyInjured(limb) ? " тяжело"
                    : limbs.isInjured(limb) ? " ранена" : "";
            source.sendSuccess(() -> Component.literal(color + "  " + limb.serialName()
                    + ": " + hp + "/" + limb.maxHp() + state), false);
        }

        // Заражение и таймер до перехода стадии / exposure в Нижнем мире.
        InfectionData inf = InfectionData.get(self);
        int stage = inf.getStage();
        if (stage > 0) {
            int secs = Math.max(0, (inf.getStageTicksLeft() + 19) / 20);
            source.sendSuccess(() -> Component.literal("§cЗаражение: стадия " + stage
                    + " · до перехода ~" + secs + " с"), false);
        } else {
            source.sendSuccess(() -> Component.literal("§aЗаражения нет (стадия 0)"), false);
        }
        int threshold = Config.NETHER_INFECTION_THRESHOLD_MINUTES.get() * 60 * 20;
        int exposureSecs = Math.max(0, (threshold - inf.getNetherTicks() + 19) / 20);
        source.sendSuccess(() -> Component.literal("§7Нижний мир: счётчик " + inf.getNetherTicks()
                + " т · exposure ~" + exposureSecs + " с до порога"), false);

        return 1;
    }

    /**
     * S28.2: события живут только в Верхнем мире ({@code PLAN.md} 3.3).
     * Возвращает {@code true}, если команда из этого измерения допустима.
     */
    private static boolean requireOverworldForEvents(ServerPlayer player) {
        if (player.serverLevel().dimension() == net.minecraft.world.level.Level.OVERWORLD) {
            return true;
        }
        player.sendSystemMessage(Component.literal(
                "§c[Outbreak] События действуют только в Верхнем мире."));
        return false;
    }

    /**
     * S9.1: /outbreak event start <тип> — запустить событие вручную.
     * Отказ, если событие уже активно или конфликтует с активным.
     */
    private static int eventStart(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String type = StringArgumentType.getString(context, "type");

        if (!EventState.ALL_TYPES.contains(type)) {
            player.sendSystemMessage(Component.literal(
                    "§cUnknown event type: " + type + ". Available: " + EventState.ALL_TYPES));
            return 0;
        }
        if (!requireOverworldForEvents(player)) {
            return 0;
        }
        EventState events = EventState.get(player.serverLevel());
        if (events.isActive(type)) {
            player.sendSystemMessage(Component.literal("§cEvent already active: " + type));
            return 0;
        }
        if (events.conflicts(type)) {
            player.sendSystemMessage(Component.literal(
                    "§cEvent " + type + " conflicts with an active event (" + events.activeTypes() + ")"));
            return 0;
        }
        if (events.start(player.serverLevel(), type)) {
            player.sendSystemMessage(Component.literal("§aEvent started: " + type));
            return 1;
        }
        player.sendSystemMessage(Component.literal("§cFailed to start event: " + type));
        return 0;
    }

    /**
     * S9.1: /outbreak event stop [тип] — остановить событие (или все).
     */
    private static int eventStop(CommandContext<CommandSourceStack> context, String type) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        if (!requireOverworldForEvents(player)) {
            return 0;
        }
        EventState events = EventState.get(player.serverLevel());

        if (type != null && !EventState.ALL_TYPES.contains(type)) {
            player.sendSystemMessage(Component.literal("§cUnknown event type: " + type));
            return 0;
        }
        boolean ok = events.stop(type);
        if (ok) {
            player.sendSystemMessage(Component.literal(
                    "§aEvent stopped: " + (type == null || type.isEmpty() ? "all" : type)));
            // S9.3: снять клиентские визуальные эффекты остановленных событий
            EventSyncPacket.sendToAll(player.serverLevel());
        } else {
            player.sendSystemMessage(Component.literal("§cNo active event" + (type != null ? ": " + type : "s")));
        }
        return ok ? 1 : 0;
    }

    /**
     * S9.1: /outbreak event list — список активных событий.
     */
    private static int eventList(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        EventState events = EventState.get(player.serverLevel());
        var active = events.activeTypes();
        player.sendSystemMessage(Component.literal("§eActive events: " + (active.isEmpty() ? "none" : active)));
        if (player.serverLevel().dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            player.sendSystemMessage(Component.literal(
                    "§7(события принадлежат Верхнему миру и здесь не действуют)"));
        }
        return 1;
    }

    /**
     * S7.8: спавн count зомби с полным набором умений текущей волны
     * вокруг игрока (для проверки производительности человеком).
     * /outbreak stress 100 — 100 зомби с умениями для замера TPS.
     */
    private static int stressZombies(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        int count = IntegerArgumentType.getInteger(context, "count");

        ServerLevel level = source.getLevel();
        int wave = WaveState.get(level).getWave();
        int spawned = 0;
        // Кольцо радиусом 12-20 блоков вокруг игрока, зомби с полным
        // набором умений текущей волны
        for (int i = 0; i < count; i++) {
            double angle = Math.PI * 2 * i / count;
            double radius = 12.0 + (i % 4) * 2.5;
            double x = player.getX() + Math.cos(angle) * radius;
            double z = player.getZ() + Math.sin(angle) * radius;
            int y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    (int) x, (int) z);
            var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(level);
            zombie.moveTo(x, y, z, 0.0F, 0.0F);
            zombie.setOrigin(MobOrigins.ZOMBIE);
            // S19.1: раздать разные виды, иначе замер FPS проверяет только
            // базовую текстуру и не считает слои свечения и усиления.
            zombie.setVariantId(variantForStress(i));
            ZombieSkillManager.applySkills(zombie, wave);
            zombie.setTarget(player);
            level.addFreshEntity(zombie);
            spawned++;
        }
        final int spawnedCount = spawned;
        final int waveValue = wave;
        source.sendSuccess(() -> Component.literal(
                "§aЗаспавнено " + spawnedCount + " зомби с умениями волны " + waveValue
                        + ". Смотри плавность: F3, действия, поведение зомби."), false);
        return 1;
    }

    /**
     * Вид для зомби в замере FPS (S19.1): по кругу по всем загруженным видам,
     * если они есть, иначе база. Слои свечения — часть боевой нагрузки.
     */
    private static String variantForStress(int index) {
        var variants = ZombieVariants.all();
        if (variants.isEmpty()) {
            return ZombieVariants.BASE_ID;
        }
        return variants.get(index % variants.size()).id();
    }

    /**
     * Генерирует диапазон значений волны (0-max).
     */
    private static int[] waveRange(int min, int max) {        int[] range = new int[max + 1];
        for (int i = min; i <= max; i++) {
            range[i] = i;
        }
        return range;
    }

    /**
     * Генерирует диапазон значений дней (min-max).
     */
    private static int[] dayRange(int min, int max) {
        int[] range = new int[max - min + 1];
        for (int i = min; i <= max; i++) {
            range[i - min] = i;
        }
        return range;
    }

    /**
     * Генерирует диапазон значений cap (1-100).
     */
    private static int[] capRange(int min, int max) {
        int[] range = new int[max - min + 1];
        for (int i = min; i <= max; i++) {
            range[i - min] = i;
        }
        return range;
    }

    /**
     * Рассылает текущее состояние волны всем игрокам (обновление HUD).
     */
    public static void syncToAll(ServerLevel level) {
        WaveState waveState = WaveState.get(level);
        WaveSyncPacket packet = new WaveSyncPacket(
            waveState.getWave(),
            waveState.getDay(),
            waveState.getTimeToNextWave(),
            waveState.isMadness() || Config.FORCED_MADNESS.get()
        );
        PacketDistributor.sendToAllPlayers(packet);
        // S9.3: синхронизация событий (утренний тик может закончить событие)
        EventSyncPacket.sendToAll(level);
    }

    /**
     * Устанавливает значение волны эпидемии.
     */
    private static int setWave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();

        int value = IntegerArgumentType.getInteger(context, "value");

        // Получаем уровень
        ServerLevel level = player.serverLevel();

        // Обновляем wave state
        WaveState waveState = WaveState.get(level);
        waveState.setWave(level, value);
        waveState.setDirty(); // Сохраняем

        // Вызываем событие начала волны (как естественное)
        WaveEvents.fireWaveStart(level, value);

        // Обновляем HUD у всех игроков
        syncToAll(level);

        // Отправляем сообщение игроку
        player.sendSystemMessage(Component.literal("Wave set to: " + value));

        return 1;
    }

    /**
     * Следующая волна.
     */
    private static int nextWave(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();

        // Получаем уровень
        ServerLevel level = player.serverLevel();

        // Получаем текущую волну
        WaveState waveState = WaveState.get(level);
        int currentWave = waveState.getWave();
        int nextWave = currentWave + 1;

        // Обновляем wave state
        waveState.setWave(level, nextWave);
        waveState.setDirty(); // Сохраняем

        // Вызываем событие начала волны (как естественное)
        WaveEvents.fireWaveStart(level, nextWave);

        // Обновляем HUD у всех игроков
        syncToAll(level);

        // Отправляем сообщение игроку
        player.sendSystemMessage(Component.literal("Wave set to: " + nextWave));

        return 1;
    }

    /**
     * Устанавливает сутки.
     */
    private static int setDay(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();

        int value = IntegerArgumentType.getInteger(context, "value");

        // Получаем уровень
        ServerLevel level = player.serverLevel();

        // Обновляем wave state
        WaveState waveState = WaveState.get(level);
        waveState.setDay(level, value);
        waveState.setDirty(); // Сохраняем

        // Вызываем событие начала дня (как естественное)
        WaveEvents.fireDayStart(level, value);

        // Обновляем HUD у всех игроков
        syncToAll(level);

        // Отправляем сообщение игроку
        player.sendSystemMessage(Component.literal("Day set to: " + value));

        return 1;
    }

    /**
     * Информация о волне.
     */
    private static int info(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();

        // Получаем уровень
        ServerLevel level = player.serverLevel();

        // Получаем текущую волну
        WaveState waveState = WaveState.get(level);
        int wave = waveState.getWave();
        int day = waveState.getDay();
        int timeToNextWave = waveState.getTimeToNextWave();
        boolean madness = waveState.isMadness();

        // Формируем сообщение
        MutableComponent message = Component.literal("")
            .append(Component.literal("§eOutbreak Info:\n"))
            .append(Component.literal("§fWave: §a" + wave + "\n"))
            .append(Component.literal("§fDay: §b" + day + "\n"))
            .append(Component.literal("§fTime to next wave: " + timeToNextWave + " days\n"))
            .append(Component.literal("§fMax zombies per player: " + ZombieLimits.display(ZombieLimits.perPlayer()) + "\n"))
            .append(Component.literal("§fForced madness: " + (Config.FORCED_MADNESS.get() ? "§cON" : "§aOFF")))
            .append(Component.literal("\n"))
            .append(Component.literal("§fMadness: " + (madness ? "§cON" : "§aOFF")));

        if (level.dimension() == Level.OVERWORLD) {
            appendSpawnInfo(message, level, waveState);
        }

        // S4.1: состояние заражения игрока
        InfectionData infection = InfectionData.get(player);
        if (infection.isInfected()) {
            message.append(Component.literal("\n"))
                .append(Component.literal("§fInfection: §cstage " + infection.getStage()
                        + "§f, " + (infection.getStageTicksLeft() / 1200) + " min left"));
            int debuffs = infection.getDebuffs().size();
            if (debuffs > 0) {
                message.append(Component.literal("\n§fMod debuffs: " + debuffs));
            }
        } else {
            message.append(Component.literal("\n§fInfection: §anone"));
        }
        // S4.7: счётчик Нижнего мира — рост в Нижнем, спад в Верхнем (1:1)
        double netherMinutes = infection.getNetherTicks() / 1200.0;
        double netherThreshold = Config.NETHER_INFECTION_THRESHOLD_MINUTES.get();
        message.append(Component.literal("\n§fNether exposure: §d"
                + String.format("%.1f", netherMinutes) + " / " + String.format("%.0f", netherThreshold) + " min"));

        // Отправляем сообщение игроку
        player.sendSystemMessage(message);

        return 1;
    }

    /**
     * Перезагружает конфиг и повторяет предупреждения о больших лимитах
     * (S30.3, {@code PLAN.md} 5.2.3).
     */
    private static int reload(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();

        Config.warnLargeLimits();
        source.sendSuccess(() -> Component.literal("§aConfig reloaded successfully!"), true);

        return 1;
    }

    private static void appendSpawnInfo(MutableComponent message, ServerLevel level, WaveState state) {
        int players = ZombieDensityController.participants(level).size();
        int target = ZombieDensityController.targetForTime(level, state.getWave(), state.getDay(), players);
        message.append(Component.literal("\n§fPlayers counted for spawning: " + players))
                .append(Component.literal("\n§fOrdinary spawn target: " + target))
                .append(Component.literal("\n§fMax zombies in world: " + ZombieLimits.display(ZombieLimits.perWorld())))
                .append(Component.literal("\n§fZombies in world: " + ZombieCapHandler.worldCount(level)));
    }

    private static int showCap(CommandContext<CommandSourceStack> context) {
        ServerLevel level = context.getSource().getServer().overworld();
        MutableComponent message = Component.literal("§fMax zombies per player: "
                + ZombieLimits.display(ZombieLimits.perPlayer()));
        appendSpawnInfo(message, level, WaveState.get(level));
        context.getSource().sendSuccess(() -> message, false);
        return 1;
    }

    private static int setWorldCap(CommandContext<CommandSourceStack> context, int value) {
        Config.MAX_ZOMBIES_PER_WORLD.set(value);
        saveConfig();
        context.getSource().sendSuccess(() -> Component.literal("§aMax zombies in world set to: "
                + ZombieLimits.display(value)), true);
        if (ZombieLimits.aboveWarningThreshold(value)) {
            context.getSource().sendSuccess(() -> Component.literal(
                    "§eСлишком большое значение: возможны зависания, лаги и вылеты игры."), false);
        }
        return 1;
    }

    /** Меняет отдельный лимит зомби на игрока. */
    private static int cap(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();

        int value = IntegerArgumentType.getInteger(context, "value");

        if (value < 0) {
            source.sendFailure(Component.literal("§cValue must be 0 (no limit) or more"));
            return 0;
        }

        Config.MAX_ZOMBIES_PER_PLAYER.set(value);
        ZombieCapHandler.setPerPlayerCap(value);
        saveConfig();

        ZombieSyncPacket packet = new ZombieSyncPacket(value);
        PacketDistributor.sendToAllPlayers(packet);

        String shown = ZombieLimits.display(value);
        player.sendSystemMessage(Component.literal("§aMax zombies per player set to: " + shown));
        if (ZombieLimits.aboveWarningThreshold(value)) {
            player.sendSystemMessage(Component.literal("§eСлишком большое значение: возможны зависания, лаги и вылеты игры."));
        }

        return 1;
    }

    /**
     * S4.8: заражает целевого игрока указанной стадией (по умолчанию 1).
     * Механизмы заражения (удары, еда, Нижний мир) — S4.2+.
     */
    private static int infect(CommandContext<CommandSourceStack> context, int stage) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");

        InfectionData infection = InfectionData.get(target);
        infection.setStage(stage);
        if (stage > 0) {
            // Полный таймер текущей стадии, чтобы заражение не «проматывалось»
            infection.setStageTicksLeft(PlayerInfectionHandler.stageDurationTicks());
        } else {
            curePlayerData(target);
        }
        InfectionSyncPacket.sendStage(target, infection.getStage());

        source.sendSuccess(() -> Component.literal("§aInfection stage " + infection.getStage()
                + " set for " + target.getName().getString()), true);

        return 1;
    }

    /**
     * S4.8: полностью излечивает игрока — стадия, таймеры, счётчик Нижнего
     * мира и все дебаффы мода (включая наложенные ванильные эффекты).
     */
    private static int cure(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer target = EntityArgument.getPlayer(context, "player");

        curePlayerData(target);
        InfectionSyncPacket.sendStage(target, 0);

        source.sendSuccess(() -> Component.literal("§a" + target.getName().getString() + " cured"), true);

        return 1;
    }

    /**
     * 1.3.1 (S40.5): /outbreak immunity <цели> — показать состояние
     * иммунитета каждой цели (иммунен/не иммунен). Пустой селектор —
     * отчётливое сообщение (ваниль бросает «No entity was found»,
     * перехватываем и пишем по-русски). Выдача иммунитета командой не
     * предусмотрена (д14).
     *
     * @return число иммунных целей
     */
    private static int immunity(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        var targets = tryGetTargets(context, source);
        if (targets == null) {
            return 0;
        }
        int immune = 0;
        for (Entity entity : targets) {
            boolean has = InfectionImmunity.has(entity);
            if (has) {
                immune++;
            }
            source.sendSuccess(() -> Component.literal(
                    (has ? "§aИммунен: " : "§7Не иммунен: ")
                            + entity.getType().toShortString()
                            + " (" + entity.blockPosition().toShortString() + ")"), false);
        }
        final int total = targets.size();
        final int immuneCount = immune;
        source.sendSuccess(() -> Component.literal(
                "§eИммунных: " + immuneCount + " из " + total), false);
        return immune;
    }

    /**
     * 1.3.1 (S40.5): /outbreak immunity clear <цели> — снять иммунитет.
     *
     * @return число обработанных целей
     */
    private static int immunityClear(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        var targets = tryGetTargets(context, source);
        if (targets == null) {
            return 0;
        }
        for (Entity entity : targets) {
            InfectionImmunity.revoke(entity);
        }
        final int total = targets.size();
        source.sendSuccess(() -> Component.literal(
                "§aИммунитет снят у " + total + " сущ."), true);
        return total;
    }

    /**
     * 1.4.0 (S44.4): /outbreak limbs <цели> — показать прочность частей.
     *
     * @return число игроков с повреждёнными частями
     */
    private static int limbs(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        var targets = tryGetTargets(context, source);
        if (targets == null) {
            return 0;
        }
        int damaged = 0;
        for (Entity entity : targets) {
            if (!(entity instanceof ServerPlayer player)) {
                continue;
            }
            LimbData data = LimbData.get(player);
            source.sendSuccess(() -> Component.literal(
                    "§e" + player.getName().getString()
                            + (data.isBleeding() ? " §c(кровотечение!)" : "")
                            + " §7(" + player.blockPosition().toShortString() + ")"), false);
            for (Limb limb : Limb.values()) {
                int hp = data.hp(limb);
                String color = data.isBroken(limb) ? "§c"
                        : data.isCriticallyInjured(limb) ? "§6"
                        : data.isInjured(limb) ? "§e" : "§a";
                String state = data.isBroken(limb) ? " СЛОМАНА"
                        : data.isCriticallyInjured(limb) ? " тяжело"
                        : data.isInjured(limb) ? " ранена" : "";
                final String line = color + "  " + limb.serialName() + ": " + hp + "/" + limb.maxHp() + state;
                source.sendSuccess(() -> Component.literal(line), false);
            }
            if (data.hasAnyDamage() || data.isBleeding()) {
                damaged++;
            }
        }
        final int damagedCount = damaged;
        source.sendSuccess(() -> Component.literal(
                "§eПовреждённых: " + damagedCount + " из " + countPlayers(targets)), false);
        return damaged;
    }

    /**
     * 1.4.0 (S44.4): /outbreak limbs clear <цели> — сбросить все части.
     *
     * @return число обработанных игроков
     */
    private static int limbsClear(CommandContext<CommandSourceStack> context) {
        CommandSourceStack source = context.getSource();
        var targets = tryGetTargets(context, source);
        if (targets == null) {
            return 0;
        }
        int players = 0;
        for (Entity entity : targets) {
            if (entity instanceof ServerPlayer player) {
                LimbData.get(player).restoreFull();
                // Правило 14: снятие модификаторов в явной точке, без тика
                LimbEffectHandler.clearModifiers(player);
                // S47.1: HUD сбрасывается сразу
                LimbSyncPacket.sendIfChanged(player);
                players++;
            }
        }
        final int total = players;
        source.sendSuccess(() -> Component.literal(
                "§aЧасти сброшены у " + total + " игр."), true);
        return total;
    }

    /**
     * 1.4.0 (S44.4): /outbreak limbs hurt|heal <часть> <hp> [цели] —
     * урон/лечение части напрямую (для тестов и карт). Без селектора —
     * сам источник команды.
     *
     * @return число обработанных игроков
     */
    private static int limbsAdjust(CommandContext<CommandSourceStack> context, boolean heal)
            throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        String partName = StringArgumentType.getString(context, "part");
        Limb limb = Limb.bySerialName(partName);
        if (limb == null) {
            source.sendFailure(Component.literal(
                    "§cНеизвестная часть: " + partName
                            + " (head, torso, arm_left, arm_right, leg_left, leg_right)"));
            return 0;
        }
        int amount = IntegerArgumentType.getInteger(context, "amount");

        java.util.List<ServerPlayer> players = new java.util.ArrayList<>();
        try {
            for (Entity entity : EntityArgument.getOptionalEntities(context, "targets")) {
                if (entity instanceof ServerPlayer player) {
                    players.add(player);
                }
            }
        } catch (CommandSyntaxException e) {
            // Селектора нет — выполняем на источнике команды
        }
        if (players.isEmpty()) {
            ServerPlayer self = source.getPlayer();
            if (self == null) {
                source.sendFailure(Component.literal("§cЦель не игрок и источник не игрок"));
                return 0;
            }
            players.add(self);
        }

        int processed = 0;
        for (ServerPlayer player : players) {
            LimbData data = LimbData.get(player);
            if (heal) {
                data.heal(limb, amount);
            } else {
                data.damage(limb, amount);
                // Смерть от головы и предупреждение — та же логика, что при ударе
                LimbDamageHandler.afterDamage(player, data);
            }
            // S47.1: HUD обновляется сразу, не ждём тика
            LimbSyncPacket.sendIfChanged(player);
            final String name = player.getName().getString();
            final int hp = data.hp(limb);
            source.sendSuccess(() -> Component.literal((heal ? "§a" : "§c")
                    + name + ": " + limb.serialName() + " = " + hp + "/" + limb.maxHp()), true);
            processed++;
        }
        return processed;
    }

    /** Число игроков в наборе целей (для сводки). */
    private static int countPlayers(java.util.Collection<? extends Entity> targets) {
        int count = 0;
        for (Entity entity : targets) {
            if (entity instanceof ServerPlayer) {
                count++;
            }
        }
        return count;
    }

    /**
     * Цели селектора; при пустом селекторе — отчётливое сообщение
     * «Цели не найдены» вместо ванильного «No entity was found».
     */
    private static java.util.Collection<? extends Entity> tryGetTargets(
            CommandContext<CommandSourceStack> context, CommandSourceStack source) {
        try {
            return EntityArgument.getEntities(context, "targets");
        } catch (CommandSyntaxException e) {
            source.sendFailure(Component.literal(
                    "§cЦели не найдены: селектор не выбрал ни одной сущности"));
            return null;
        }
    }

    /**
     * S6.3: призыв зомби вида в 5 блоках от игрока (для проверки особенностей).
     * /outbreak summon base — обычный заражённый зомби.
     */
    /**
     * /outbreak gallery <group> — стенд моделей перед игроком (S14.6).
     */
    private static int gallerySpawn(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ModelGallery.Group group = ModelGallery.Group.byKey(StringArgumentType.getString(context, "group"));
        return gallerySpawnGroup(context, group);
    }

    private static int gallerySpawnGroup(CommandContext<CommandSourceStack> context, ModelGallery.Group group)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = context.getSource().getLevel();
        int placed = ModelGallery.spawn(level, player, group, 1.8);
        context.getSource().sendSuccess(
                () -> Component.literal("§aГалерея " + group.key() + ": " + placed + " зомби"), false);
        return placed;
    }

    /**
     * /outbreak gallery clear — убрать стенд.
     */
    private static int galleryClear(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        int removed = ModelGallery.clear(context.getSource().getLevel());
        context.getSource().sendSuccess(
                () -> Component.literal("§aГалерея убрана: " + removed + " зомби"), false);
        return removed;
    }

    /**
     * /outbreak model <id> — один зомби указанной модели перед игроком.
     */
    private static int modelShow(CommandContext<CommandSourceStack> context, int bossRound)
            throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        ServerLevel level = context.getSource().getLevel();
        String id = StringArgumentType.getString(context, "id");
        if (!ModelGallery.ids(ModelGallery.Group.ALL).contains(id)) {
            context.getSource().sendFailure(Component.literal("§cНеизвестная модель: " + id));
            return 0;
        }
        double yaw = player.getYRot();
        double forwardX = -Math.sin(Math.toRadians(yaw));
        double forwardZ = Math.cos(Math.toRadians(yaw));
        var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(level);
        zombie.moveTo(player.getX() + forwardX * 4.0, player.getY(), player.getZ() + forwardZ * 4.0,
                (float) yaw + 180.0F, 0.0F);
        zombie.addTag(ModelGallery.TAG);
        zombie.setNoAi(true);
        zombie.setInvulnerable(true);
        zombie.setPersistenceRequired();
        zombie.setSilent(true);
        if (id.startsWith("origin_")) {
            zombie.setOrigin(ModelGallery.originFor(id));
        } else if (!"zombie_villager".equals(id)) {
            zombie.setVariantId(id);
            var variant = ZombieVariants.byId(id);
            if (variant != null) {
                zombie.applyVariant(variant);
            }
        }
        // S18.6: круг босса для проверки усиленного облика
        if (bossRound > 0) {
            zombie.setBossRound(bossRound);
        }
        String label = bossRound > 0 ? id + " (круг " + bossRound + ")" : id;
        zombie.setCustomName(Component.literal(label));
        zombie.setCustomNameVisible(true);
        level.addFreshEntity(zombie);
        context.getSource().sendSuccess(() -> Component.literal("§aМодель " + label + " призвана"), false);
        return 1;
    }

    private static int summonVariant(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();
        String variantId = StringArgumentType.getString(context, "variant");

        ZombieVariant variant = ZombieVariants.byId(variantId);
        if (variant == null && !ZombieVariants.BASE_ID.equals(variantId)) {
            source.sendFailure(Component.literal("§cUnknown variant: " + variantId));
            return 0;
        }

        ServerLevel level = source.getLevel();
        var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(level);
        double x = player.getX() + 5.0;
        double y = player.getY();
        double z = player.getZ();
        zombie.moveTo(x, y, z, player.getYRot(), 0.0F);
        zombie.setOrigin(MobOrigins.ZOMBIE);
        if (variant != null) {
            zombie.setVariantId(variant.id());
            zombie.applyVariant(variant);
        }
        level.addFreshEntity(zombie);

        String shown = variant == null ? ZombieVariants.BASE_ID : variant.id();
        source.sendSuccess(() -> Component.literal("§aSummoned zombie variant: §f" + shown), true);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Summoned variant {} at ({}, {}, {}) by {}",
                    shown, x, y, z, player.getName().getString());
        }
        return 1;
    }

    /**
     * Снимает заражение целиком: записанные дебаффы мода убираются из
     * ванильных эффектов игрока, данные очищаются.
     */
    private static void curePlayerData(ServerPlayer target) {
        MedicalItemEffects.clearInfection(target);
        // S27.2: снятое заражение — следующее сообщение о защите режимом снова показываем
        PlayerInfectionHandler.clearProtectedNotices();
    }

    /**
     * Включает или выключает режим Безумия.
     */
    private static int madness(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();

        String valueStr = StringArgumentType.getString(context, "value");
        boolean value = valueStr.equalsIgnoreCase("on") || valueStr.equalsIgnoreCase("true");

        // Безумие — состояние мира, а не глобальный конфиг: флаг сохраняется
        // в данных мира и не переносится в другие миры. Конфиг forcedMadness
        // остаётся глобальным переопределением для отладки.
        WaveState waveState = WaveState.get(player.serverLevel());
        waveState.setMadness(value);

        boolean effective = waveState.isMadness() || Config.FORCED_MADNESS.get();

        // Отправляем пакет на сервер для синхронизации со всеми игроками
        WaveSyncPacket packet = new WaveSyncPacket(
            waveState.getWave(),
            waveState.getDay(),
            waveState.getTimeToNextWave(),
            effective
        );
        PacketDistributor.sendToAllPlayers(packet);

        // Отправляем сообщение игроку
        player.sendSystemMessage(Component.literal("§aMadness " + (value ? "enabled" : "disabled")
                + " for this world"));

        return 1;
    }

    /**
     * Сохраняет конфиг на диск.
     */
    private static void saveConfig() {
        try {
            for (ModConfig config : ModConfigs.getModConfigs("outbreak")) {
                if (config.getType() == ModConfig.Type.COMMON) {
                    config.getLoadedConfig().save();
                }
            }
            LOGGER.info("[CommandHandler] Config saved successfully");
        } catch (Exception e) {
            LOGGER.error("[CommandHandler] Failed to save config", e);
        }
    }
}
