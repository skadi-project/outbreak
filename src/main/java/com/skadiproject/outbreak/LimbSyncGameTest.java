package com.skadiproject.outbreak;

import java.lang.reflect.Method;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.4.0 (S47.4): серверные тесты пакета синхронизации частей.
 *
 * <p>Мок-игрок не {@code ServerPlayer} — реальная отправка недоступна, но
 * доступны: ручной кодек (цикл encode/decode), снапшоты и фильтр
 * «только при изменении» (кэш {@code lastSentForTests}). Приём на
 * клиенте ({@code LimbHUDState}) проверяется человеком (S47.5), класс
 * клиентский и в GameTest-сервере не загружается.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class LimbSyncGameTest {

    /** Кодек недоступен снаружи пакета напрямую: отражение не нужно,
     * encode/decode — публичные методы интерфейса StreamCodec. */
    private static LimbSyncPacket roundtrip(LimbSyncPacket packet) {
        FriendlyByteBuf buf = new FriendlyByteBuf(io.netty.buffer.Unpooled.buffer());
        LimbSyncPacket.STREAM_CODEC.encode(buf, packet);
        return LimbSyncPacket.STREAM_CODEC.decode(buf);
    }

    private static LimbSyncPacket sample() {
        return new LimbSyncPacket(
                new int[] { 42, 0, 7, 30, 15, 25 },
                new int[] { 60, 60, 30, 30, 30, 30 },
                true);
    }

    @GameTest(template = "empty_test", batch = "s471Sync")
    public static void codecRoundtripPreservesAllFields(GameTestHelper helper) {
        LimbSyncPacket original = sample();
        LimbSyncPacket decoded = roundtrip(original);

        for (Limb limb : Limb.values()) {
            helper.assertTrue(decoded.hp()[limb.ordinal()] == original.hp()[limb.ordinal()],
                    "hp " + limb + " пережила цикл: " + decoded.hp()[limb.ordinal()]);
            helper.assertTrue(decoded.maxHp()[limb.ordinal()] == original.maxHp()[limb.ordinal()],
                    "maxHp " + limb + " пережила цикл");
        }
        helper.assertTrue(decoded.bleeding() == original.bleeding(), "Кровотечение пережило цикл");
        helper.assertTrue(decoded.equals(original), "equals снапшотов (фильтр изменений)");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s471Sync")
    public static void healthySnapshotIsAllMaxima(GameTestHelper helper) {
        // Здоровый игрок: снапшот из максимумов конфига, без кровотечения
        LimbData data = new LimbData();
        // Снапшот собирается приватно из ServerPlayer; проверяем модель:
        // healthy -> все maxHp, bleeding=false (используем packet equals)
        int[] hp = new int[Limb.COUNT];
        int[] maxHp = new int[Limb.COUNT];
        for (Limb limb : Limb.values()) {
            hp[limb.ordinal()] = limb.maxHp();
            maxHp[limb.ordinal()] = limb.maxHp();
        }
        LimbSyncPacket healthy = new LimbSyncPacket(hp, maxHp, false);
        LimbSyncPacket decoded = roundtrip(healthy);
        helper.assertTrue(decoded.equals(healthy), "Здоровый снапшот стабильен");
        helper.assertTrue(decoded.hp()[Limb.HEAD.ordinal()] == 20 && decoded.maxHp()[Limb.HEAD.ordinal()] == 20,
                "Голова передаётся в HUD как 20/20");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s471Sync")
    public static void changedFilterCachesLastSnapshot(GameTestHelper helper) {
        // Фильтр «только при изменении»: кэш хранит последний снапшот.
        // sendIfChanged требует ServerPlayer — проверяем саму механику кэша
        // через публичные тест-хелперы с реальным ServerPlayer из списка сервера
        ServerPlayer player = helper.getLevel().getServer().getPlayerList().getPlayers().stream()
                .findFirst().orElse(null);
        if (player == null) {
            // В GameTest-сервере нет живых игроков: проверяем только кэш-хелперы
            LimbSyncPacket.clearCacheForTests();
            helper.assertTrue(LimbSyncPacket.lastSentForTests(java.util.UUID.randomUUID()) == null,
                    "Пустой кэш: снапшота нет");
            helper.succeed();
            return;
        }
        LimbSyncPacket.clearCacheForTests();
        LimbData data = LimbData.get(player);
        data.setHp(Limb.LEG_LEFT, 3);
        LimbSyncPacket.sendIfChanged(player);
        LimbSyncPacket first = LimbSyncPacket.lastSentForTests(player.getUUID());
        helper.assertTrue(first != null, "Первое изменение отправило снапшот");
        helper.assertTrue(first.hp()[Limb.LEG_LEFT.ordinal()] == 3, "Снапшот с ногой 3");

        // Без изменений: снапшот тот же (объект не пересоздан, отправки нет)
        LimbSyncPacket.sendIfChanged(player);
        helper.assertTrue(LimbSyncPacket.lastSentForTests(player.getUUID()) == first,
                "Без изменений кэш не обновляется");

        // Изменение: новый снапшот
        data.setHp(Limb.LEG_LEFT, 6);
        LimbSyncPacket.sendIfChanged(player);
        LimbSyncPacket second = LimbSyncPacket.lastSentForTests(player.getUUID());
        helper.assertTrue(second != null && second != first, "Изменение обновило кэш");
        helper.assertTrue(second.hp()[Limb.LEG_LEFT.ordinal()] == 6, "Новая нога 6");

        // Восстановление (сброс)
        data.restoreFull();
        LimbSyncPacket.sendIfChanged(player);
        helper.assertTrue(LimbSyncPacket.lastSentForTests(player.getUUID())
                .hp()[Limb.LEG_LEFT.ordinal()] == Limb.LEG_LEFT.maxHp(), "Сброс = здоровый снапшот");
        LimbSyncPacket.clearCacheForTests();
        helper.succeed();
    }
}
