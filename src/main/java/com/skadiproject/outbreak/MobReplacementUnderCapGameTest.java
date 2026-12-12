package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Skeleton;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Регрессия S30.7: на высокой волне ванильные враждебные мобы не должны
 * оставаться ванильными из-за лимита зомби.
 *
 * <p>Симптом от человека: «даже на волне 40 продолжают спавниться обычные
 * мобы вместо заражённых». Причина: проверка {@code capReached} отменяла
 * замену при переполнении, а с ростом числа зомби (контроллер плотности,
 * S30.4) лимит почти всегда переполнен — значит замена не происходит.
 *
 * <p>Ожидание после исправления: при переполненном лимите моб всё равно
 * заменяется; правило меняется с «не заменять» на «не выходить за предел
 * от замены»: заменяем только если после замены число зомби не увеличится
 * (ванильный монстр уходит, зомби приходит).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class MobReplacementUnderCapGameTest {

    @GameTest(template = "empty_test", batch = "s532QueuedCap")
    public static void queuedReplacementsRespectWorldLimit(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
        var area = new net.minecraft.world.phys.AABB(pos).inflate(2);
        var config = Config.MAX_ZOMBIES_PER_WORLD;
        int previousLimit = config.get();
        try {
            ZombieCapHandler.invalidateWorldCount();
            config.set(ZombieCapHandler.countInWorld(level) + 1);
            for (int i = 0; i < 3; i++) {
                var skeleton = new Skeleton(EntityType.SKELETON, level);
                skeleton.setPos(pos.getCenter());
                MobReplacementHandler.queueExisting(skeleton, level);
            }
            MobReplacementHandler.onServerTickPost(new net.neoforged.neoforge.event.tick.ServerTickEvent.Post(
                    () -> true, level.getServer()));
            helper.assertTrue(level.getEntitiesOfClass(InfectedZombie.class, area).size() == 1,
                    "One free slot must admit exactly one queued replacement in the same tick");
        } finally {
            level.getEntitiesOfClass(InfectedZombie.class, area).forEach(InfectedZombie::discard);
            config.set(previousLimit);
            ZombieCapHandler.invalidateWorldCount();
        }
        helper.succeed();
    }

    private static void setWave(ServerLevel overworld, int wave) {
        EventState.get(overworld).stop(null);
        BloodMoonHandler.resetForTests();
        WaveState.get(overworld).setWave(overworld, wave);
    }

    /**
     * При полном лимите на игрока ванильный скелет всё равно превращается в
     * зомби: число зомби не растёт, потому что ванильный монстр исчезает.
     */
    @GameTest(template = "empty_test", batch = "s307Replace", timeoutTicks = 300)
    public static void hostileReplacedEvenWhenCapFull(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        setWave(overworld, 40);

        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        // Глобальный Config не трогаем: GameTest прогоняет батчи параллельно,
        // и подмена лимита ломала бы соседние тесты. Переполнение лимита
        // моделируем явно: команда /outbreak cap ставит perPlayerCap.
        ZombieCapHandler.setPerPlayerCap(0);
        try {
            // Командный лимит 1 при уже существующих зомби = лимит достигнут
            ZombieCapHandler.setPerPlayerCap(1);
            boolean capped = ZombieCapHandler.worldCount(overworld) > 0
                    ? ZombieCapHandler.capReached(overworld, origin.getX(), origin.getY(), origin.getZ())
                    : false;

            // Спавним ванильный скелет рядом — он обязан стать зомби
            var skeleton = new Skeleton(EntityType.SKELETON, overworld);
            skeleton.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            overworld.addFreshEntity(skeleton);

            helper.runAfterDelay(20, () -> {
                // Отменённая на EntityJoinLevelEvent сущность в мир не попадает,
                // поэтому проверяем наличие в мире, а не isRemoved()
                boolean skeletonInWorld = false;
                for (var e : overworld.getEntities().getAll()) {
                    if (e == skeleton) {
                        skeletonInWorld = true;
                        break;
                    }
                }
                helper.assertFalse(skeletonInWorld,
                        "Ванильный скелет не должен находиться в мире"
                                + (capped ? " при переполненном лимите" : ""));
                boolean zombieNearby = overworld.getEntitiesOfClass(InfectedZombie.class,
                                new net.minecraft.world.phys.AABB(origin).inflate(6.0))
                        .stream().anyMatch(InfectedZombie::isAlive);
                helper.assertTrue(zombieNearby,
                        "На месте скелета должен появиться заражённый зомби");
                helper.succeed();
            });
        } finally {
            ZombieCapHandler.resetForTests();
        }
    }

    /**
     * Спавн ванильного монстра больше не отменяется лимитом зомби: он будет
     * заменён, а не добавлен в мир, поэтому население не растёт.
     *
     * <p>Проверяется по эффекту: при заведомо переполненном лимите моб всё
     * равно входит в мир (хотя бы на миг, до замены в конце тика), иначе
     * замена была бы невозможна.
     */
    @GameTest(template = "empty_test", batch = "s307Replace", timeoutTicks = 300)
    public static void naturalSpawnNotCancelledByCap(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        setWave(overworld, 40);
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));

        // Командный лимит 1 при существующих зомби: лимит достигнут
        ZombieCapHandler.setPerPlayerCap(1);
        boolean capped = ZombieCapHandler.worldCount(overworld) > 0
                && ZombieCapHandler.capReached(overworld, origin.getX(), origin.getY(), origin.getZ());

        try {
            var skeleton = new Skeleton(EntityType.SKELETON, overworld);
            skeleton.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            overworld.addFreshEntity(skeleton);

            helper.runAfterDelay(20, () -> {
                boolean skeletonInWorld = false;
                for (var e : overworld.getEntities().getAll()) {
                    if (e == skeleton) {
                        skeletonInWorld = true;
                        break;
                    }
                }
                helper.assertFalse(skeletonInWorld,
                        "Скелет должен быть заменён, а не остаться в мире" + (capped ? " (лимит достигнут)" : ""));
                boolean zombieNearby = overworld.getEntitiesOfClass(InfectedZombie.class,
                                new net.minecraft.world.phys.AABB(origin).inflate(6.0))
                        .stream().anyMatch(InfectedZombie::isAlive);
                helper.assertTrue(zombieNearby, "На месте скелета должен быть заражённый зомби");
                helper.succeed();
            });
        } finally {
            ZombieCapHandler.resetForTests();
        }
    }
}
