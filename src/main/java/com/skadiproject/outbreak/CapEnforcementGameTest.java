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
 * Регрессия S30.7 (вторая итерация): {@code /outbreak cap} обязан
 * ограничивать число зомби.
 *
 * <p>Симптом от человека: «команда cap не меняет количество зомби у игрока,
 * они продолжают спавниться». Причина: исправление «на высокой волне
 * спавнятся обычные мобы» убрало проверку лимита из пути естественного
 * спавна целиком — мобы спавнились без ограничений и все превращались в
 * зомби.
 *
 * <p>Правильная логика: при переполненном лимите ванильный моб не остаётся
 * в мире (иначе симптом «обычные мобы») и не превращается в зомби (иначе
 * «cap не работает»). Он просто не входит в мир.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class CapEnforcementGameTest {

    private static void setWave(ServerLevel overworld, int wave) {
        EventState.get(overworld).stop(null);
        BloodMoonHandler.resetForTests();
        WaveState.get(overworld).setWave(overworld, wave);
    }

    /**
     * При достигнутом лимите новый ванильный монстр не входит в мир.
     *
     * <p>Проверяется на уровне решений: {@code FinalizeSpawnEvent} отменяется
     * при {@code capExceeded}, а {@code capExceeded} строится на чистой
     * {@link ZombieCapHandler#exceeds}. Путь через {@code capReached} в тесте
     * недоступен: он считает зомби у игроков из {@code level.players()}, а
     * мок-игрок GameTest туда не попадает.
     */
    @GameTest(template = "empty_test", batch = "s307Cap", timeoutTicks = 300)
    public static void spawnBlockedAtCap(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        setWave(overworld, 1);
        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));

        ZombieCapHandler.setPerPlayerCap(1);
        try {
            // Лимит 1, у игрока уже 1 зомби -> спавн должен быть заблокирован
            helper.assertTrue(ZombieCapHandler.exceeds(overworld, 0, 1,
                            origin.getX(), origin.getY(), origin.getZ(), null),
                    "Лимит 1 при одном зомби у игрока должен быть достигнут");

            // Лимит 1, у игрока 0 зомби -> спавн разрешён
            helper.assertFalse(ZombieCapHandler.exceeds(overworld, 0, 0,
                            origin.getX(), origin.getY(), origin.getZ(), null),
                    "При нуле зомби у игрока и лимите 1 спавн разрешён");

            // «Без лимита» = 0 и в конфиге, и в команде (S30.7: командное
            // значение перекрывает конфиг, поэтому нужно снять оба)
            ZombieCapHandler.setPerPlayerCap(0);
            int oldConfig = Config.MAX_ZOMBIES_PER_PLAYER.get();
            try {
                Config.MAX_ZOMBIES_PER_PLAYER.set(0);
                helper.assertFalse(ZombieCapHandler.exceeds(overworld, 0, 10_000,
                                origin.getX(), origin.getY(), origin.getZ(), null),
                        "Лимит 0 = без ограничения: даже 10000 зомби не блокируют спавн");
            } finally {
                Config.MAX_ZOMBIES_PER_PLAYER.set(oldConfig);
            }
        } finally {
            ZombieCapHandler.resetForTests();
        }
        helper.succeed();
    }

    /**
     * Ниже лимита замена работает как раньше: моб превращается в зомби,
     * лимит соблюдается по числу зомби.
     */
    @GameTest(template = "empty_test", batch = "s307Cap", timeoutTicks = 300)
    public static void spawnAllowedBelowCap(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        setWave(overworld, 1);

        BlockPos origin = helper.absolutePos(new BlockPos(2, 1, 2));
        ZombieCapHandler.setPerPlayerCap(50);
        try {
            var skeleton = new Skeleton(EntityType.SKELETON, overworld);
            skeleton.setPos(origin.getX() + 0.5, origin.getY(), origin.getZ() + 0.5);
            overworld.addFreshEntity(skeleton);

            helper.runAfterDelay(20, () -> {
                boolean zombieNearby = overworld.getEntitiesOfClass(InfectedZombie.class,
                                new net.minecraft.world.phys.AABB(origin).inflate(6.0))
                        .stream().anyMatch(InfectedZombie::isAlive);
                helper.assertTrue(zombieNearby,
                        "Ниже лимита скелет должен превратиться в зомби");
                helper.succeed();
            });
        } finally {
            ZombieCapHandler.resetForTests();
        }
    }

    /**
     * Значение из {@code /outbreak cap} ограничивает спавн: при лимите 5
     * доспавн не больше 5, при отсутствии лимита — больше.
     *
     * <p>S30.7: лимит режет бюджет спавна, а не расчёт цели. Цель — сколько
     * зомби хочет контроллер по волне, и она от лимита не зависит.
     */
    @GameTest(template = "empty_test", batch = "s307Cap")
    public static void commandCapNarrowsDensityTarget(GameTestHelper helper) {
        int target = ZombieDensityController.nighttimeTarget(80, 0, 1, 100, 100);
        helper.assertTrue(target > 5,
                "Цель по волне не зависит от лимита: " + target);
        helper.assertTrue(ZombieLimits.boundedBy(target, 5) == 5,
                "Доспавн при лимите 5 равен 5, а не " + ZombieLimits.boundedBy(target, 5));
        // «Без лимита» — это budgetOrUnlimited(0), а не голый 0
        // (0 как бюджет = ноль, это разные вещи)
        int unlimited = ZombieLimits.boundedBy(target, ZombieLimits.budgetOrUnlimited(0));
        helper.assertTrue(unlimited > 5,
                "Без лимита доспавн больше 5, а " + unlimited);
        helper.succeed();
    }
}
