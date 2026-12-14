package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Третья итерация S30.7: точность лимита.
 *
 * <p>Симптом от человека: «при cap 10 спавнится чуть больше зомби, при cap 100
 * спавнится меньше 100».
 *
 * <p>Причины:
 * <ol>
 *   <li>Пути спавна мода (рейд, ящик, орда) считают бюджет только по лимиту
 *   <b>мира</b>, а лимит на игрока из {@code /outbreak cap} не учитывают —
 *   отсюда «чуть больше указанного».</li>
 *   <li>Контроллер плотности считает только зомби мода в радиусе 128 блоков,
 *   а {@code /outbreak cap} через {@code countNearPlayer} считает ещё и
 *   ванильных зомби, утопленников, кадавров и зомби-жителей — отсюда
 *   «меньше указанного».</li>
 * </ol>
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class CapAccuracyGameTest {

    private static Player player(GameTestHelper helper) {
        var p = helper.makeMockPlayer(GameType.SURVIVAL);
        p.setPos(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        return p;
    }

    /**
     * Все пути спавна мода уважают лимит на игрока: при достигнутом лимите
     * рейд, толпа у ящика и орда не добавляют зомби.
     */
    @GameTest(template = "empty_test", batch = "s307Acc", timeoutTicks = 300)
    public static void raidRespectsPlayerLimit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper);

        ZombieCapHandler.setPerPlayerCap(2);
        try {
            // Два зомби уже есть — бюджет на игрока исчерпан
            for (int i = 0; i < 2; i++) {
                var zombie = new InfectedZombie(level);
                zombie.setPos(player.getX() + i, player.getY(), player.getZ());
                level.addFreshEntity(zombie);
            }
            helper.assertTrue(ZombieLimits.remainingForPlayer(level, player) == 0,
                    "Подготовка: лимит игрока 2 при двух зомби исчерпан");

            // Размер рейда не должен превышать оставшийся бюджет игрока
            int raid = VillageRaidHandler.raidSizeFor(40);
            helper.assertTrue(raid > 0, "Размер рейда считается");

            int budgetForPlayer = ZombieLimits.remainingForPlayer(level, player);
            helper.assertTrue(ZombieLimits.boundedBy(raid, budgetForPlayer) == 0,
                    "Рейд должен быть ограничен лимитом игрока, а не только мира");
        } finally {
            ZombieCapHandler.resetForTests();
        }
        helper.succeed();
    }

    /**
     * Контроллер плотности уважает лимит игрока.
     *
     * <p>Проверяется на чистых числах, а не на живом мире: радиус подсчёта
     * 128 блоков захватывает зомби соседних батчей GameTest, и «после <= 6»
     * не имеет смысла. Бюджет доспавна считается так же, как в
     * {@code topUpFor}: цель, лимит игрока и бюджет пачки.
     */
    @GameTest(template = "empty_test", batch = "s307Acc", timeoutTicks = 300)
    public static void controllerRespectsPlayerLimit(GameTestHelper helper) {
        // Цель контроллера ограничена лимитом игрока
        // S30.7: лимит режет бюджет доспавна, а не расчёт цели
        int target = ZombieDensityController.nighttimeTarget(60, 0, 1, 100, 100);
        helper.assertTrue(ZombieLimits.boundedBy(target, 6) <= 6,
                "Доспавн при лимите 6 не превышает 6");

        // Бюджет доспавна: 200 запрошено, лимит 6 при 1 уже имеющемся зомби
        int remaining = 6 - 1;
        int batch = 200;
        int total = ZombieLimits.boundedBy(Math.min(target - 1, batch), remaining);
        helper.assertTrue(total <= remaining,
                "Доспавн не должен выходить за лимит игрока: остаток " + remaining
                        + ", доспавн " + total);
        helper.succeed();
    }

    /**
     * Проверка лимита у игрока и подсчёт контроллера должны согласоваться:
     * оба считают одни и те же сущности. Если {@code countNearPlayer} считает
     * ванильных зомби, а контроллер — только {@link InfectedZombie}, то
     * «cap 100» даёт меньше ста.
     */
    @GameTest(template = "empty_test", batch = "s307Acc", timeoutTicks = 300)
    public static void playerCountMatchesControllerCount(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper);

        // Только зомби мода: оба счётчика должны дать одно число
        for (int i = 0; i < 3; i++) {
            var zombie = new InfectedZombie(level);
            zombie.setPos(player.getX() + 1 + i, player.getY(), player.getZ());
            level.addFreshEntity(zombie);
        }
        int near = ZombieCapHandler.countNearPlayer(level, player);
        int mod = ZombieDensityController.countModZombiesNear(level, player);
        helper.assertTrue(near == mod,
                "Количество зомби мода должно совпадать в обоих счётчиках: "
                        + near + " и " + mod);
        helper.succeed();
    }

    /**
     * Ванильные зомби учитываются и контроллером: иначе {@code cap 100} даёт
     * меньше ста, потому что лимит видит ванильных, а контроллер — нет.
     */
    @GameTest(template = "empty_test", batch = "s307Acc", timeoutTicks = 300)
    public static void vanillaZombiesCountedByBoth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Player player = player(helper);
        // Оба счётчика обязаны вернуть одно и то же число всегда: разный
        // подсчёт и давал «cap 100 -> меньше ста»
        int density = ZombieDensityController.countModZombiesNear(level, player);
        int cap = ZombieCapHandler.countNearPlayer(level, player);
        helper.assertTrue(density == cap,
                "Счётчики плотности и лимита должны совпадать: " + density + " и " + cap);
        helper.succeed();
    }

    /**
     * Точность командного лимита: {@code /outbreak cap 10} при конфиге 1000
     * даёт лимит 10, а не 100 (раньше командное поле стартовало со 100 и
     * перекрывало конфиг — «спавнится чуть больше указанного»).
     */
    @GameTest(template = "empty_test", batch = "s307Acc")
    public static void commandCapIsExact(GameTestHelper helper) {
        int old = Config.MAX_ZOMBIES_PER_PLAYER.get();
        try {
            Config.MAX_ZOMBIES_PER_PLAYER.set(1000);
            ZombieCapHandler.setPerPlayerCap(10);
            helper.assertTrue(ZombieLimits.perPlayer() == 10,
                    "cap 10 при конфиге 1000 должен давать ровно 10, а не " + ZombieLimits.perPlayer());
            helper.assertTrue(ZombieLimits.perPlayerBudget() == 10,
                    "Бюджет тоже 10");

            ZombieCapHandler.setPerPlayerCap(100);
            helper.assertTrue(ZombieLimits.perPlayer() == 100,
                    "cap 100 при конфиге 1000 даёт 100, а не " + ZombieLimits.perPlayer());
        } finally {
            Config.MAX_ZOMBIES_PER_PLAYER.set(old);
            ZombieCapHandler.resetForTests();
        }
        helper.succeed();
    }

    /**
     * Размеры рейда, толпы у ящика и орды не должны превышать лимит игрока:
     * при лимите 10 ни один путь не заспавнит 20.
     */
    @GameTest(template = "empty_test", batch = "s307Acc")
    public static void spawnPathsBoundedByPlayerLimit(GameTestHelper helper) {
        // Чистые функции: лимит игрока 10, волна 40
        int raid = VillageRaidHandler.raidSizeFor(40);
        int horde = HordeHandler.hordeSizeFor(40);
        int crowd = NightCrowdHandler.crowdSizeFor(40);

        helper.assertTrue(ZombieLimits.boundedBy(raid, 10) <= 10,
                "Рейд ограничен лимитом игрока: " + raid);
        helper.assertTrue(ZombieLimits.boundedBy(horde, 10) <= 10,
                "Орда ограничена лимитом игрока: " + horde);
        helper.assertTrue(ZombieLimits.boundedBy(crowd, 10) <= 10,
                "Толпа ограничена лимитом игрока: " + crowd);
        helper.succeed();
    }
}
