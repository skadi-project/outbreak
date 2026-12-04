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
}
