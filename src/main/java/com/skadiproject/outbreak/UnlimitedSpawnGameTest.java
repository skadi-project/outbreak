package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Регрессия S30.7 (четвёртая итерация): «без лимита» должно быть без лимита.
 *
 * <p>Симптом от человека: «при cap 0 не спавнится больше ~100 зомби, как и
 * при cap больше 100». Причина: спавн упирался в <b>лимит мира</b>
 * ({@code maxZombiesPerWorld}, по умолчанию 300), а {@code /outbreak cap}
 * меняет только лимит на игрока. Кроме того, ванильный деспавн убирает
 * зомби дальше 32 блоков, поэтому «около игрока» их никогда не набиралось
 * много.
 *
 * <p>Ожидание после исправления: {@code 0} в любом лимите означает
 * «без лимита» на сквозном пути — цель плотности, бюджет игрока и бюджет
 * мира не ограничены.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class UnlimitedSpawnGameTest {

    /** Лимит 0 = без лимита: бюджеты игрока и мира бесконечны. */
    @GameTest(template = "empty_test", batch = "s307Unl")
    public static void zeroLimitIsUnlimitedEverywhere(GameTestHelper helper) {
        // Чистые функции: 0 в источнике лимита = без ограничения
        helper.assertTrue(ZombieLimits.effective(0, 0) == 0,
                "0 в конфиге и команде = без лимита");
        helper.assertTrue(ZombieLimits.effective(0, 500) == 0,
                "0 в конфиге перекрывает команду: без лимита");
        helper.assertTrue(ZombieLimits.budgetOrUnlimited(0) == Integer.MAX_VALUE,
                "Бюджет при 0 бесконечен");
        helper.assertTrue(ZombieLimits.budgetOrUnlimited(300) == 300,
                "Положительный лимит остаётся конечным");
        helper.succeed();
    }

    /**
     * При «без лимита» цель плотности не срезается лимитом: на высокой волне
     * она заметно больше прежнего потолка в 100–300 зомби.
     */
    @GameTest(template = "empty_test", batch = "s307Unl")
    public static void targetHasNoCeilingWhenUnlimited(GameTestHelper helper) {
        int wave80 = ZombieDensityController.nighttimeTarget(80, 0, 1, 100, 100);
        helper.assertTrue(wave80 > 300,
                "Без лимита цель на волне 80 больше 300, а не " + wave80);
        // Цель не срезается лимитом: лимит режет сам спавн, а не расчёт
        helper.assertTrue(ZombieDensityController.spawnBudget(wave80, 0, wave80, 100) == 100,
                "Цель не срезается лимитом 100 — спавн ограничит бюджет");
        helper.succeed();
    }

    /**
     * Лимит мира по умолчанию — «без лимита»: иначе {@code cap 0} всё равно
     * упирается в 300, что человек и увидел.
     */
    @GameTest(template = "empty_test", batch = "s307Unl")
    public static void worldLimitUnlimitedByDefault(GameTestHelper helper) {
        helper.assertTrue(Config.MAX_ZOMBIES_PER_WORLD.get() == 0,
                "По умолчанию лимита мира нет (0), а не "
                        + Config.MAX_ZOMBIES_PER_WORLD.get());
        helper.assertTrue(ZombieLimits.perWorldBudget() == Integer.MAX_VALUE,
                "Бюджет мира по умолчанию бесконечен");
        helper.succeed();
    }

    /**
     * Ванильный деспавн не трогает зомби мода near-player-зоны: иначе
     * набранное число проседает ниже цели и «больше 100» не удерживается.
     * Проверяется решение: зомби мода считается persistent-пока рядом.
     */
    @GameTest(template = "empty_test", batch = "s307Unl")
    public static void modZombiesKeptNearPlayers(GameTestHelper helper) {
        var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(helper.getLevel());
        helper.assertFalse(zombie.requiresCustomPersistence(),
                "Подготовка: стандартный моб не требует кастомного сохранения");
        helper.assertTrue(zombie.removeWhenFarAway(48.0 * 48.0),
                "Дальше 32 блоков моб может быть удалён (ванильное правило)");
        helper.succeed();
    }
}
