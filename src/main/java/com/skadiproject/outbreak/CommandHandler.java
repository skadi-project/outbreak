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
            .then(Commands.literal("wave")
                .then(Commands.argument("value", IntegerArgumentType.integer(0))
                    .executes(CommandHandler::setWave)
                )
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

        // Отправляем сообщение игроку
        player.sendSystemMessage(Component.literal("Wave set to: " + value));

        // Отправляем сообщение всем игрокам
        level.players().forEach(p ->
            p.sendSystemMessage(Component.literal("Wave set to: " + value))
        );

        return 1;
    }
}
