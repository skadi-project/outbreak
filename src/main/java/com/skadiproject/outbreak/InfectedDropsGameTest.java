package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.3.1 (S39.3/S39.4): тесты дополнительного дропа заражённых.
 * Шансы в тестах ставятся в 100 % для детерминированности (правило 19).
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

    /**
     * Заражённая корова при 100 % шансов даёт кожу (1-2) и гнилую плоть
     * (границы 1..1 в тесте = ровно 1) — S39.3.
     */
    @GameTest(template = "empty_test", batch = "s393Drops", timeoutTicks = 200)
    public static void cowDropsLeatherAndRottenFlesh(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] old = setDropConfig(100, 100, 1, 1);
        try {
            var cow = spawnZombie(level, helper, MobOrigins.COW);
            var source = level.damageSources().genericKill();
            cow.hurt(source, Float.MAX_VALUE);
            helper.runAfterDelay(5, () -> {
                try {
                    helper.assertTrue(countDrops(level, cow, net.minecraft.world.item.Items.LEATHER) >= 1,
                            "Заражённая корова роняет кожу");
                    helper.assertTrue(countDrops(level, cow, Items.ROTTEN_FLESH) >= 1,
                            "Заражённая корова роняет гнилую плоть");
                    helper.succeed();
                } catch (RuntimeException e) {
                    helper.fail(e.getMessage());
                } finally {
                    restoreDropConfig(old);
                }
            });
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
    @GameTest(template = "empty_test", batch = "s393Drops", timeoutTicks = 200)
    public static void zombieNoDoubleRottenFlesh(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        int[] old = setDropConfig(100, 100, 1, 1);
        try {
            var zombie = spawnZombie(level, helper, MobOrigins.ZOMBIE);
            long before = countDrops(level, zombie, Items.ROTTEN_FLESH);
            InfectedDrops.dropFor(zombie, level);
            long after = countDrops(level, zombie, Items.ROTTEN_FLESH);
            helper.assertTrue(after == before,
                    "Наш дроп не добавляет гнилую плоть обычному зомби (было "
                            + before + ", стало " + after + ")");
            helper.assertTrue(countDrops(level, zombie, net.minecraft.world.item.Items.LEATHER) == 0,
                    "Заражённый зомби не роняет кожу");
            restoreDropConfig(old);
            helper.succeed();
        } catch (RuntimeException e) {
            restoreDropConfig(old);
            throw e;
        }
    }
}
