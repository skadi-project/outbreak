package com.skadiproject.outbreak;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/**
 * Обработчик команд для мода Outbreak.
 */
public class CommandHandler {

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
        );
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
        StringBuilder message = new StringBuilder();
        message.append("§eOutbreak Info:\n");
        message.append("§fWave: §a").append(wave).append("\n");
        message.append("§fDay: §b").append(day).append("\n");
        message.append("§fTime to next wave: ").append(timeToNextWave).append(" days\n");
        message.append("§fMadness: ").append(madness ? "§cON" : "§aOFF");

        // Отправляем сообщение игроку
        player.sendSystemMessage(Component.literal(message.toString()));

        return 1;
    }
}
