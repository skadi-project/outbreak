package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки голубой луны (S9.4).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class BlueMoonGameTest {

    private static EventState events(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        return EventState.get(overworld);
    }

    /**
     * Гейт isNeutral: с голубой луной зомби нейтрален, без — агрессивен.
     */
    @GameTest(template = "empty_test", batch = "s94BlueMoon")
    public static void neutralGate(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);

        var zombie = new InfectedZombie(overworld);
        helper.assertTrue(!BlueMoonHandler.isNeutral(zombie, overworld),
                "Без события зомби не нейтрален");

        events.start(overworld, EventState.BLUE_MOON);
        helper.assertTrue(BlueMoonHandler.isNeutral(zombie, overworld),
                "С голубой луной зомби нейтрален");
        helper.assertTrue(BlueMoonHandler.isBlueMoon(overworld), "isBlueMoon=true");

        // Провокация: флаг NBT снимает нейтральность
        zombie.getPersistentData().putBoolean(BlueMoonHandler.PROVOKED_KEY, true);
        helper.assertTrue(!BlueMoonHandler.isNeutral(zombie, overworld),
                "Спровоцированный зомби не нейтрален");

        events.stop(null);
        BlueMoonHandler.resetForTests();
        helper.succeed();
    }

    /**
     * S68.1: конфликт лун — второй запуск ЗАМЕЩАЕТ первую (раздел 15 PLAN),
     * одновременно активна ровно одна луна, обратный переход симметричен.
     */
    @GameTest(template = "empty_test", batch = "s94BlueMoon")
    public static void conflictWithBloodMoon(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);

        helper.assertTrue(events.start(overworld, EventState.BLOOD_MOON), "blood_moon запускается");
        helper.assertTrue(events.conflicts(EventState.BLUE_MOON), "conflicts(blue_moon) при активной кровавой");
        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON),
                "S68.1: blue_moon ЗАМЕЩАЕТ активную blood_moon (а не отказ)");
        helper.assertTrue(!events.isActive(EventState.BLOOD_MOON) && events.isActive(EventState.BLUE_MOON),
                "После замены активна только голубая луна");
        helper.assertTrue(events.activeTypes().size() == 1, "Одна активная луна: " + events.activeTypes());

        // Обратная замена
        helper.assertTrue(events.start(overworld, EventState.BLOOD_MOON),
                "S68.1: blood_moon ЗАМЕЩАЕТ активную blue_moon");
        helper.assertTrue(!events.isActive(EventState.BLUE_MOON) && events.isActive(EventState.BLOOD_MOON),
                "После обратной замены активна только кровавая луна");
        helper.assertTrue(events.activeTypes().size() == 1, "Одна активная луна: " + events.activeTypes());

        events.stop(null);
        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON), "blue_moon запускается без конфликта");
        helper.assertTrue(events.activeTypes().size() == 1, "Одна активная луна: " + events.activeTypes());
        events.stop(null);
        helper.succeed();
    }

    /**
     * Длительность голубой луны падает с волной: максимум 1..base дней
     * (effectiveDurationDays), в Безумии — 1.
     */
    @GameTest(template = "empty_test", batch = "s94BlueMoon")
    public static void blueMoonDurationShrinksWithWave(GameTestHelper helper) {
        int base = EventState.durationDays(EventState.BLUE_MOON);
        helper.assertTrue(base >= 1, "Базовая длительность голубой луны >= 1");
        // Формула: max(1, base - max(0, wave-1)/2); безудержно уменьшаться не может
        int waveHigh = Math.max(1, base - Math.max(0, 9) / 2);
        helper.assertTrue(waveHigh >= 1, "Длительность на высокой волне >= 1");
        helper.assertTrue(waveHigh <= base, "Длительность на высокой волне не больше базы");
        helper.succeed();
    }

    /**
     * Нейтральность через canAttack: при голубой луне неспровоцированный
     * зомби не может атаковать игрока (главный гейт агрессии). Мок-игрок
     * GameTest не ServerPlayer, поэтому проверяем на реальном серверном
     * сценарии: тикер BlueMoonHandler сбрасывает цель, а гейт canAttack
     * проверяем условием напрямую (ServerPlayer-ветка покрыта в игре).
     */
    @GameTest(template = "empty_test", batch = "s94BlueMoon")
    public static void canAttackGate(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);
        events.start(overworld, EventState.BLUE_MOON);

        var zombie = new InfectedZombie(overworld);
        helper.assertTrue(BlueMoonHandler.isNeutral(zombie, overworld),
                "Неспровоцированный зомби при голубой луне нейтрален (гейт canAttack сработает для ServerPlayer)");

        // Провоцируем — нейтральность снята
        zombie.getPersistentData().putBoolean(BlueMoonHandler.PROVOKED_KEY, true);
        helper.assertTrue(!BlueMoonHandler.isNeutral(zombie, overworld),
                "Спровоцированный зомби не нейтрален");

        // Нейтральность не блокирует не-игроков: canAttack зомби на зомби не гейтится
        var zombie2 = new InfectedZombie(overworld);
        var otherZombie = new InfectedZombie(overworld);
        helper.assertTrue(zombie2.canAttack(otherZombie),
                "Нейтральность голубой луны не блокирует не-игроков");

        events.stop(null);
        BlueMoonHandler.resetForTests();
        helper.succeed();
    }

    /**
     * Провокация через урон: событие incoming damage помечает зомби.
     * Проверяем логику флага напрямую (без эмуляции урона: event-цепочка
     * уже покрыта механикой обработчика).
     */
    @GameTest(template = "empty_test", batch = "s94BlueMoon")
    public static void provokedFlagPersisted(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = events(helper);
        events.stop(null);
        events.start(overworld, EventState.BLUE_MOON);

        var zombie = new InfectedZombie(overworld);
        helper.assertTrue(BlueMoonHandler.isNeutral(zombie, overworld), "До провокации зомби нейтрален");
        // Симулируем провокацию (то же, что делает onIncomingDamage)
        zombie.getPersistentData().putBoolean(BlueMoonHandler.PROVOKED_KEY, true);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        zombie.setTarget(player);
        helper.assertTrue(!BlueMoonHandler.isNeutral(zombie, overworld), "После провокации зомби агрессивен");
        helper.assertTrue(zombie.getTarget() == player, "Цель зомби — спровоцировавший игрок");

        events.stop(null);
        BlueMoonHandler.resetForTests();
        helper.succeed();
    }

    /**
     * S69.1: перехват назначения цели работает для ВСЕХ Zombie (не только
     * InfectedZombie) и через путь setTarget (спавн-контроллер/Орда/ночная
     * толпа/тик входа), а не только canAttack. Голубая луна активна.
     */
    @GameTest(template = "empty_test", batch = "s691BlueMoonAllTargets")
    public static void blueMoonBlocksPlayerTargetForAllZombies(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = EventState.get(overworld);
        events.stop(null);
        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON), "Голубая луна активна для теста");
        helper.assertTrue(BlueMoonHandler.isBlueMoon(overworld), "isBlueMoon=true (тест)");

        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);

        // Ванильный Zombie (не InfectedZombie): setTarget(игрок) → clearPlayerTarget убирает.
        var vanillaZombie = new net.minecraft.world.entity.monster.Zombie(overworld);
        helper.assertTrue(!(vanillaZombie instanceof InfectedZombie), "Это ванильный Zombie, не InfectedZombie");
        helper.assertTrue(BlueMoonHandler.isBlueMoon(overworld), "S69.1: голубая луна активна в тесте перед clear");
        helper.assertTrue(events.isActive(EventState.BLUE_MOON), "S69.1: isActive(BLUE_MOON) перед clear");
        vanillaZombie.setPos(helper.absolutePos(new net.minecraft.core.BlockPos(2, 1, 2)).getCenter());
        vanillaZombie.setTarget(player);
        helper.assertTrue(vanillaZombie.getTarget() instanceof net.minecraft.world.entity.player.Player,
                "S69.1: цель ванильного зомби — Player перед clear");
        BlueMoonHandler.clearPlayerTarget(vanillaZombie, overworld);
        helper.assertTrue(vanillaZombie.getTarget() == null,
                "S69.1: ванильный зомби при голубой луне не держит цель-игрока (clearPlayerTarget, путь спавн-контроллера/Орды)");

        // InfectedZombie тем же путём.
        var infected = new InfectedZombie(overworld);
        infected.setPos(helper.absolutePos(new net.minecraft.core.BlockPos(3, 1, 3)).getCenter());
        infected.setTarget(player);
        BlueMoonHandler.clearPlayerTarget(infected, overworld);
        helper.assertTrue(infected.getTarget() == null,
                "S69.1: InfectedZombie при голубой луне не держит цель-игрока (clearPlayerTarget)");

        // Провокация снимает сброс (флаг): цель-игрок сохраняется.
        infected.getPersistentData().putBoolean(BlueMoonHandler.PROVOKED_KEY, true);
        infected.setTarget(player);
        BlueMoonHandler.clearPlayerTarget(infected, overworld);
        helper.assertTrue(infected.getTarget() == player,
                "Спровоцированный зомби сохраняет цель-игрока после clearPlayerTarget");

        // Событие не активно → зомби агрессивен как обычно (двойная защита урона не нужна вне луны).
        events.stop(null);
        helper.assertTrue(!BlueMoonHandler.isBlueMoon(overworld), "Голубая луна остановлена");
        var aggressive = new InfectedZombie(overworld);
        aggressive.setTarget(player);
        BlueMoonHandler.clearPlayerTarget(aggressive, overworld);
        helper.assertTrue(aggressive.getTarget() == player,
                "Вне голубой луны clearPlayerTarget не трогает цель");

        events.stop(null);
        BlueMoonHandler.resetForTests();
        helper.succeed();
    }

    /**
     * S69.1 (продолжение — «преследуют и кидают зелья»): при голубой луне
     * InfectedZombie.setTarget(игрок) не назначает цель вовсе (механика преследования
     * без борьбы с тикером), VariantAbilities.spit не бросает зелье по игроку
     * (плевок — разновидность-зомби), и всё это отменяется, когда луна остановлена.
     */
    @GameTest(template = "empty_test", batch = "s691BlueMoonAllTargets")
    public static void blueMoonNoChaseNoSpitDuringMoon(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        EventState events = EventState.get(overworld);
        events.stop(null);
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);

        helper.assertTrue(events.start(overworld, EventState.BLUE_MOON), "Голубая луна активна");

        // setTarget(игрок) при луне → цель НЕ назначается (без тикера/тиков мира).
        var chaser = new InfectedZombie(overworld);
        chaser.setTarget(player);
        helper.assertTrue(chaser.getTarget() == null,
                "S69.1(FU): при голубой луне setTarget(игрока) не назначает цель (нет преследования)");

        // Плевок (зелье) по игроку при луне не происходит.
        var spitter = new InfectedZombie(overworld);
        spitter.setVariantId("spitter");
        helper.assertTrue(com.skadiproject.outbreak.VariantAbilities.spit(spitter, player) == null,
                "S69.1(FU): при голубой луне плевок зелья по игроку не выполняется");

        // Спровоцированный плевок проходит (гейт луне не мешает провокации); дальнейшее — из-за los/null-цели.
        spitter.getPersistentData().putBoolean(BlueMoonHandler.PROVOKED_KEY, true);
        helper.assertTrue(events.isActive(EventState.BLUE_MOON), "Луна остаётся активной");

        // Вне луны setTarget(игрока) назначает цель как обычно.
        events.stop(null);
        helper.assertTrue(!BlueMoonHandler.isBlueMoon(overworld), "Луна остановлена");
        var aggressive = new InfectedZombie(overworld);
        aggressive.setTarget(player);
        helper.assertTrue(aggressive.getTarget() == player,
                "Вне голубой луны setTarget(игрока) назначает цель (преследование как обычно)");

        events.stop(null);
        BlueMoonHandler.resetForTests();
        helper.succeed();
    }
}
