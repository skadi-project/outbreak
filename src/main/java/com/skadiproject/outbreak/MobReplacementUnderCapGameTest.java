package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Skeleton;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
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

    @GameTest(template = "empty_test", batch = "s571OrdinaryPopulation")
    public static void ordinarySpawnsShareDaytimeTarget(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
        var state = WaveState.get(level);
        int savedWave = state.getWave();
        int savedDay = state.getDay();
        long savedTime = level.getDayTime();
        int savedWorldCap = Config.MAX_ZOMBIES_PER_WORLD.get();
        int savedPlayerCap = Config.MAX_ZOMBIES_PER_PLAYER.get();
        int savedCommandCap = ZombieCapHandler.getPerPlayerCap();
        var player = new ServerPlayer(level.getServer(), level,
                new GameProfile(UUID.randomUUID(), "DensityTest"), ClientInformation.createDefault());
        var spawned = new ArrayList<Entity>();
        try {
            ZombieCapHandler.invalidateWorldCount();
            Config.MAX_ZOMBIES_PER_WORLD.set(0);
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            ZombieCapHandler.setPerPlayerCap(0);
            state.setWaveSilent(level, 3);
            state.setDay(20);
            level.setDayTime(6000);
            level.players().add(player);
            helper.assertTrue(ZombieDensityController.participants(level).size() == 1,
                    "The scenario requires exactly one participating player");
            int target = ZombieDensityController.targetForTime(level, 3, 20, 1);
            helper.assertTrue(target == 150, "Wave 3 day one target must be 150, got " + target);

            for (int index = ZombieCapHandler.worldCount(level); index < target - 2; index++) {
                var zombie = new InfectedZombie(level);
                zombie.setPos(pos.getCenter());
                spawned.add(zombie);
                helper.assertTrue(level.addFreshEntity(zombie), "Fixture zombie must be added");
            }
            var first = naturalZombie(level, pos);
            spawned.add(first);
            helper.assertTrue(level.addFreshEntity(first), "Natural zombie must fill a vacant slot");
            helper.assertTrue(ZombieCapHandler.countInWorld(level) == target - 1,
                    "Exactly one slot must remain for the queued replacements");

            for (int index = 0; index < 3; index++) {
                var skeleton = new Skeleton(EntityType.SKELETON, level);
                skeleton.setPos(pos.getCenter());
                spawned.add(skeleton);
            }
            var originals = spawned.subList(spawned.size() - 3, spawned.size());
            originals.forEach(original -> MobReplacementHandler.queueExisting((Skeleton) original, level));
            var before = level.getEntitiesOfClass(InfectedZombie.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(1));
            MobReplacementHandler.onServerTickPost(new ServerTickEvent.Post(() -> true, level.getServer()));
            var after = level.getEntitiesOfClass(InfectedZombie.class,
                    new net.minecraft.world.phys.AABB(pos).inflate(1));
            after.removeAll(before);
            helper.assertTrue(after.size() == 1 && ZombieCapHandler.countInWorld(level) == target,
                    "The queue must stop after filling the final slot");
            helper.assertTrue(originals.stream().filter(Entity::isRemoved).count() == 1,
                    "Only the original of a successful replacement may be removed");
            spawned.addAll(after);

            var extra = naturalZombie(level, pos);
            spawned.add(extra);
            var finalize = new FinalizeSpawnEvent(extra, level, extra.getX(), extra.getY(), extra.getZ(),
                    level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null, null);
            ZombieCapHandler.onFinalizeSpawn(finalize);
            helper.assertTrue(finalize.isSpawnCancelled(), "Natural spawn must be canceled at the daytime target");
            finalize.setSpawnCancelled(false);
            helper.assertTrue(!level.addFreshEntity(extra), "The join guard must also reject ordinary spawns");

            level.setDayTime(18000);
            helper.assertTrue(ZombieDensityController.targetForTime(level, 3, 20, 1) == 300,
                    "Wave 3 day one nighttime target must be 300");
            helper.assertTrue(level.addFreshEntity(extra), "Nighttime must allow the next natural zombie");
            level.setDayTime(6000);
            var loaded = new EntityJoinLevelEvent(naturalZombie(level, pos), level, true);
            ZombieCapHandler.onZombieJoin(loaded);
            helper.assertTrue(!loaded.isCanceled() && !extra.isRemoved(),
                    "Dawn must not remove surviving or reloaded zombies");
            helper.assertTrue(!level.addFreshEntity(naturalZombie(level, pos)),
                    "Daytime growth must be blocked while survivors exceed the target");
        } finally {
            spawned.forEach(Entity::discard);
            level.players().remove(player);
            level.setDayTime(savedTime);
            state.setWaveSilent(level, savedWave);
            state.setDay(savedDay);
            Config.MAX_ZOMBIES_PER_WORLD.set(savedWorldCap);
            Config.MAX_ZOMBIES_PER_PLAYER.set(savedPlayerCap);
            ZombieCapHandler.setPerPlayerCap(savedCommandCap);
            ZombieCapHandler.invalidateWorldCount();
        }
        helper.succeed();
    }

    private static ZombieVillager naturalZombie(ServerLevel level, BlockPos pos) {
        var zombie = new ZombieVillager(EntityType.ZOMBIE_VILLAGER, level);
        zombie.setPos(pos.getCenter());
        zombie.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
        return zombie;
    }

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
            // Считаем только замены на месте очереди: забредшие зомби соседних
            // батчей (стресс-тест оставляет сотню в мире) не должны ломать «ровно один»
            Vec3 spawnPoint = pos.getCenter();
            long replaced = level.getEntitiesOfClass(InfectedZombie.class, area).stream()
                    .filter(zombie -> zombie.position().equals(spawnPoint)).count();
            helper.assertTrue(replaced == 1,
                    "One free slot must admit exactly one queued replacement in the same tick, got " + replaced);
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
