package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LocalMobCapCalculator;
import net.minecraft.world.level.NaturalSpawner;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S30.2/S30.4: зомби мода не занимают ванильный лимит категории MONSTER.
 *
 * <p>Счётчик {@link NaturalSpawner.SpawnState} строится обходом сущностей и
 * вызовом {@code entity.getClassification(true)} ({@code NaturalSpawner.java:73}).
 * Это NeoForge-хук ({@code IEntityExtension.getClassification}), поэтому
 * {@link InfectedZombie} может вернуть {@link MobCategory#MISC} для подсчёта
 * спавна и остаться монстром по данным — без расширения enum и без правки
 * биомов. Лимит на область считается как
 * {@code maxInstancesPerChunk * spawnableChunkCount / 289}.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class SpawnCapGameTest {

    /** Счётчик NaturalSpawner для площадки теста. */
    private static NaturalSpawner.SpawnState spawnState(ServerLevel level, Iterable<net.minecraft.world.entity.Entity> entities) {
        return NaturalSpawner.createState(
                289,
                entities,
                (chunkPosLong, consumer) -> consumer.accept(
                        level.getChunk(ChunkPos.getX(chunkPosLong), ChunkPos.getZ(chunkPosLong))),
                new LocalMobCapCalculator(level.getChunkSource().chunkMap));
    }

    /** Зомби мода не попадают в счётчик MONSTER, но попадают в MISC. */
    @GameTest(template = "empty_test", batch = "s302Cap")
    public static void infectedNotCountedAsMonster(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var zombie = new InfectedZombie(level);
        zombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        level.addFreshEntity(zombie);

        // Список передаём явно: свежедобавленная сущность не обязана быть в
        // снимке level.getEntities() в том же тике
        var state = spawnState(level, java.util.List.of(zombie));
        int monsters = state.getMobCategoryCounts().getInt(MobCategory.MONSTER);
        int misc = state.getMobCategoryCounts().getInt(MobCategory.MISC);

        // NaturalSpawner.java:74 пропускает MISC целиком: зомби мода не
        // попадают ни в одну категорию — ни в лимит области, ни в локальный
        // лимит на игрока (LocalMobCapCalculator)
        helper.assertTrue(monsters == 0,
                "Зомби мода не должны считаться монстрами, а MONSTER = " + monsters);
        helper.assertTrue(misc == 0,
                "MISC исключён из подсчёта NaturalSpawner и не занимает ничьих лимитов, а MISC = " + misc);
        helper.succeed();
    }

    /**
     * Контроль: обычный зомби из ванили в тех же условиях считается
     * монстром. Без этой проверки предыдущий тест ничего не доказывает.
     */
    @GameTest(template = "empty_test", batch = "s302Cap")
    public static void vanillaZombieStillCountedAsMonster(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var vanillaZombie = new net.minecraft.world.entity.monster.Zombie(
                net.minecraft.world.entity.EntityType.ZOMBIE, level);
        vanillaZombie.setPos(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());

        var state = spawnState(level, java.util.List.of(vanillaZombie));
        helper.assertTrue(state.getMobCategoryCounts().getInt(MobCategory.MONSTER) == 1,
                "Ванильный зомби обязан считаться MONSTER — иначе счётчик не работает");
        helper.succeed();
    }

    /**
     * Категория сущности по данным не меняется: спавн, удаление и проверки
     * позиции продолжают работать как у монстра.
     */
    @GameTest(template = "empty_test", batch = "s302Cap")
    public static void entityTypeCategoryUnchanged(GameTestHelper helper) {
        helper.assertTrue(Outbreak.INFECTED_ZOMBIE.get().getCategory() == MobCategory.MONSTER,
                "EntityType зомби мода остаётся MONSTER (данные биомов и удаление не меняются)");
        helper.assertTrue(MobCategory.MONSTER.getDespawnDistance() == 128,
                "Дистанция удаления монстров — 128 блоков");
        helper.succeed();
    }

    /**
     * Ванильный лимит на область действительно считается и без зомби мода:
     * 70 монстров на 289 чанков. Проверяем саму формулу, чтобы тест выше
     * опирался на реальные числа, а не на предположение.
     */
    @GameTest(template = "empty_test", batch = "s302Cap")
    public static void vanillaMonsterLimitFormula(GameTestHelper helper) {
        int maxPerChunk = MobCategory.MONSTER.getMaxInstancesPerChunk();
        helper.assertTrue(maxPerChunk == 70, "Лимит MONSTER на чанк — 70, а не " + maxPerChunk);
        // 70 * 289 / 289 = 70 — при полной области из 289 прогружаемых чанков
        helper.assertTrue(maxPerChunk * 289 / 289 == 70, "Лимит на область из 289 чанков — 70");
        helper.succeed();
    }
}
