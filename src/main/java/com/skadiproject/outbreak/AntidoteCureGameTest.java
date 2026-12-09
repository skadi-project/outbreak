package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import java.util.UUID;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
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
     * Волна N на время СИНХРОННОЙ логики теста (лечения/проверки), затем
     * восстановление. С S40.6-фикса лечение корректно работает и на реальной
     * волне (иммунитет выдаётся до addFreshEntity) — тесты гоняют волну >= 2
     * (реальный сценарий «животные заражаются»), чтобы регрессия «моб
     * исчезает» ловилась сразу, а не маскировалась волной 0.
     */
    private static int savedWave;

    private static void prepareWorld(ServerLevel level) {
        savedWave = WaveState.get(level).getWave();
        if (savedWave < 2) {
            WaveState.get(level).setWaveSilent(level, 2);
        }
    }

    private static void restoreWorld(ServerLevel level) {
        if (savedWave < 2) {
            WaveState.get(level).setWaveSilent(level, savedWave);
        }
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
     * Шприц запускает конвертацию (решение 26): расходуется, зомби в
     * состоянии лечения (isCuring, 2-5 мин в тиках), моб ещё не создан.
     * Повторное применение по лечимому зомби — false и без расхода.
     */
    @GameTest(template = "empty_test", batch = "s402Cure")
    public static void syringeStartsCureAndConsumes(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareWorld(level);
        try {
            var player = helper.makeMockPlayer(GameType.SURVIVAL);
            var cow = spawnInfected(level, helper, MobOrigins.COW);
            var stack = new ItemStack(Outbreak.ANTIDOTE_SYRINGE.get(), 2);
            boolean started = AntidoteHandler.tryCureMob(player, stack, cow);
            helper.assertTrue(started, "Шприц запустил лечение коровы-носителя");
            helper.assertTrue(stack.getCount() == 1,
                    "Шприц израсходован при запуске (осталось " + stack.getCount() + " из 2)");
            helper.assertTrue(cow.isCuring(), "Зомби в состоянии лечения");
            helper.assertTrue(cow.cureTicks() > 0, "Таймер лечения запущен");

            // Повторное применение: уже лечится — запуск не происходит, расхода нет
            boolean again = AntidoteHandler.tryCureMob(player, stack, cow);
            helper.assertTrue(!again, "Повторный шприц по лечимому зомби не срабатывает");
            helper.assertTrue(stack.getCount() == 1, "Повторный шприц не расходуется");

            cow.discard();
        } finally {
            restoreWorld(level);
        }
        helper.succeed();
    }

    /**
     * Конвертация завершается по таймеру: таймер выкручиваем в 1 тик,
     * зомби тикает — корова появляется, иммунитет выдан (волна >= 2,
     * реальный сценарий).
     */
    @GameTest(template = "empty_test", batch = "s402Cure", timeoutTicks = 100)
    public static void cureCompletesAfterTimer(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareWorld(level);
        try {
            double x = helper.absolutePos(new BlockPos(1, 1, 1)).getX() + 0.5;
            var cow = spawnInfected(level, helper, MobOrigins.COW);
            int oldMin = Config.CURE_MIN_SECONDS.get();
            int oldMax = Config.CURE_MAX_SECONDS.get();
            Config.CURE_MIN_SECONDS.set(0);
            Config.CURE_MAX_SECONDS.set(0);
            try {
                helper.assertTrue(cow.startCure(), "Лечение запущено");
                // Зомби не в структуре: тикаем вручную до завершения
                cow.tick();
                helper.assertTrue(cow.isRemoved(), "Зомби удалён после завершения лечения");
                var cured = level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,
                        new AABB(x - 2, cow.getY() - 2, cow.getZ() - 2, x + 2, cow.getY() + 2, cow.getZ() + 2));
                helper.assertTrue(cured.size() >= 1,
                        "Корова появилась после таймера лечения (найдено " + cured.size() + ")");
                for (var mob : cured) {
                    helper.assertTrue(InfectionImmunity.has(mob), "Вылеченная корова иммунна");
                    mob.discard();
                }
            } finally {
                Config.CURE_MIN_SECONDS.set(oldMin);
                Config.CURE_MAX_SECONDS.set(oldMax);
            }
        } finally {
            restoreWorld(level);
        }
        helper.succeed();
    }

    /**
     * Таймер лечения переживает сохранение/загрузку NBT.
     */
    @GameTest(template = "empty_test", batch = "s402Cure")
    public static void cureTimerSurvivesNbt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var zombie = spawnInfected(level, helper, MobOrigins.SHEEP);
        int oldMin = Config.CURE_MIN_SECONDS.get();
        int oldMax = Config.CURE_MAX_SECONDS.get();
        Config.CURE_MIN_SECONDS.set(120);
        Config.CURE_MAX_SECONDS.set(300);
        try {
            helper.assertTrue(zombie.startCure(), "Лечение запущено");
            int ticks = zombie.cureTicks();
            helper.assertTrue(ticks >= 120 * 20 && ticks <= 300 * 20,
                    "Длительность в диапазоне 2-5 минут (тиков: " + ticks + ")");

            CompoundTag saved = new CompoundTag();
            zombie.saveWithoutId(saved);
            var loaded = new InfectedZombie(level);
            loaded.load(saved);
            helper.assertTrue(loaded.isCuring(), "Состояние лечения пережило NBT");
            helper.assertTrue(loaded.cureTicks() == ticks,
                    "Таймер лечения пережил NBT: " + loaded.cureTicks() + " == " + ticks);
            loaded.discard();
        } finally {
            Config.CURE_MIN_SECONDS.set(oldMin);
            Config.CURE_MAX_SECONDS.set(oldMax);
            zombie.discard();
        }
        helper.succeed();
    }

    // ------------------------------------------------------------------
    // 1.3.1 (S40.3): здоровье, снаряжение, повторное лечение
    // ------------------------------------------------------------------

    private static final net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> MAX_HEALTH =
            net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH;

    /**
     * Здоровье вылеченного моба = доля максимума зомби (cure.healthFraction),
     * но не больше максимума моба: корова (макс. 10) от зомби (20) при
     * доле 0,5 получает 10 (потолок сработал); овца (макс. 8) — 8.
     */
    @GameTest(template = "empty_test", batch = "s403CureExtra")
    public static void curedMobHealthIsFractionOfZombieMax(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareWorld(level);
        try {
            var zombie = spawnInfected(level, helper, MobOrigins.COW);
            double zombieMax = zombie.getAttribute(MAX_HEALTH).getValue();
            var cow = AntidoteHandler.cureInfectedZombie(zombie);
            helper.assertTrue(cow != null, "Корова вылечена");
            if (cow != null) {
                double expected = Math.min(
                        zombieMax * Config.CURE_HEALTH_FRACTION.get(),
                        cow.getAttribute(MAX_HEALTH).getValue());
                helper.assertTrue(Math.abs(cow.getHealth() - expected) < 0.01F,
                        "Здоровье коровы = min(доля x макс. зомби, макс. коровы): ожидалось "
                                + expected + ", получено " + cow.getHealth());
                helper.assertTrue(cow.getHealth() <= cow.getAttribute(MAX_HEALTH).getValue(),
                        "Здоровье не превышает максимум моба");
                cow.discard();
            }

            // Доля 1.0: корова получает максимум зомби, зажатый её максимумом
            double oldFraction = Config.CURE_HEALTH_FRACTION.get();
            Config.CURE_HEALTH_FRACTION.set(1.0);
            try {
                var zombie2 = spawnInfected(level, helper, MobOrigins.COW);
                var cow2 = AntidoteHandler.cureInfectedZombie(zombie2);
                helper.assertTrue(cow2 != null, "Корова 2 вылечена");
                if (cow2 != null) {
                    helper.assertTrue(cow2.getHealth() == cow2.getAttribute(MAX_HEALTH).getValue(),
                            "При доле 1.0 корова полная (максимум зомби >= её максимума)");
                    cow2.discard();
                }
            } finally {
                Config.CURE_HEALTH_FRACTION.set(oldFraction);
            }
        } finally {
            restoreWorld(level);
        }
        helper.succeed();
    }

    /**
     * Снаряжение и «карман» зомби при лечении выпадают рядом и не теряются
     * (д7): шлем из слота и предмет из инвентаря двойника — рядом, зомби
     * пуст.
     */
    @GameTest(template = "empty_test", batch = "s403CureExtra")
    public static void cureDropsEquipmentAndPocket(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareWorld(level);
        try {
            var donor = helper.makeMockPlayer(GameType.SURVIVAL);
            donor.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD,
                    new ItemStack(Items.IRON_HELMET));
            donor.getInventory().add(new ItemStack(Items.DIAMOND, 3));

            var zombie = spawnInfected(level, helper, MobOrigins.ZOMBIE);
            zombie.takePlayerItems(donor);
            helper.assertTrue(!zombie.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty(),
                    "Зомби забрал шлем");

            var cured = AntidoteHandler.cureInfectedZombie(zombie);
            helper.assertTrue(cured != null, "Зомби вылечен");
            if (cured != null) {
                var drops = InfectedZombie.droppedItems(level, cured.getX(), cured.getY(), cured.getZ(), 2.0);
                boolean helmet = drops.stream().anyMatch(e -> e.getItem().is(Items.IRON_HELMET));
                boolean diamond = drops.stream().anyMatch(e -> e.getItem().is(Items.DIAMOND)
                        && e.getItem().getCount() == 3);
                helper.assertTrue(helmet, "Шлем выпал рядом при лечении");
                helper.assertTrue(diamond, "Карман (алмазы x3) выпал рядом и не потерялся");
                helper.assertTrue(zombie.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty(),
                        "Слот шлема зомби очищен");
                cured.discard();
            }
        } finally {
            restoreWorld(level);
        }
        helper.succeed();
    }

    /**
     * Повторное применение антидота по вылеченному мобу ничего не делает
     * и не расходует предмет (PLAN 3.3). Конечное состояние получено
     * прямым вызовом cureInfectedZombie (мгновенное завершение).
     */
    @GameTest(template = "empty_test", batch = "s403CureExtra")
    public static void reCureDoesNothingAndDoesNotConsume(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        prepareWorld(level);
        try {
            var player = helper.makeMockPlayer(GameType.SURVIVAL);
            var cow = spawnInfected(level, helper, MobOrigins.COW);
            var first = new ItemStack(Outbreak.ANTIDOTE_SYRINGE.get(), 2);
            AntidoteHandler.cureInfectedZombie(cow); // мгновенное завершение
            // Вылеченная корова — больше не InfectedZombie
            var curedCow = level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,
                    new AABB(cow.getX() - 2, cow.getY() - 2, cow.getZ() - 2,
                            cow.getX() + 2, cow.getY() + 2, cow.getZ() + 2));
            helper.assertTrue(curedCow.size() == 1, "Вылеченная корова в мире");
            long cowsBefore = curedCow.size();
            boolean again = AntidoteHandler.tryCureMob(player, first, curedCow.get(0));
            helper.assertTrue(!again, "Повторное лечение не срабатывает");
            helper.assertTrue(first.getCount() == 2,
                    "Шприц не расходуется при повторном применении");
            long cowsAfter = level.getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class,
                    new AABB(cow.getX() - 2, cow.getY() - 2, cow.getZ() - 2,
                            cow.getX() + 2, cow.getY() + 2, cow.getZ() + 2)).size();
            helper.assertTrue(cowsAfter == cowsBefore, "Новых коров не появилось");
            for (var mob : curedCow) {
                mob.discard();
            }
        } finally {
            restoreWorld(level);
        }
        helper.succeed();
    }
}
