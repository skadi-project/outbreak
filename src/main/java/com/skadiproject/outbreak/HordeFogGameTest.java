package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки орды и тумана (S9.5).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class HordeFogGameTest {

    private static EventState events(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        return EventState.get(overworld);
    }

    /**
     * Размер орды растёт с волной и зажат лимитом на игрока.
     */
    @GameTest(template = "empty_test", batch = "s95HordeFog")
    public static void hordeSizeScales(GameTestHelper helper) {
        int wave1 = HordeHandler.hordeSizeFor(1);
        int wave10 = HordeHandler.hordeSizeFor(10);
        int wave1000 = HordeHandler.hordeSizeFor(1000);

        helper.assertTrue(wave1 >= 1, "Размер орды на волне 1 >= 1");
        helper.assertTrue(wave10 > wave1, "Размер орды растёт с волной: " + wave10 + " > " + wave1);
        // 1.2.1: потолок формулы убран (PLAN.md 5.1); при лимите 0 = без лимита
        if (Config.MAX_ZOMBIES_PER_PLAYER.get() > 0) {
            helper.assertTrue(wave1000 <= Config.MAX_ZOMBIES_PER_PLAYER.get(),
                    "Размер орды зажат лимитом на игрока: " + wave1000);
        } else {
            helper.assertTrue(wave1000 > 100,
                    "Без лимита размер орды растёт без потолка: " + wave1000);
        }
        helper.succeed();
    }

    /**
     * Орда исполняется при старте события командой: спавн зомби вокруг
     * игрока в Верхнем мире (в тестовом мире GameTest игроки есть не
     * всегда — тогда засчитываем 0 без падения, но флаг дня ставится).
     */
    @GameTest(template = "empty_test", batch = "s95HordeFog")
    public static void hordeExecutesOnEventStart(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);
        HordeHandler.resetForTests();

        helper.assertTrue(events.start(overworld, EventState.HORDE), "horde должен запуститься");
        int spawned = HordeHandler.execute(overworld);

        long dayKey = overworld.getDayTime() / 24000L;
        helper.assertTrue(HordeHandler.executedDayForTests() == dayKey,
                "Флаг исполненной орды установлен на текущий день");
        helper.assertTrue(spawned >= 0, "execute() вернул неотрицательное число: " + spawned);
        // Если игроки были — зомби заспавнены в мире
        if (spawned > 0) {
            int zombies = overworld.getEntitiesOfClass(InfectedZombie.class,
                    net.minecraft.world.phys.AABB.INFINITE).size();
            helper.assertTrue(zombies >= spawned, "Зомби орды присутствуют в мире");
            for (var zombie : overworld.getEntitiesOfClass(InfectedZombie.class, net.minecraft.world.phys.AABB.INFINITE)) {
                zombie.discard();
            }
        }

        events.stop(null);
        HordeHandler.resetForTests();
        helper.succeed();
    }

    /**
     * Одноразовость: тикер исполняет орду раз в сутки (утренний бросок).
     * Явный старт события исполняет орду сразу (executeOnStart), тикер в
     * те же сутки ничего не делает (флаг executedDay).
     */
    @GameTest(template = "empty_test", batch = "s95HordeFog")
    public static void hordeOncePerDay(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        HordeHandler.resetForTests();
        long dayKey = overworld.getDayTime() / 24000L;

        HordeHandler.execute(overworld);
        long afterFirst = HordeHandler.executedDayForTests();
        helper.assertTrue(afterFirst == dayKey, "После первого исполнения флаг равен текущему дню");

        // executeOnStart (явный старт) тоже помечает день: тикер пропустит
        HordeHandler.executeOnStart(overworld);
        helper.assertTrue(HordeHandler.executedDayForTests() == dayKey,
                "После явного старта флаг остаётся на текущем дне — тикер не повторит орду");

        HordeHandler.resetForTests();
        helper.succeed();
    }

    /**
     * Туман: событие запускается, пакет синхронизации отдаёт fog=true.
     */
    @GameTest(template = "empty_test", batch = "s95HordeFog")
    public static void fogEventSync(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);

        helper.assertTrue(events.start(overworld, EventState.FOG), "fog должен запуститься");
        var packet = EventSyncPacket.current(overworld);
        helper.assertTrue(packet.fog(), "fog=true в пакете синхронизации");
        helper.assertTrue(!packet.bloodMoon() && !packet.blueMoon(),
                "Луны не активны при тумане");

        events.stop(null);
        helper.succeed();
    }
}
