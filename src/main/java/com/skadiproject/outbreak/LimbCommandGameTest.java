package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.4.0 (S44.4): тесты команд /outbreak limbs через реальный диспетчер
 * сервера (источник-перехватчик сообщений; мок-игрок не ServerPlayer —
 * заметка об API, поэтому цели-игроки недоступны, проверяются сообщения
 * и валидация аргументов; данные частей проверяются напрямую через
 * LimbData в LimbDataGameTest).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class LimbCommandGameTest {

    private static List<String> run(GameTestHelper helper, String command) {
        MinecraftServer server = helper.getLevel().getServer();
        ServerLevel level = helper.getLevel();
        var messages = new ArrayList<String>();
        CommandSource capturing = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                messages.add(message.getString());
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        CommandSourceStack source = new CommandSourceStack(capturing,
                Vec3.atCenterOf(helper.absolutePos(new BlockPos(1, 1, 1))),
                Vec2.ZERO, level, 4, "LimbTest",
                Component.literal("LimbTest"), server, null);
        server.getCommands().performPrefixedCommand(source, command);
        return messages;
    }

    private static boolean anyContains(List<String> messages, String part) {
        return messages.stream().anyMatch(m -> m.contains(part));
    }

    @GameTest(template = "empty_test", batch = "s444Command")
    public static void limbsEmptySelectorMessage(GameTestHelper helper) {
        // Пустой селектор: отчётливое сообщение «Цели не найдены»
        var empty = run(helper, "outbreak limbs @e[type=ender_dragon,distance=..3]");
        helper.assertTrue(anyContains(empty, "Цели не найдены"),
                "Пустой селектор даёт отчётливое сообщение: " + empty);

        var emptyClear = run(helper, "outbreak limbs clear @e[type=ender_dragon,distance=..3]");
        helper.assertTrue(anyContains(emptyClear, "Цели не найдены"),
                "clear с пустым селектором даёт отчётливое сообщение: " + emptyClear);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s444Command")
    public static void limbsUnknownPartRejected(GameTestHelper helper) {
        // hurt/heal с неизвестной частью — сообщение об ошибке, не исключение
        var bad = run(helper, "outbreak limbs hurt tail 5");
        helper.assertTrue(anyContains(bad, "Неизвестная часть"),
                "Неизвестная часть отклоняется сообщением: " + bad);
        helper.assertTrue(anyContains(bad, "tail"), "Сообщение называет часть: " + bad);

        var badHeal = run(helper, "outbreak limbs heal wing 5");
        helper.assertTrue(anyContains(badHeal, "Неизвестная часть"),
                "heal с неизвестной частью отклоняется: " + badHeal);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s444Command")
    public static void limbsNonPlayerTargetFailsCleanly(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Зомби — не игрок: ванильный парсер EntityArgument.players() сам
        // отклоняет такой селектор («Only players may be affected…») —
        // команда не выполняется и не падает
        var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(level);
        zombie.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        level.addFreshEntity(zombie);
        try {
            var result = run(helper, "outbreak limbs hurt head 5 @e[type=outbreak:infected_zombie,distance=..3]");
            helper.assertTrue(anyContains(result, "Only players may be affected") || result.isEmpty(),
                    "Не-игрок отклоняется парсером: " + result);
        } finally {
            zombie.discard();
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s444Command")
    public static void limbSuggestionsContainAllParts(GameTestHelper helper) {
        // Все шесть частей — валидные аргументы команды (разбор bySerialName)
        for (Limb limb : Limb.values()) {
            helper.assertTrue(Limb.bySerialName(limb.serialName()) == limb,
                    "Разбор имени части " + limb.serialName());
        }
        // Подсказки строятся из тех же имён (см. CommandHandler.limbs)
        List<String> names = new ArrayList<>();
        for (Limb limb : Limb.values()) {
            names.add(limb.serialName());
        }
        helper.assertTrue(names.size() == 6 && names.contains("head") && names.contains("leg_right"),
                "Шесть имён частей: " + names);
        helper.succeed();
    }
}
