package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.3.1 (S39.3/S39.4): тесты дополнительного дропа заражённых.
 * Шансы в тестах ставятся в 100 % для детерминированности (правило 19).
 *
 * <p>Проверка сразу после смерти (без задержки): дроп синхронно возникает
 * в мире при hurt() (диагностика S40.2: immediateDrops=1 во всех прогонах),
 * а окно в несколько тиков позволяет живым зомби соседних батчей подобрать
 * предмет (позиции батчей случайны per-run).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class InfectedDropsGameTest {

    /** Установить 100 % шансы дропа и границы; вернуть прежние значения для восстановления. */
    private static int[] setDropConfig(int extraChance, int fleshChance, int fleshMin, int fleshMax) {
        int[] old = {
                Config.DROPS_EXTRA_CHANCE.get(),
                Config.DROPS_ROTTEN_FLESH_CHANCE.get(),
                Config.DROPS_ROTTEN_FLESH_MIN.get(),
                Config.DROPS_ROTTEN_FLESH_MAX.get()
        };
        Config.DROPS_EXTRA_CHANCE.set(extraChance);
        Config.DROPS_ROTTEN_FLESH_CHANCE.set(fleshChance);
        Config.DROPS_ROTTEN_FLESH_MIN.set(fleshMin);
        Config.DROPS_ROTTEN_FLESH_MAX.set(fleshMax);
        return old;
    }

    private static void restoreDropConfig(int[] old) {
        Config.DROPS_EXTRA_CHANCE.set(old[0]);
        Config.DROPS_ROTTEN_FLESH_CHANCE.set(old[1]);
        Config.DROPS_ROTTEN_FLESH_MIN.set(old[2]);
        Config.DROPS_ROTTEN_FLESH_MAX.set(old[3]);
    }

    private static InfectedZombie spawnZombie(ServerLevel level, GameTestHelper helper, int origin) {
        var zombie = new InfectedZombie(level);
        zombie.setVariantId(ZombieVariants.BASE_ID);
        zombie.setOrigin(origin);
        zombie.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        return zombie;
    }

    private static long countDrops(ServerLevel level, InfectedZombie zombie, net.minecraft.world.item.Item item) {
        return InfectedZombie.droppedItems(level, zombie.getX(), zombie.getY(), zombie.getZ(), 2.0)
                .stream().filter(e -> e.getItem().is(item)).count();
    }

    /** Суммарное число предметов (не стаков) данного материала рядом с зомби. */
    private static int totalItemCount(ServerLevel level, InfectedZombie zombie, net.minecraft.world.item.Item item) {
        return InfectedZombie.droppedItems(level, zombie.getX(), zombie.getY(), zombie.getZ(), 2.0)
                .stream().filter(e -> e.getItem().is(item))
                .mapToInt(e -> e.getItem().getCount()).sum();
    }

    /**
     * Заражённая корова при 100 % шансов даёт кожу (1-2) и гнилую плоть
     * (границы 1..1 в тесте = ровно 1) — S39.3. Проверка сразу после смерти.
     */
    @GameTest(template = "empty_test", batch = "s394Drops", timeoutTicks = 100)
    public static void cowDropsLeatherAndRottenFlesh(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] old = setDropConfig(100, 100, 1, 1);
        try {
            var cow = spawnZombie(level, helper, MobOrigins.COW);
            var source = level.damageSources().genericKill();
            cow.hurt(source, Float.MAX_VALUE);
            long leather = countDrops(level, cow, net.minecraft.world.item.Items.LEATHER);
            long flesh = countDrops(level, cow, Items.ROTTEN_FLESH);
            cow.discard();
            restoreDropConfig(old);
            helper.assertTrue(leather >= 1, "Заражённая корова роняет кожу (найдено " + leather + ")");
            helper.assertTrue(flesh >= 1, "Заражённая корова роняет гнилую плоть (найдено " + flesh + ")");
            helper.succeed();
        } catch (RuntimeException e) {
            restoreDropConfig(old);
            throw e;
        }
    }

    /**
     * Обычный заражённый зомби (origin zombie) не получает вторую гнилую
     * плоть: наш бросок только для origin 21-30 (д3). Прямой вызов
     * {@link InfectedDrops#dropFor} по живому зомби при 100 % шансов —
     * детерминированно, без зависимости от ванильной таблицы (её гнилая
     * плоть 0-2 — не наш дроп).
     */
    @GameTest(template = "empty_test", batch = "s394Drops", timeoutTicks = 100)
    public static void zombieNoDoubleRottenFlesh(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] old = setDropConfig(100, 100, 1, 1);
        try {
            var zombie = spawnZombie(level, helper, MobOrigins.ZOMBIE);
            long before = countDrops(level, zombie, Items.ROTTEN_FLESH);
            InfectedDrops.dropFor(zombie, level);
            long after = countDrops(level, zombie, Items.ROTTEN_FLESH);
            // Живой зомби из теста не покидает структуру: общие сущности
            // мира роняют световые массивы чужих батчей (см. ZombiePerfGameTest)
            zombie.discard();
            restoreDropConfig(old);
            helper.assertTrue(after == before,
                    "Наш дроп не добавляет гнилую плоть обычному зомби (было "
                            + before + ", стало " + after + ")");
            helper.assertTrue(countDrops(level, zombie, net.minecraft.world.item.Items.LEATHER) == 0,
                    "Заражённый зомби не роняет кожу");
            helper.assertTrue(countDrops(level, zombie, net.minecraft.world.item.Items.STRING) == 0,
                    "Заражённый зомби не роняет нити");
            helper.assertTrue(countDrops(level, zombie, net.minecraft.world.item.Items.FEATHER) == 0,
                    "Заражённый зомби не роняет перо");
            helper.succeed();
        } catch (RuntimeException e) {
            restoreDropConfig(old);
            throw e;
        }
    }

    /**
     * Заражённый паук при 100 % шансе роняет нити — S39.4 (материал
     * обновлён указанием человека 2026-12-08: нити вместо паутины).
     */
    @GameTest(template = "empty_test", batch = "s394Drops", timeoutTicks = 100)
    public static void spiderDropsString(GameTestHelper helper) {
        deathDropTest(helper, MobOrigins.SPIDER, net.minecraft.world.item.Items.STRING,
                "Заражённый паук роняет нити");
    }

    @GameTest(template = "empty_test", batch = "s394Drops")
    public static void skeletonDropsOneBone(GameTestHelper helper) {
        assertOriginDeathDrops(helper, MobOrigins.SKELETON, 1, 0, 0);
    }

    @GameTest(template = "empty_test", batch = "s394Drops")
    public static void spiderDropsOneEyeAlongsideString(GameTestHelper helper) {
        assertOriginDeathDrops(helper, MobOrigins.SPIDER, 0, 1, Config.DROPS_STRING_COUNT.get());
    }

    @GameTest(template = "empty_test", batch = "s394Drops")
    public static void ordinaryZombieDoesNotDropBoneOrEye(GameTestHelper helper) {
        assertOriginDeathDrops(helper, MobOrigins.ZOMBIE, 0, 0, 0);
    }

    @GameTest(template = "empty_test", batch = "s394Drops")
    public static void newDropsRespectRestrictions(GameTestHelper helper) {
        var level = helper.getLevel();
        int[] old = setDropConfig(100, 100, 1, 1);
        boolean oldEnabled = Config.DROPS_ENABLED.get();
        var boss = spawnZombie(level, helper, MobOrigins.SKELETON);
        var doublePlayer = spawnZombie(level, helper, MobOrigins.SPIDER);
        var skeleton = spawnZombie(level, helper, MobOrigins.SKELETON);
        var spider = spawnZombie(level, helper, MobOrigins.CAVE_SPIDER);
        try {
            Config.DROPS_ENABLED.set(true);
            boss.setBossRound(1);
            doublePlayer.setPlayerOwner(java.util.UUID.randomUUID(), "Test");
            InfectedDrops.dropFor(boss, level);
            InfectedDrops.dropFor(doublePlayer, level);
            assertNoNewDrops(helper, skeleton, "босс и двойник");

            Config.DROPS_ENABLED.set(false);
            InfectedDrops.dropFor(skeleton, level);
            InfectedDrops.dropFor(spider, level);
            assertNoNewDrops(helper, skeleton, "drops.enabled=false");

            Config.DROPS_ENABLED.set(true);
            Config.DROPS_EXTRA_CHANCE.set(0);
            InfectedDrops.dropFor(skeleton, level);
            InfectedDrops.dropFor(spider, level);
            assertNoNewDrops(helper, skeleton, "drops.extraChance=0");
        } finally {
            boss.discard();
            doublePlayer.discard();
            skeleton.discard();
            spider.discard();
            Config.DROPS_ENABLED.set(oldEnabled);
            restoreDropConfig(old);
        }
        helper.succeed();
    }

    private static void assertNoNewDrops(GameTestHelper helper, InfectedZombie reference, String condition) {
        var level = helper.getLevel();
        helper.assertTrue(countDrops(level, reference, Items.BONE) == 0
                        && countDrops(level, reference, Items.SPIDER_EYE) == 0,
                "Кость и глаз не должны выпадать: " + condition);
    }

    private static void assertOriginDeathDrops(GameTestHelper helper, int origin,
            int bones, int eyes, int strings) {
        ServerLevel level = helper.getLevel();
        int[] old = setDropConfig(100, 100, 1, 1);
        int oldBones = Config.DROPS_BONE_COUNT.get();
        int oldEyes = Config.DROPS_SPIDER_EYE_COUNT.get();
        var zombie = spawnZombie(level, helper, origin);
        try {
            Config.DROPS_BONE_COUNT.set(1);
            Config.DROPS_SPIDER_EYE_COUNT.set(1);
            zombie.hurt(level.damageSources().genericKill(), Float.MAX_VALUE);
            helper.assertTrue(totalItemCount(level, zombie, Items.BONE) == bones, "Неверное число костей");
            helper.assertTrue(totalItemCount(level, zombie, Items.SPIDER_EYE) == eyes, "Неверное число паучьих глаз");
            helper.assertTrue(totalItemCount(level, zombie, Items.STRING) == strings, "Неверное число нитей");
            helper.assertTrue(totalItemCount(level, zombie, Items.COBWEB) == 0, "Блок паутины не должен выпадать");
        } finally {
            zombie.discard();
            Config.DROPS_BONE_COUNT.set(oldBones);
            Config.DROPS_SPIDER_EYE_COUNT.set(oldEyes);
            restoreDropConfig(old);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s394Drops", timeoutTicks = 100)
    public static void caveSpiderDropsEyeAlongsideString(GameTestHelper helper) {
        assertOriginDeathDrops(helper, MobOrigins.CAVE_SPIDER, 0, 1, Config.DROPS_STRING_COUNT.get());
    }

    /** Заражённая курица при 100 % шансе роняет перо — S39.4 (указание человека). */
    @GameTest(template = "empty_test", batch = "s394Drops", timeoutTicks = 100)
    public static void chickenDropsFeather(GameTestHelper helper) {
        deathDropTest(helper, MobOrigins.CHICKEN, net.minecraft.world.item.Items.FEATHER,
                "Заражённая курица роняет перо");
    }

    /** Заражённая овца при 100 % шансе роняет белую шерсть — S39.4 (д2). */
    @GameTest(template = "empty_test", batch = "s394Drops", timeoutTicks = 100)
    public static void sheepDropsWool(GameTestHelper helper) {
        deathDropTest(helper, MobOrigins.SHEEP, net.minecraft.world.item.Items.WHITE_WOOL,
                "Заражённая овца роняет шерсть");
    }

    /**
     * Заражённый кролик при 100 % шансе роняет кроличью лапку (ровно 1) —
     * S39.4 (указание человека).
     */
    @GameTest(template = "empty_test", batch = "s394Drops", timeoutTicks = 100)
    public static void rabbitDropsRabbitFoot(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] old = setDropConfig(100, 100, 1, 1);
        try {
            var rabbit = spawnZombie(level, helper, MobOrigins.RABBIT);
            var source = level.damageSources().genericKill();
            rabbit.hurt(source, Float.MAX_VALUE);
            long stacks = countDrops(level, rabbit, net.minecraft.world.item.Items.RABBIT_FOOT);
            int total = totalItemCount(level, rabbit, net.minecraft.world.item.Items.RABBIT_FOOT);
            rabbit.discard();
            restoreDropConfig(old);
            helper.assertTrue(stacks == 1,
                    "Заражённый кролик роняет кроличью лапку (одна стака), а стаков: " + stacks);
            helper.assertTrue(total == 1,
                    "Кролик даёт ровно rabbitFootCount лапки, а получено " + total);
            helper.succeed();
        } catch (RuntimeException e) {
            restoreDropConfig(old);
            throw e;
        }
    }

    /**
     * Выключенный {@code drops.enabled} отключает и материал, и гнилую
     * плоть — S39.4. Тесты батча делят глобальный конфиг, а их старты
     * могут быть разнесены по тикам: setupTicks уводит выключение за
     * пределы смертей всех остальных тестов батча.
     */
    @GameTest(template = "empty_test", batch = "s394Drops", timeoutTicks = 300, setupTicks = 100)
    public static void disabledDropsDropNothing(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] old = setDropConfig(100, 100, 1, 1);
        boolean oldEnabled = Config.DROPS_ENABLED.get();
        Config.DROPS_ENABLED.set(false);
        try {
            var cow = spawnZombie(level, helper, MobOrigins.COW);
            var source = level.damageSources().genericKill();
            cow.hurt(source, Float.MAX_VALUE);
            long leather = countDrops(level, cow, net.minecraft.world.item.Items.LEATHER);
            long flesh = countDrops(level, cow, Items.ROTTEN_FLESH);
            long string = countDrops(level, cow, net.minecraft.world.item.Items.STRING);
            cow.discard();
            Config.DROPS_ENABLED.set(oldEnabled);
            restoreDropConfig(old);
            helper.assertTrue(leather == 0,
                    "При drops.enabled=false корова не роняет кожу (найдено " + leather + ")");
            helper.assertTrue(flesh == 0,
                    "При drops.enabled=false корова не роняет гнилую плоть (найдено " + flesh + ")");
            helper.assertTrue(string == 0,
                    "Дроп не появляется у носителей не из таблицы");
            helper.succeed();
        } catch (RuntimeException e) {
            Config.DROPS_ENABLED.set(oldEnabled);
            restoreDropConfig(old);
            throw e;
        }
    }

    /**
     * Таблица дополнительного дропа (замена юнит-теста, допущение 24):
     * код → предмет и границы числа; коды вне таблицы — null.
     */
    @GameTest(template = "empty_test", batch = "s394Drops")
    public static void dropTableMapsCodesToItems(GameTestHelper helper) {
        var expected = new int[][] {
                { MobOrigins.SKELETON, 1, 1 },
                { MobOrigins.SPIDER, 1, 1 },
                { MobOrigins.CAVE_SPIDER, 1, 1 },
                { MobOrigins.COW, 1, 2 },
                { MobOrigins.HORSE, 1, 2 },
                { MobOrigins.RABBIT, 1, 1 },
                { MobOrigins.CHICKEN, 1, 1 },
                { MobOrigins.SHEEP, 1, 2 }
        };
        for (int[] row : expected) {
            var item = InfectedDrops.itemFor(row[0]);
            helper.assertTrue(item != null, "Код " + row[0] + " имеет материал в таблице");
            int[] bounds = InfectedDrops.boundsFor(row[0]);
            helper.assertTrue(bounds != null && bounds[0] == row[1] && bounds[1] == row[2],
                    "Границы кода " + row[0] + ": ожидалось [" + row[1] + "," + row[2]
                            + "], получено " + java.util.Arrays.toString(bounds));
        }
        for (int absent : new int[] { MobOrigins.ZOMBIE, MobOrigins.VILLAGER, MobOrigins.PIG,
                MobOrigins.ENDERMAN, 0, 12, 27, 30 }) {
            helper.assertTrue(InfectedDrops.itemFor(absent) == null,
                    "Код " + absent + " не в таблице дополнительного дропа");
            helper.assertTrue(InfectedDrops.boundsFor(absent) == null,
                    "У кода " + absent + " нет границ");
        }
        helper.succeed();
    }

    /** S76.2 (владелец): заражённая коза (origin GOAT) роняет козий рог маленьким шансом (10%). */
    @GameTest(template = "empty_test", batch = "s762GoatHornDrop")
    public static void infectedGoatDropsGoatHornRarely(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var zombie = spawnZombie(level, helper, MobOrigins.GOAT);
        int dropped = 0;
        for (int i = 0; i < 200; i++) {
            InfectedDrops.dropFor(zombie, level);
        }
        long horns = countDrops(level, zombie, Items.GOAT_HORN);
        zombie.discard();
        helper.assertTrue(horns >= 1 && horns < 200, "Коза должна редко (10%) дропать козий рог: " + horns);
        helper.succeed();
    }

    /** Общий каркас теста смерти: спавн, урон, немедленная проверка дропа. */
    private static void deathDropTest(GameTestHelper helper, int origin,
            net.minecraft.world.item.Item item, String message) {
        ServerLevel level = helper.getLevel();
        int[] old = setDropConfig(100, 100, 1, 1);
        try {
            var zombie = spawnZombie(level, helper, origin);
            var source = level.damageSources().genericKill();
            zombie.hurt(source, Float.MAX_VALUE);
            long found = countDrops(level, zombie, item);
            zombie.discard();
            restoreDropConfig(old);
            helper.assertTrue(found >= 1, message + " (найдено " + found + ")");
            helper.succeed();
        } catch (RuntimeException e) {
            restoreDropConfig(old);
            throw e;
        }
    }
}
