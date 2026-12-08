package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.3.1 (S40.2): тесты лечения заражённого моба антидотом
 * ({@link AntidoteHandler#cureInfectedZombie} и {@code tryCureMob}).
 *
 * <p>Мок-игрок не ServerPlayer (заметка об API), поэтому расход шприца
 * проверяется через {@link AntidoteHandler#tryCureMob} напрямую.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class AntidoteCureGameTest {

    private static InfectedZombie spawnInfected(ServerLevel level, GameTestHelper helper, int origin) {
        var zombie = new InfectedZombie(level);
        zombie.setVariantId(ZombieVariants.BASE_ID);
        zombie.setOrigin(origin);
        zombie.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        level.addFreshEntity(zombie);
        return zombie;
    }

    /**
     * Волна 0 на время СИНХРОННОЙ логики теста: вылеченные ванильные мобы
     * (корова, житель, ванильный зомби) при addFreshEntity не попадают в
     * обработчик замены (он гейтится волной). Вся логика лечения
     * синхронна (тик 0), поэтому волну нужно ВОССТАНОВИТЬ до конца теста —
     * иначе параллельные тесты, читающие волну (например, зов крикуна),
     * получают 0 и падают в зависимости от порядка тика.
     */
    private static int savedWave;

    private static void prepareWorld(ServerLevel level) {
        savedWave = WaveState.get(level).getWave();
        WaveState.get(level).setWaveSilent(level, 0);
    }

    private static void restoreWorld(ServerLevel level) {
        WaveState.get(level).setWaveSilent(level, savedWave);
    }

    private static long carriedNear(ServerLevel level, InfectedZombie zombie, net.minecraft.world.item.Item item) {
        return InfectedZombie.droppedItems(level, zombie.getX(), zombie.getY(), zombie.getZ(), 2.0)
                .stream().filter(e -> e.getItem().is(item)).count();
    }

    /**
     * Каждый код носителя с известным типом лечится в соответствующий тип
     * моба (коды 1-11 и 21-26); вылеченный моб получает иммунитет (д8).
     */
    @GameTest(template = "empty_test", batch = "s402Cure", timeoutTicks = 300)
    public static void eachKnownCodeCuresToOriginalType(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareWorld(level);
        try {
            for (int code = 1; code <= 30; code++) {
                var expected = MobOrigins.typeFor(code);
                if (expected == null) {
                    continue; // неизвестные коды (0, 12-20, 27-30) — лечение не применимо
                }
                var zombie = spawnInfected(level, helper, code);
                var cured = AntidoteHandler.cureInfectedZombie(zombie);
                helper.assertTrue(cured != null, "Код " + code + " (" + expected.toShortString() + ") лечится");
                helper.assertTrue(cured.getType() == expected,
                        "Код " + code + " лечится в " + expected.toShortString() + ", а получилось "
                                + cured.getType().toShortString());
                helper.assertTrue(zombie.isRemoved(), "Исходный зомби удалён после лечения");
                helper.assertTrue(InfectionImmunity.has(cured),
                        "Вылеченному мобу (код " + code + ") выдан иммунитет");
                cured.discard();
            }
        } finally {
            restoreWorld(level);
        }
        helper.succeed();
    }

    /**
     * Неизвестный код носителя (0, 12-20, 27-30) не лечится.
     */
    @GameTest(template = "empty_test", batch = "s402Cure")
    public static void unknownOriginNotCured(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareWorld(level);
        try {
            int[] unknown = { 0, 12, 15, 20, 27, 28, 29, 30 };
            for (int code : unknown) {
                var zombie = spawnInfected(level, helper, code);
                var cured = AntidoteHandler.cureInfectedZombie(zombie);
                helper.assertTrue(cured == null, "Код " + code + " не должен лечиться (тип неизвестен)");
                helper.assertTrue(!zombie.isRemoved(), "Зомби с неизвестным кодом остался в мире");
                zombie.discard();
            }
        } finally {
            restoreWorld(level);
        }
        helper.succeed();
    }

    /**
     * Босс (вариант из цикла боссов, усиленный круг) и двойник игрока не
     * лечатся, шприц не расходуется (правило 13, д4).
     */
    @GameTest(template = "empty_test", batch = "s402Cure")
    public static void bossAndDoubleNotCuredSyringeKept(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareWorld(level);

        // Босс: вариант из BOSS_CYCLE
        var boss = spawnInfected(level, helper, MobOrigins.ZOMBIE);
        boss.setVariantId("hive_queen");
        var curedBoss = AntidoteHandler.cureInfectedZombie(boss);
        helper.assertTrue(curedBoss == null, "Босс (hive_queen) не лечится");
        helper.assertTrue(!boss.isRemoved(), "Босс остался в мире");
        boss.discard();

        // Босс усиленного круга
        var empowered = spawnInfected(level, helper, MobOrigins.ZOMBIE);
        empowered.setVariantId(ZombieVariants.BASE_ID);
        empowered.setBossRound(1);
        var curedEmpowered = AntidoteHandler.cureInfectedZombie(empowered);
        helper.assertTrue(curedEmpowered == null, "Усиленный босс не лечится");
        empowered.discard();

        // Двойник игрока
        var doubleZombie = spawnInfected(level, helper, MobOrigins.ZOMBIE);
        doubleZombie.setPlayerOwner(UUID.randomUUID(), "TestPlayer");
        var curedDouble = AntidoteHandler.cureInfectedZombie(doubleZombie);
        helper.assertTrue(curedDouble == null, "Двойник игрока не лечится");
        helper.assertTrue(!doubleZombie.isRemoved(), "Двойник остался в мире");
        doubleZombie.discard();

        // Шприц не тратится при отказе: СВЕЖИЙ двойник (стак цел, зомби жив)
        var fresh = spawnInfected(level, helper, MobOrigins.ZOMBIE);
        fresh.setPlayerOwner(UUID.randomUUID(), "TestPlayer");
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        var stack = new ItemStack(Outbreak.ANTIDOTE_SYRINGE.get(), 1);
        boolean cured = AntidoteHandler.tryCureMob(player, stack, fresh);
        helper.assertTrue(!cured, "tryCureMob по двойнику возвращает false");
        helper.assertTrue(stack.getCount() == 1, "Шприц не расходуется при отказе");
        helper.assertTrue(!fresh.isRemoved(), "Свежий двойник остался в мире после попытки");
        fresh.discard();

        restoreWorld(level);
        helper.succeed();
    }

    /**
     * Успешное лечение расходует шприц (tryCureMob по корове-носителю).
     */
    @GameTest(template = "empty_test", batch = "s402Cure")
    public static void successfulCureConsumesSyringe(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareWorld(level);
        try {
            var player = helper.makeMockPlayer(GameType.SURVIVAL);
            var cow = spawnInfected(level, helper, MobOrigins.COW);
            var stack = new ItemStack(Outbreak.ANTIDOTE_SYRINGE.get(), 1);
            boolean cured = AntidoteHandler.tryCureMob(player, stack, cow);
            helper.assertTrue(cured, "Лечение коровы-носителя выполнено");
            helper.assertTrue(stack.getCount() == 0,
                    "Шприц расходуется при успешном лечении, а осталось " + stack.getCount());
            // вылеченный моб — рядом, с иммунитетом
            var curedMob = level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,
                    new AABB(cow.getX() - 2, cow.getY() - 2, cow.getZ() - 2,
                            cow.getX() + 2, cow.getY() + 2, cow.getZ() + 2));
            helper.assertTrue(curedMob.size() >= 1, "Корова вернулась в мир");
            for (var mob : curedMob) {
                helper.assertTrue(InfectionImmunity.has(mob), "Вылеченная корова иммунна");
                mob.discard();
            }
        } finally {
            restoreWorld(level);
        }
        helper.succeed();
    }
}
