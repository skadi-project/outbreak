package com.skadiproject.outbreak;

import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import java.util.ArrayList;
import java.util.List;

/**
 * 1.3.1 (S40.5): тесты команды {@code /outbreak immunity}.
 *
 * <p>Команда исполняется реальным диспетчером сервера; источник —
 * перехватчик сообщений (мок-игрок не ServerPlayer, консольный источник
 * гейм-теста не пишет в лог): код возврата и текст сообщений проверяются
 * ассертами. Селектор с {@code distance=..3} — сетка тестов стоит через
 * 5 блоков, чужие сущности не захватываются.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ImmunityCommandGameTest {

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
                Vec2.ZERO, level, 4, "ImmunityTest",
                Component.literal("ImmunityTest"), server, null);
        server.getCommands().performPrefixedCommand(source, command);
        return messages;
    }

    private static boolean anyContains(List<String> messages, String part) {
        return messages.stream().anyMatch(m -> m.contains(part));
    }

    /**
     * immunity показывает состояние (сообщение об иммунитете), clear снимает
     * иммунитет, пустой селектор даёт отчётливое сообщение «цели не найдены».
     */
    @GameTest(template = "empty_test", batch = "s405Command")
    public static void immunityCommandShowClearAndEmptySelector(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MobReplacementHandler.clearPendingForTests();
        var villager = new Villager(EntityType.VILLAGER, level);
        villager.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        InfectionImmunity.grant(villager);
        level.addFreshEntity(villager);

        try {
            // Показ: сообщение «Иммунен: villager (...)» и сводка «1 из 1»
            var shown = run(helper, "outbreak immunity @e[type=villager,distance=..3]");
            helper.assertTrue(anyContains(shown, "Иммунен"),
                    "immunity пишет сообщение об иммунитете: " + shown);
            helper.assertTrue(anyContains(shown, "1 из 1"),
                    "immunity пишет сводку «1 из 1»: " + shown);

            // Снятие: сообщение «Иммунитет снят у 1 сущ.», признак убран
            var cleared = run(helper, "outbreak immunity clear @e[type=villager,distance=..3]");
            helper.assertTrue(anyContains(cleared, "снят"),
                    "immunity clear пишет сообщение о снятии: " + cleared);
            helper.assertTrue(!InfectionImmunity.has(villager), "Иммунитет снят командой");

            // После снятия — «Не иммунен» и сводка «0 из 1»
            var shownAfter = run(helper, "outbreak immunity @e[type=villager,distance=..3]");
            helper.assertTrue(anyContains(shownAfter, "Не иммунен"),
                    "После clear сообщение «Не иммунен»: " + shownAfter);
            helper.assertTrue(anyContains(shownAfter, "0 из 1"),
                    "После clear сводка «0 из 1»: " + shownAfter);

            // Пустой селектор: отчётливое сообщение «Цели не найдены»
            var empty = run(helper, "outbreak immunity @e[type=ender_dragon,distance=..3]");
            helper.assertTrue(anyContains(empty, "Цели не найдены"),
                    "Пустой селектор даёт отчётливое сообщение: " + empty);
            var emptyClear = run(helper, "outbreak immunity clear @e[type=ender_dragon,distance=..3]");
            helper.assertTrue(anyContains(emptyClear, "Цели не найдены"),
                    "Пустой селектор (clear) даёт отчётливое сообщение: " + emptyClear);
        } finally {
            MobReplacementHandler.clearPendingForTests();
            villager.discard();
        }
        helper.succeed();
    }
}
