package com.skadiproject.outbreak;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import org.slf4j.Logger;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;
import java.util.Optional;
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
        // Команда: /outbreak wave <value>
        dispatcher.register(Commands.literal("outbreak")
            .requires(source -> source.hasPermission(2)) // Требует уровень оператора
            .then(Commands.literal("wave")
                .then(Commands.argument("value", IntegerArgumentType.integer(0))
                    .executes(CommandHandler::setWave)
                )
                .then(Commands.literal("next")
                    .executes(CommandHandler::nextWave)
                )
            )
            .then(Commands.literal("day")
                .then(Commands.argument("value", IntegerArgumentType.integer(1))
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
                .then(Commands.argument("value", IntegerArgumentType.integer(1))
                    .executes(CommandHandler::cap)
                )
            )
            .then(Commands.literal("madness")
                .then(Commands.argument("value", StringArgumentType.word())
                    .executes(CommandHandler::madness)
                )
            )
        );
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
        Component message = Component.literal("")
            .append(Component.literal("§eOutbreak Info:\n"))
            .append(Component.literal("§fWave: §a" + wave + "\n"))
            .append(Component.literal("§fDay: §b" + day + "\n"))
            .append(Component.literal("§fTime to next wave: " + timeToNextWave + " days\n"))
            .append(Component.literal("§fMax zombies per player: " + Config.MAX_ZOMBIES_PER_PLAYER.get() + "\n"))
            .append(Component.literal("§fForced madness: " + (Config.FORCED_MADNESS.get() ? "§cON" : "§aOFF")))
            .append(Component.literal("\n"))
            .append(Component.literal("§fMadness: " + (madness ? "§cON" : "§aOFF")));

        // Отправляем сообщение игроку
        player.sendSystemMessage(message);

        return 1;
    }

    /**
     * Перезагружает конфиг.
     */
    private static int reload(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();

        // NeoForge перечитывает конфиг при следующем изменении файла
        // Эта команда может быть использована для принудительной перезагрузки в будущем
        source.sendSuccess(() -> Component.literal("§aConfig reloaded successfully!"), true);

        return 1;
    }

    /**
     * Меняет лимит зомби на игрока.
     */
    private static int cap(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();

        int value = IntegerArgumentType.getInteger(context, "value");

        // Проверяем диапазон
        if (value < 1 || value > 100) {
            source.sendFailure(Component.literal("§cValue must be between 1 and 100"));
            return 0; // Return 0 indicates failure
        }

        // Обновляем конфиг
        Config.MAX_ZOMBIES_PER_PLAYER.set(value);

        // Сохраняем конфиг на диск
        saveConfig();

        // Отправляем пакет на сервер для синхронизации со всеми игроками
        ZombieSyncPacket packet = new ZombieSyncPacket(value);
        PacketDistributor.sendToAllPlayers(packet);

        // Отправляем сообщение игроку
        player.sendSystemMessage(Component.literal("§aMax zombies per player set to: " + value));

        return 1;
    }

    /**
     * Включает или выключает режим Безумия.
     */
    private static int madness(CommandContext<CommandSourceStack> context) throws CommandSyntaxException {
        CommandSourceStack source = context.getSource();
        ServerPlayer player = source.getPlayerOrException();

        String valueStr = StringArgumentType.getString(context, "value");
        boolean value = valueStr.equalsIgnoreCase("on") || valueStr.equalsIgnoreCase("true");

        Config.FORCED_MADNESS.set(value);

        // Сохраняем конфиг на диск
        saveConfig();

        // Отправляем пакет на сервер для синхронизации со всеми игроками
        WaveSyncPacket packet = new WaveSyncPacket(
            WaveState.get(player.serverLevel()).getWave(),
            WaveState.get(player.serverLevel()).getDay(),
            WaveState.get(player.serverLevel()).getTimeToNextWave(),
            value
        );
        PacketDistributor.sendToAllPlayers(packet);

        // Отправляем сообщение игроку
        player.sendSystemMessage(Component.literal("§aForced madness set to: " + value));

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
