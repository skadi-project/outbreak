package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import com.skadiproject.outbreak.entity.InfectedZombie;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки кровавой луны (S9.3).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class BloodMoonGameTest {

    private static EventState events(GameTestHelper helper) {
        return EventState.get(helper.getLevel().getServer().overworld());
    }

    /**
     * Множители усиления из конфига: здоровье и урон >= 1 (без урезания).
     */
    @GameTest(template = "empty_test", batch = "s93BloodMoon")
    public static void multipliersFromConfig(GameTestHelper helper) {
        helper.assertTrue(BloodMoonHandler.healthMultiplier() >= 1.0, "Множитель здоровья >= 1");
        helper.assertTrue(BloodMoonHandler.damageMultiplier() >= 1.0, "Множитель урона >= 1");
        helper.assertTrue(BloodMoonHandler.spawnChanceMultiplier() >= 1.0, "Множитель спавна >= 1");
        helper.succeed();
    }

    /**
     * Усиление толпы ночью кровавой луны: размер умножается и не меньше 1.
     */
    @GameTest(template = "empty_test", batch = "s93BloodMoon")
    public static void crowdBoostScales(GameTestHelper helper) {
        int normal = 10;
        int boosted = BloodMoonHandler.crowdBoost(normal);
        helper.assertTrue(boosted >= normal, "Толпа кровавой луны не меньше обычной: " + boosted + " vs " + normal);
        helper.assertTrue(BloodMoonHandler.crowdBoost(0) >= 1, "Минимум 1 зомби в толпе");
        helper.succeed();
    }

    /**
     * Усиление зомби при спавне: в ночь кровавой луны здоровье и урон
     * растут на множители из конфига; вне ночи — не меняются.
     */
    @GameTest(template = "empty_test", batch = "s93BloodMoon")
    public static void enhanceAtSpawnScalesStats(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);

        // Вне кровавой луны усиления нет
        var plain = new InfectedZombie(overworld);
        double plainHealth = plain.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue();
        BloodMoonHandler.enhanceAtSpawn(plain, overworld);
        helper.assertTrue(plain.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue() == plainHealth,
                "Вне кровавой луны здоровье не меняется");

        // Включаем кровавую луну (событие активно, ночь не обязательна:
        // enhanceAtSpawn проверяет только событие)
        helper.assertTrue(events.start(overworld, EventState.BLOOD_MOON), "blood_moon должен запуститься");

        var enhanced = new InfectedZombie(overworld);
        BloodMoonHandler.enhanceAtSpawn(enhanced, overworld);
        double expected = Math.min(plainHealth * BloodMoonHandler.healthMultiplier(), 1024.0);
        double actual = enhanced.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue();
        helper.assertTrue(Math.abs(actual - expected) < 0.01,
                "Здоровье усилено: " + actual + " ожидалось " + expected);
        helper.assertTrue(enhanced.getPersistentData().getBoolean(BloodMoonHandler.ENHANCED_KEY),
                "NBT-флаг усиления установлен");

        // Повторное усиление не умножает ещё раз
        BloodMoonHandler.enhanceAtSpawn(enhanced, overworld);
        helper.assertTrue(enhanced.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).getBaseValue() == actual,
                "Повторное усиление не меняет здоровье");

        events.stop(null);
        BloodMoonHandler.resetForTests();
        helper.succeed();
    }

    /**
     * isBloodMoon: только Верхний мир + активное событие.
     */
    @GameTest(template = "empty_test", batch = "s93BloodMoon")
    public static void isBloodMoonGate(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);

        helper.assertTrue(!BloodMoonHandler.isBloodMoon(overworld), "Без события кровавой луны нет");
        events.start(overworld, EventState.BLOOD_MOON);
        helper.assertTrue(BloodMoonHandler.isBloodMoon(overworld), "С событием кровавая луна активна");
        var nether = helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        if (nether != null) {
            helper.assertTrue(!BloodMoonHandler.isBloodMoon(nether), "В Нижнем мире кровавой луны нет");
        }
        events.stop(null);
        helper.assertTrue(!BloodMoonHandler.isBloodMoon(overworld), "После остановки события кровавой луны нет");
        BloodMoonHandler.resetForTests();
        helper.succeed();
    }

    /**
     * Пакет синхронизации: current() отражает активные события.
     */
    @GameTest(template = "empty_test", batch = "s93BloodMoon")
    public static void eventSyncPacketReflectsState(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);

        var none = EventSyncPacket.current(overworld);
        helper.assertTrue(!none.bloodMoon() && !none.blueMoon() && !none.fog(),
                "Без событий все флаги false");

        events.start(overworld, EventState.BLOOD_MOON);
        var blood = EventSyncPacket.current(overworld);
        helper.assertTrue(blood.bloodMoon(), "bloodMoon=true при активной кровавой луне");
        helper.assertTrue(!blood.blueMoon(), "blueMoon=false при кровавой луне (конфликт)");

        events.stop(null);
        events.start(overworld, EventState.FOG);
        var fog = EventSyncPacket.current(overworld);
        helper.assertTrue(fog.fog(), "fog=true при активном тумане");
        events.stop(null);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s93BloodMoon")
    public static void bloodMoonTintsFinalSkyColor(GameTestHelper helper) {
        // Representative colors returned by vanilla at night after weather blending.
        var clear = new net.minecraft.world.phys.Vec3(0.1, 0.15, 0.2);
        var rain = new net.minecraft.world.phys.Vec3(0.08, 0.09, 0.1);
        var thunder = new net.minecraft.world.phys.Vec3(0.03, 0.03, 0.04);
        for (var sky : java.util.List.of(clear, rain, thunder)) {
            var tinted = EventClientState.tintBloodMoonSky(sky, 18000L);
            helper.assertTrue(tinted.x > 0.4 && tinted.x > tinted.y && tinted.x > tinted.z,
                    "Ночное небо должно оставаться красным после ванильной обработки осадков");
        }
        helper.assertTrue(EventClientState.tintBloodMoonSky(clear, 6000L).x
                        < EventClientState.tintBloodMoonSky(clear, 18000L).x,
                "Дневной оттенок должен быть слабее ночного");
        helper.succeed();
    }

    // ------------------------------------------------------------------
    // S60.1: один анонс на старт, повторов нет
    // ------------------------------------------------------------------

    /**
     * Кровавая луна анонсируется ровно один раз на старт события: ночные
     * тики, переходы суток (ночь→день, день→ночь, следующая ночь события)
     * и восстановление после рестарта сервера не повторяют анонс.
     * Очередной старт (после stop) добавляет ровно ещё один.
     */
    @GameTest(template = "empty_test", batch = "s601BloodMoonAnnounce")
    public static void bloodMoonAnnounceOncePerStart(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        BloodMoonHandler.resetForTests();
        events.stop(null);

        helper.assertTrue(BloodMoonHandler.announceCount() == 0, "До старта объявлений нет");
        helper.assertTrue(events.start(overworld, EventState.BLOOD_MOON), "blood_moon запускается");
        helper.assertTrue(BloodMoonHandler.announceCount() == 1,
                "Ровно одно объявление на старт: " + BloodMoonHandler.announceCount());

        // Ночь события: ночные тики не повторяют анонс
        overworld.setDayTime(15000L);
        helper.runAfterDelay(8, () -> {
            helper.assertTrue(BloodMoonHandler.announceCount() == 1,
                    "Ночной тик не повторяет объявление: " + BloodMoonHandler.announceCount());

            // Переход ночь → день → ночь: повторов нет
            overworld.setDayTime(5000L);
            helper.runAfterDelay(8, () -> {
                helper.assertTrue(BloodMoonHandler.announceCount() == 1,
                        "Переход ночь→день не повторяет объявление: " + BloodMoonHandler.announceCount());
                overworld.setDayTime(15000L);
                helper.runAfterDelay(8, () -> {
                    helper.assertTrue(BloodMoonHandler.announceCount() == 1,
                            "Следующая ночь события не повторяет объявление: " + BloodMoonHandler.announceCount());

                    // Очередной запуск события: ровно ещё одно объявление
                    events.stop(null);
                    helper.assertTrue(events.start(overworld, EventState.BLOOD_MOON), "blood_moon перезапущен");
                    helper.assertTrue(BloodMoonHandler.announceCount() == 2,
                            "Очередной старт — ровно одно объявление: " + BloodMoonHandler.announceCount());

                    // Восстановление после рестарта сервера: ре-анонса нет
                    OutbreakStateReset.resetAll();
                    BloodMoonHandler.resumeAnnouncements(overworld);
                    helper.runAfterDelay(8, () -> {
                        helper.assertTrue(BloodMoonHandler.announceCount() == 0,
                                "После рестарта сервера повторного анонса нет: " + BloodMoonHandler.announceCount());
                        events.stop(null);
                        BloodMoonHandler.resetForTests();
                        helper.succeed();
                    });
                });
            });
        });
    }
}
