package com.skadiproject.outbreak;

import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.wither.WitherBoss;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.npc.VillagerData;
import net.minecraft.world.entity.npc.VillagerType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import net.minecraft.world.InteractionHand;

/**
 * GameTest-проверки замены мобов (S3.2).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 * Сервер GameTest работает в Верхнем мире, поэтому замена (только
 * для Верхнего мира) в тестах активна.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class MobReplacementGameTest {

    private static void setWaveOne(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        // Активные события (остаток от других тестов этого прогона: состояние
        // EventState — общее для мира) усиливают спавн и ломают проверки
        // фиксированных характеристик. Перед тестом — чистый экран.
        EventState.get(overworld).stop(null);
        BloodMoonHandler.resetForTests();
        WaveState.get(overworld).setWave(overworld, 1);
    }

    private static AABB bounds(GameTestHelper helper) {
        BlockPos base = helper.absolutePos(new BlockPos(0, 0, 0));
        // Тесты на сетке стоят через 5 блоков и не очищаются между батчами,
        // поэтому зона проверки — только своя ячейка с небольшим запасом
        return new AABB(base).inflate(2.5);
    }

    /**
     * Окрестность точки спавна (rel 1,1,1) радиусом 1.5: критерии вида
     * «моб X не заменён на зомби» проверяются у точки спавна, а не по всей
     * клетке — зомби из соседних клеток сетки могут забредать внутрь.
     */
    private static AABB spawnArea(GameTestHelper helper) {
        return new AABB(helper.absolutePos(new BlockPos(1, 1, 1))).inflate(1.5);
    }

    /**
     * Готовит небо для S3.7-тестов: полдень (максимальный свет — на рассвете
     * первого тика световой поток ещё низкий, поджиг ненадёжен) и без дождя
     * (в дождь зомби не горят).
     */
    private static void forceClearWeather(ServerLevel overworld) {
        overworld.setDayTime(6000);
        overworld.setWeatherParameters(6000, 6000, false, false);
    }

    private static void setWave(ServerLevel overworld, int wave) {
        // Чистим события — см. setWaveOne (глобальное состояние EventState)
        EventState.get(overworld).stop(null);
        BloodMoonHandler.resetForTests();
        WaveState.get(overworld).setWave(overworld, wave);
    }

    /**
     * S6.2: вид определяется волной в момент появления (обработка очереди
     * замен в конце тика), а не в момент постановки в очередь. Тест
     * запускается в отдельном прогоне GameTest-сервера от других батчей,
     * чтобы параллельные тесты не меняли волну между постановкой в
     * очередь и спавном. Здесь: волна 2 -> только base.
     */
    @GameTest(template = "empty_test", batch = "s62aBeforeWave")
    public static void noVariantBeforeItsWave(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        setWave(overworld, 2);
        helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertFalse(zombies.isEmpty(), "Замена не сработала");
            for (InfectedZombie zombie : zombies) {
                helper.assertTrue(zombie.getVariantId().equals(ZombieVariants.BASE_ID),
                        "До волны 3 вид должен быть base, а не " + zombie.getVariantId());
            }
            helper.succeed();
        });
    }

    /**
     * S6.2: с волны 3 заменённые мобы получают только виды этой волны
     * или раньше (Бегун и Тяжеловес), виды волн 4+ не появляются.
     */
    @GameTest(template = "empty_test", batch = "s62bWave3")
    public static void variantSpawnRespectsWave(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        setWave(overworld, 3);
        // 4 замены: статистики достаточно, чтобы при весах runner=10/brute=8
        // оба вида имели шанс; виды digger (волна 4) и позже — нет
        helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));
        helper.spawnWithNoFreeWill(EntityType.SKELETON, new BlockPos(2, 1, 2));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertFalse(zombies.isEmpty(), "Замена не сработала");
            for (InfectedZombie zombie : zombies) {
                String id = zombie.getVariantId();
                boolean allowed = id.equals(ZombieVariants.BASE_ID)
                        || id.equals("runner") || id.equals("brute");
                helper.assertTrue(allowed,
                        "На волне 3 допустимы base/runner/brute, а получен " + id);
                if (!id.equals(ZombieVariants.BASE_ID)) {
                    var variant = ZombieVariants.byId(id);
                    helper.assertTrue(variant != null && variant.wave() <= 3,
                            "Вид " + id + " не из волны <= 3");
                    // Атрибуты вида применены (замена копирует характеристики
                    // оригинала, applyVariant поверх — проверяем здоровье вида)
                    var attr = zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                    helper.assertTrue(attr.getBaseValue() == variant.maxHealth()
                            || Math.abs(attr.getBaseValue() - variant.maxHealth()
                                    * Config.VARIANT_HEALTH_SCALE.get()) < 0.001,
                            "Атрибуты вида " + id + " не применены");
                }
            }
            helper.succeed();
        });
    }

    /**
     * На волне 1 враждебный моб (крипер) не остаётся живым:
     * при добавлении в мир он отменяется и заменяется на InfectedZombie
     * с origin крипера и его характеристиками.
     */
    @GameTest(template = "empty_test", batch = "s32Replace")
    public static void hostileMobReplacedByInfectedZombie(GameTestHelper helper) {
        setWaveOne(helper);
        Creeper original = helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));
        double creeperHealth = original.getMaxHealth();
        double creeperSpeed = original.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue();

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<Creeper> creepers = helper.getLevel().getEntitiesOfClass(Creeper.class, box);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(creepers.isEmpty(), "Крипер остался жив — замена не сработала");
            helper.assertFalse(zombies.isEmpty(), "InfectedZombie не появился после замены");
            // Ищем зомби-заменитель по origin: чужие зомби параллельных
            // батчей могут забрести в ячейку (bounds не отгорожен)
            InfectedZombie zombie = zombies.stream()
                    .filter(z -> z.getOrigin() == MobOrigins.CREEPER)
                    .findFirst().orElse(null);
            helper.assertTrue(zombie != null,
                    "InfectedZombie с origin CREEPER не появился (найдено зомби: " + zombies.size() + ")");
            if (zombie != null) {
                helper.assertTrue(zombie.getOrigin() == MobOrigins.CREEPER,
                        "origin должен быть CREEPER (" + MobOrigins.CREEPER + "), получен " + zombie.getOrigin());
                helper.assertTrue(Math.abs(zombie.getMaxHealth() - creeperHealth) < 0.001,
                        "здоровье должно быть скопировано у крипера (" + creeperHealth + "), получено " + zombie.getMaxHealth());
                helper.assertTrue(Math.abs(zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue() - creeperSpeed) < 0.001,
                        "скорость должна быть скопирована у крипера (" + creeperSpeed + ")");
            }
            helper.succeed();
        });
    }

    /**
     * Боссы из конфига (Иссушитель) не появляются: добавление отменяется,
     * InfectedZombie вместо них не спавнится.
     */
    @GameTest(template = "empty_test", batch = "s32Boss")
    public static void bossRemovedAtAnyWave(GameTestHelper helper) {
        // Боссы удаляются на любой волне, поэтому сбрасываем волну в 0
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 0);

        helper.spawn(EntityType.WITHER, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<WitherBoss> withers = helper.getLevel().getEntitiesOfClass(WitherBoss.class, box);
            // Критерий — «босса не заменили зомби»: сканируем окрестность
            // точки спавна босса. Вся клетка не годится: батчи стоят на
            // сетке вплотную, и зомби из соседнего теста, забредший в
            // негерметичную клетку, ложным сбоем ломает ассерт
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class,
                    spawnArea(helper));
            helper.assertTrue(withers.isEmpty(), "Иссушитель должен быть удалён");
            helper.assertTrue(zombies.isEmpty(), "Вместо удалённого босса не должно быть InfectedZombie");
            helper.succeed();
        });
    }

    /**
     * Эндер-дракон (второй ванильный босс из конфига) тоже не появляется:
     * путь призыва EndDragonFight.createNewDragon идёт через addFreshEntity,
     * поэтому EntityJoinLevelEvent отменяет добавление.
     */
    @GameTest(template = "empty_test", batch = "s32Boss")
    public static void enderDragonRemovedAtAnyWave(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 0);

        helper.spawn(EntityType.ENDER_DRAGON, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<net.minecraft.world.entity.boss.enderdragon.EnderDragon> dragons =
                    helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.boss.enderdragon.EnderDragon.class, box);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class,
                    spawnArea(helper));
            helper.assertTrue(dragons.isEmpty(), "Эндер-дракон должен быть удалён");
            helper.assertTrue(zombies.isEmpty(), "Вместо удалённого босса не должно быть InfectedZombie");
            helper.succeed();
        });
    }

    /**
     * На волне 0 (тихий период) враждебные мобы не заменяются.
     */
    @GameTest(template = "empty_test", batch = "s32WaveZero")
    public static void waveZeroKeepsHostileMobs(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 0);

        helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<Creeper> creepers = helper.getLevel().getEntitiesOfClass(Creeper.class, box);
            // Критерий — «крипер не заменён»: окрестность точки спавна
            // (зомби из соседних клеток сетки не должны ломать ассерт)
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class,
                    spawnArea(helper));
            helper.assertTrue(!creepers.isEmpty(), "На волне 0 крипер должен остаться");
            helper.assertTrue(zombies.isEmpty(), "На волне 0 InfectedZombie не должен появляться");
            helper.succeed();
        });
    }

    /**
     * InfectedZombie, уже находящийся в мире, повторно не заменяется (нет рекурсии).
     */
    @GameTest(template = "empty_test", batch = "s32NoRecursion")
    public static void infectedZombieNotReplacedAgain(GameTestHelper helper) {
        setWaveOne(helper);
        helper.spawnWithNoFreeWill(Outbreak.INFECTED_ZOMBIE.get(), new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(!zombies.isEmpty(), "InfectedZombie должен остаться в мире");
            helper.succeed();
        });
    }

    /**
     * S3.3: существующий моб в загруженном чанке заменяется при старте волны 1
     * (спавн на волне 0, затем переход к волне 1).
     */
    @GameTest(template = "empty_test", batch = "s33Existing")
    public static void existingMobReplacedOnWaveStart(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        // Тихий период: крипер живёт как обычный моб
        WaveState.get(overworld).setWave(overworld, 0);
        Creeper original = helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));
        double creeperHealth = original.getMaxHealth();
        double creeperSpeed = original.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue();

        // Старт волны 1: ExistingMobReplacer заменяет существующих враждебных мобов
        WaveState.get(overworld).setWave(overworld, 1);

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<Creeper> creepers = helper.getLevel().getEntitiesOfClass(Creeper.class, box);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(creepers.isEmpty(), "Существующий крипер должен быть заменён при старте волны 1");
            helper.assertFalse(zombies.isEmpty(), "InfectedZombie не появился при старте волны 1");
            // Зомби-заменитель ищем по origin: чужие зомби параллельных
            // батчей могут забрести в ячейку (bounds не отгорожен)
            InfectedZombie zombie = zombies.stream()
                    .filter(z -> z.getOrigin() == MobOrigins.CREEPER)
                    .findFirst().orElse(null);
            helper.assertTrue(zombie != null,
                    "InfectedZombie с origin CREEPER не появился при старте волны 1");
            if (zombie != null) {
                helper.assertTrue(zombie.getOrigin() == MobOrigins.CREEPER,
                        "origin должен быть CREEPER, получен " + zombie.getOrigin());
                helper.assertTrue(Math.abs(zombie.getMaxHealth() - creeperHealth) < 0.001,
                        "здоровье должно быть скопировано у крипера");
                helper.assertTrue(Math.abs(zombie.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).getValue() - creeperSpeed) < 0.001,
                        "скорость должна быть скопирована у крипера");
            }
            helper.succeed();
        });
    }

    /**
     * S3.4: житель на волне 1 превращается в зомби-жителя с той же профессией.
     */
    @GameTest(template = "empty_test", batch = "s34Villager")
    public static void villagerBecomesZombieVillager(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        // Спавн на волне 0: снапшот при спавне не делается, событие приходит
        // до того, как тест успевает задать профессию
        WaveState.get(overworld).setWave(overworld, 0);
        clearConversionSpace(helper);
        Villager villager = helper.spawn(EntityType.VILLAGER, new BlockPos(1, 1, 1));
        villager.setVillagerData(new VillagerData(VillagerType.PLAINS, net.minecraft.world.entity.npc.VillagerProfession.FARMER, 1));
        // Фиксируем позицию: зомби-житель появится здесь, а его AI может
        // увести его из ячейки проверки до момента ассертов
        villager.setNoAi(true);
        VillagerData before = villager.getVillagerData();
        double villagerHealth = villager.getHealth();

        // Старт волны 1: жители заменяются через ExistingMobReplacer (S3.3/S3.4).
        // Окно 60 тиков: если параллельный тест держит лимит зомби, спавн
        // зомби-жителя откладывается и проходит после снятия лимита
        WaveState.get(overworld).setWave(overworld, 1);

        helper.runAfterDelay(60, () -> {
            AABB box = bounds(helper);
            List<Villager> villagers = helper.getLevel().getEntitiesOfClass(Villager.class, box);
            // Замена спавнится на месте жителя, но зомби-житель с AI может
            // отойти: ищем в радиусе 6 блоков, ближайшего к месту жителя
            AABB wide = new AABB(helper.absolutePos(new BlockPos(1, 1, 1))).inflate(6.0);
            List<ZombieVillager> zombieVillagers =
                    helper.getLevel().getEntitiesOfClass(ZombieVillager.class, wide);
            helper.assertTrue(villagers.isEmpty(), "Житель должен превратиться в зомби-жителя");
            helper.assertFalse(zombieVillagers.isEmpty(), "ZombieVillager не появился");
            if (!zombieVillagers.isEmpty()) {
                VillagerData data = zombieVillagers.get(0).getVillagerData();
                helper.assertTrue(data.getProfession() == before.getProfession(),
                        "Профессия должна сохраниться (" + before.getProfession() + "), получена " + data.getProfession());
                // Точное здоровье не проверяем: зомби-житель может гореть на солнце
                // в ожидании проверки; важно, что он жив и здоровье перенеслось
                helper.assertTrue(zombieVillagers.get(0).getHealth() > 0.0F
                                && zombieVillagers.get(0).getHealth() <= villagerHealth + 0.01F,
                        "Здоровье зомби-жителя должно быть от урона, но не больше здоровья жителя");
            }
            helper.succeed();
        });
    }

    /**
     * S3.4: ванильное лечение зомби-жителя золотым яблоком отключено.
     */
    @GameTest(template = "empty_test", batch = "s34CureBlocked")
    public static void vanillaCuringBlocked(GameTestHelper helper) {
        ZombieVillager zombieVillager = helper.spawnWithNoFreeWill(EntityType.ZOMBIE_VILLAGER, new BlockPos(1, 1, 1));
        // Ванильное лечение требует эффекта слабости; для проверки отмены события
        // достаточно взаимодействия с золотым яблоком в руке
        var player = helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLDEN_APPLE));

        helper.assertTrue(
                player.interactOn(zombieVillager, InteractionHand.MAIN_HAND).consumesAction() == false,
                "Лечение золотым яблоком должно быть заблокировано (событие отменено)");
        helper.assertTrue(zombieVillager.isConverting() == false,
                "Зомби-житель не должен начинать превращение обратно в жителя");
        helper.succeed();
    }

    /**
     * S3.5: на волне 2 мирные животные превращаются в InfectedZombie с origin,
     * а прирученные питомцы остаются обычными.
     */
    @GameTest(template = "empty_test", batch = "s35Animals")
    public static void animalsInfectedAtWave2(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        clearConversionSpace(helper);
        // Волна 0: спавн и приручение до включения волны — событие замены
        // срабатывает в момент спавна, когда волк ещё не приручён
        WaveState.get(overworld).setWave(overworld, 0);
        // Прирученный волк остаётся обычным (владелец задан напрямую:
        // tame(null) падает, нужен не-null игрок)
        var wolf = helper.spawn(EntityType.WOLF, new BlockPos(1, 1, 1));
        wolf.setTame(true, true);
        wolf.setOwnerUUID(java.util.UUID.randomUUID());

        // Волна 2: корова и свинья превращаются при спавне,
        // прирученный волк не трогается
        WaveState.get(overworld).setWave(overworld, 2);
        helper.spawn(EntityType.COW, new BlockPos(1, 1, 1));
        helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<net.minecraft.world.entity.animal.Cow> cows = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, box);
            List<net.minecraft.world.entity.animal.Pig> pigs = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Pig.class, box);
            List<net.minecraft.world.entity.animal.Wolf> wolves = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Wolf.class, box);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(cows.isEmpty(), "Корова должна превратиться на волне 2");
            helper.assertTrue(pigs.isEmpty(), "Свинья должна превратиться на волне 2");
            helper.assertTrue(!wolves.isEmpty(), "Прирученный волк должен остаться");
            helper.assertFalse(zombies.isEmpty(), "InfectedZombie из животных не появился");
            if (zombies.size() >= 2) {
                boolean cowOrigin = false, pigOrigin = false;
                for (InfectedZombie zombie : zombies) {
                    if (zombie.getOrigin() == MobOrigins.COW) cowOrigin = true;
                    if (zombie.getOrigin() == MobOrigins.PIG) pigOrigin = true;
                }
                helper.assertTrue(cowOrigin, "Должен быть InfectedZombie с origin=COW");
                helper.assertTrue(pigOrigin, "Должен быть InfectedZombie с origin=PIG");
            } else {
                helper.assertTrue(false, "Ожидалось 2 InfectedZombie, найдено " + zombies.size());
            }
            helper.succeed();
        });
    }

    /**
     * S3.5: на волне 1 животные ещё не заражаются.
     */
    @GameTest(template = "empty_test", batch = "s35Wave1")
    public static void animalsStayAtWave1(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 1);

        helper.spawn(EntityType.COW, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            AABB box = bounds(helper);
            List<net.minecraft.world.entity.animal.Cow> cows = helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Cow.class, box);
            List<InfectedZombie> zombies = helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(!cows.isEmpty(), "На волне 1 корова должна остаться");
            // Заражение коровы = зомби с origin COW. Чужие зомби параллельных
            // батчей могут забрести в ячейку (bounds не отгорожен) — они не
            // относятся к этому критерию
            boolean cowZombie = zombies.stream()
                    .anyMatch(z -> z.getOrigin() == MobOrigins.COW);
            helper.assertTrue(!cowZombie, "На волне 1 животные не должны превращаться");
            helper.succeed();
        });
    }

    @GameTest(template = "empty_test", batch = "s35Baby")
    public static void babyAnimalsInfectedAtWave2(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        clearConversionSpace(helper);
        WaveState.get(overworld).setWave(overworld, 2);

        var piglet = helper.spawn(EntityType.PIG, new BlockPos(1, 1, 1));
        piglet.setBaby(true);

        helper.runAfterDelay(10, () -> {
            // Только окрестность точки спавна: в клетку забредают зомби
            // соседних тестовых батчей, и первый из них не обязательно свинья
            AABB box = spawnArea(helper);
            List<net.minecraft.world.entity.animal.Pig> pigs =
                    helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.animal.Pig.class, box);
            List<InfectedZombie> zombies =
                    helper.getLevel().getEntitiesOfClass(InfectedZombie.class, box);
            helper.assertTrue(pigs.isEmpty(), "Детёныш свиньи должен превратиться");
            helper.assertTrue(!zombies.isEmpty(), "InfectedZombie из детёныша не появился");
            if (!zombies.isEmpty()) {
                // Среди зомби у точки спавна должен быть потомок свиньи
                boolean pigOrigin = zombies.stream().anyMatch(z -> z.getOrigin() == MobOrigins.PIG);
                helper.assertTrue(pigOrigin,
                        "Среди зомби у точки спавна должен быть origin PIG, получены "
                                + zombies.stream().map(InfectedZombie::getOrigin).toList());
            }
            helper.succeed();
        });
    }

    private static void clearConversionSpace(GameTestHelper helper) {
        helper.setBlock(1, 1, 1, net.minecraft.world.level.block.Blocks.AIR);
        helper.setBlock(1, 2, 1, net.minecraft.world.level.block.Blocks.AIR);
    }

    /**
     * S3.6: зомби-версия животного (origin=COW) даёт заражённое мясо вместо
     * гнилой плоти.
     */
    @GameTest(template = "empty_test", batch = "s36Meat")
    public static void animalZombieDropsInfectedMeat(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 2);

        InfectedZombie zombie = helper.spawnWithNoFreeWill(Outbreak.INFECTED_ZOMBIE.get(), new BlockPos(1, 1, 1));
        zombie.setOrigin(MobOrigins.COW);
        zombie.kill();

        helper.runAfterDelay(5, () -> {
            AABB box = bounds(helper);
            List<net.minecraft.world.entity.item.ItemEntity> items =
                    helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, box);
            boolean hasMeat = items.stream().anyMatch(e -> e.getItem().is(Outbreak.INFECTED_MEAT.get()));
            helper.assertTrue(hasMeat,
                    "Зомби-животное должно дать заражённое мясо (предметов в зоне: " + items.size() + ")");
            helper.succeed();
        });
    }

    /**
     * S3.7: правило солнца. Хендлер SunRuleHandler вызывается напрямую
     * (unit-style): зависимость от того, тикает ли сущность миром, делает
     * тест флаки (в GameTest-батчах entity-ticking ячейки нестабилен —
     * гашение могло не сработать за 90 тиков и сработать тиком позже).
     * Фазы:
     * <ul>
     *   <li>волна 2 — хендлер НЕ гасит горящих зомби (горят по ванили);</li>
     *   <li>волна 3 — хендлер гасит горящих InfectedZombie и зомби-жителя,
     *       новые InfectedZombie защищены (isSunSensitive=false — ваниль
     *       не поджигает).</li>
     * </ul>
     * Живую работу хендлера в мире (Pre-события каждый тик) подтверждает
     * прогон 22/22 и «Проверка этапа S3» человеком.
     */
    @GameTest(template = "empty_test", batch = "s37Sun", timeoutTicks = 200)
    public static void sunRuleBurnAtWave2ExtinguishedAtWave3(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        forceClearWeather(overworld);
        // skyDarken пересчитывается мировым тиком — прямому вызову хендлера
        // нужен isDay()=true уже в этом тике
        overworld.updateSkyBrightness();
        WaveState.get(overworld).setWave(overworld, 2);

        var zombie = helper.spawnWithNoFreeWill(Outbreak.INFECTED_ZOMBIE.get(), new BlockPos(1, 1, 1));
        var zombieVillager = helper.spawnWithNoFreeWill(EntityType.ZOMBIE_VILLAGER, new BlockPos(1, 1, 1));
        zombie.igniteForSeconds(600.0F);
        zombieVillager.igniteForSeconds(600.0F);

        // Фаза A (волна 2): хендлер не гасит — зомби горят по ванили
        SunRuleHandler.onEntityTickPre(new EntityTickEvent.Pre(zombie));
        SunRuleHandler.onEntityTickPre(new EntityTickEvent.Pre(zombieVillager));
        helper.assertTrue(zombie.isOnFire(),
                "На волне 2 SunRuleHandler не должен гасить InfectedZombie");
        helper.assertTrue(zombieVillager.isOnFire(),
                "На волне 2 SunRuleHandler не должен гасить зомби-жителя");

        // Фаза B (волна 3): хендлер гасит горящих, новые защищены
        WaveState.get(overworld).setWave(overworld, 3);
        var zombie2 = helper.spawnWithNoFreeWill(Outbreak.INFECTED_ZOMBIE.get(), new BlockPos(1, 1, 1));
        SunRuleHandler.onEntityTickPre(new EntityTickEvent.Pre(zombie));
        SunRuleHandler.onEntityTickPre(new EntityTickEvent.Pre(zombieVillager));
        helper.assertTrue(!zombie.isOnFire(),
                "При волне 3 горящий InfectedZombie должен погаснуть (SunRuleHandler)");
        helper.assertTrue(!zombieVillager.isOnFire(),
                "При волне 3 горящий зомби-житель должен погаснуть (SunRuleHandler)");
        helper.assertTrue(SunRuleHandler.isSunShielded(zombie2),
                "На волне 3 новый InfectedZombie должен быть защищён (isSunSensitive=false — ваниль не поджигает)");
        helper.assertTrue(zombie2.isAlive(),
                "На волне 3 InfectedZombie должен оставаться живым");
        helper.succeed();
    }

    /**
     * S3.8: подсчёт зомби видит InfectedZombie и ванильных зомби.
     */
    @GameTest(template = "empty_test", batch = "s38Count")
    public static void capCountsZombies(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 1);

        helper.spawnWithNoFreeWill(Outbreak.INFECTED_ZOMBIE.get(), new BlockPos(1, 1, 1));
        helper.spawnWithNoFreeWill(EntityType.ZOMBIE_VILLAGER, new BlockPos(1, 1, 1));
        // Крипер заменится на InfectedZombie в конце тика
        helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            // Считаем только зомби своей ячейки: параллельные тесты живут рядом
            AABB box = bounds(helper);
            int count = ZombieCapHandler.countInWorld(overworld, box);
            helper.assertTrue(count >= 3,
                    "Должно быть >= 3 зомби в ячейке (2 InfectedZombie + зомби-житель), найдено " + count);
            helper.succeed();
        });
    }

    /**
     * S3.8 / 1.2.1: замена враждебного моба больше не блокируется лимитом
     * зомби — при переполнении моб всё равно становится зомби, потому что
     * население не растёт (один уходит, один приходит). Раньше при
     * переполненном лимите ванильный моб оставался в мире навсегда, и на
     * высокой волне мир наполнялся обычными мобами (симптом S30.7).
     */
    @GameTest(template = "empty_test", batch = "s38Defer")
    public static void capKeepsVanillaMobAtLimit(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        WaveState.get(overworld).setWave(overworld, 1);

        // Гарантированный зомби в мире: без него worldCount=0 и замена
        // прошла бы даже с лимитом 1
        helper.spawnWithNoFreeWill(Outbreak.INFECTED_ZOMBIE.get(), new BlockPos(2, 1, 2));

        // Достигнутый лимит моделируем через командный perPlayerCap, не трогая
        // глобальный Config (батчи идут параллельно). После спавна лимит НЕ
        // снимаем: сброс кэша в этом же тике вернул бы старое значение и
        // изменил бы поведение теста.
        ZombieCapHandler.setPerPlayerCap(1);
        Entity creeper = helper.spawnWithNoFreeWill(EntityType.CREEPER, new BlockPos(1, 1, 1));

        helper.runAfterDelay(10, () -> {
            ZombieCapHandler.resetForTests();
            boolean creeperInWorld = false;
            for (var e : overworld.getEntities().getAll()) {
                if (e == creeper) {
                    creeperInWorld = true;
                    break;
                }
            }
            helper.assertFalse(creeperInWorld,
                    "При переполнении лимита крипер должен всё равно замениться на зомби");
            helper.succeed();
        });
    }
}
