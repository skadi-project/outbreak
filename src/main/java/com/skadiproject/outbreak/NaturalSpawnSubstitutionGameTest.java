package com.skadiproject.outbreak;

import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;
import java.util.stream.Stream;

import com.mojang.authlib.GameProfile;
import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ClientInformation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.4.2 (S58.2): подмена естественного спавна животных излечимыми
 * заражёнными вариантами ({@code PLANv1_4_2.md}, пункт 8 и раздел 3).
 *
 * <p>Три пути появления разделены: мировая попытка спавна (натуральный спавн,
 * потомство) подменяется в конце тика; ручной спавн (яйцо, раздатчик,
 * {@code /summon}) остаётся обычным при появлении; уже живое животное
 * превращается при смене волны и загрузке чанка (S58.1). Попытка спавна
 * воспроизводится по {@code NaturalSpawner.spawnCategoryForPosition} 1.21.1:
 * создать, поставить, {@code finalizeSpawn}, добавить в мир.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class NaturalSpawnSubstitutionGameTest {

    /** Поддерживаемые виды: у каждого есть код носителя, лечение возвращает тот же вид. */
    private static final List<EntityType<? extends Animal>> SUPPORTED = List.of(
            EntityType.COW, EntityType.PIG, EntityType.SHEEP,
            EntityType.CHICKEN, EntityType.HORSE, EntityType.RABBIT);

    /** Виды без кода носителя: остаются обычными. */
    private static final List<EntityType<? extends Animal>> UNSUPPORTED = List.of(
            EntityType.MOOSHROOM, EntityType.TURTLE);

    /**
     * Одна клетка теста с волной и конфигом, которые восстанавливаются при
     * закрытии. Лимиты сняты, события остановлены: подмене мешает только
     * проверяемое условие.
     */
    private static final class Scene implements AutoCloseable {
        final ServerLevel level;
        final BlockPos cell;
        final Vec3 inside;
        final AABB area;
        /** Родители для сценариев разведения (ручной спавн). */
        List<Animal> parents = List.of();
        private final int oldWave;
        private final boolean oldInfect;
        private final int oldWorldCap;
        private final int oldPlayerCap;
        private final int oldCommandCap;

        Scene(GameTestHelper helper, int wave, boolean infectAnimals) {
            level = helper.getLevel();
            cell = helper.absolutePos(new BlockPos(2, 1, 2));
            helper.setBlock(cell.below(), Blocks.STONE);
            for (int height = 0; height < 3; height++) {
                helper.setBlock(cell.above(height), Blocks.AIR);
            }
            inside = Vec3.atBottomCenterOf(cell);
            area = new AABB(cell);
            clear();
            oldWave = WaveState.get(level).getWave();
            oldInfect = Config.INFECT_ANIMALS.get();
            oldWorldCap = Config.MAX_ZOMBIES_PER_WORLD.get();
            oldPlayerCap = Config.MAX_ZOMBIES_PER_PLAYER.get();
            oldCommandCap = ZombieCapHandler.getPerPlayerCap();
            EventState.get(level).stop(null);
            BloodMoonHandler.resetForTests();
            WaveState.get(level).setWaveSilent(level, wave);
            Config.INFECT_ANIMALS.set(infectAnimals);
            Config.MAX_ZOMBIES_PER_WORLD.set(0);
            Config.MAX_ZOMBIES_PER_PLAYER.set(0);
            ZombieCapHandler.setPerPlayerCap(0);
            ZombieCapHandler.invalidateWorldCount();
        }

        /** Убрать из клетки всех животных, зомби и сферы опыта (остаток прошлых сценариев). */
        void clear() {
            level.getEntitiesOfClass(Animal.class, area).forEach(Entity::discard);
            level.getEntitiesOfClass(InfectedZombie.class, area).forEach(Entity::discard);
            level.getEntitiesOfClass(ExperienceOrb.class, area).forEach(Entity::discard);
        }

        List<InfectedZombie> zombies() {
            return level.getEntitiesOfClass(InfectedZombie.class, area);
        }

        List<InfectedZombie> carriers(int origin) {
            return level.getEntitiesOfClass(InfectedZombie.class, area, zombie -> zombie.getOrigin() == origin);
        }

        List<Animal> animals(EntityType<? extends Animal> type) {
            return level.getEntitiesOfClass(Animal.class, area, animal -> animal.getType() == type);
        }

        @Override
        public void close() {
            clear();
            WaveState.get(level).setWaveSilent(level, oldWave);
            Config.INFECT_ANIMALS.set(oldInfect);
            Config.MAX_ZOMBIES_PER_WORLD.set(oldWorldCap);
            Config.MAX_ZOMBIES_PER_PLAYER.set(oldPlayerCap);
            ZombieCapHandler.setPerPlayerCap(oldCommandCap);
            ZombieCapHandler.invalidateWorldCount();
        }
    }

    /**
     * Попытка спавна по образцу {@code NaturalSpawner.spawnCategoryForPosition}
     * (1.21.1): создать, поставить, {@code finalizeSpawn} с причиной, добавить
     * в мир. Для ручных причин это тот же путь, что {@code EntityType.spawn}.
     */
    private static Animal spawnAttempt(ServerLevel level, EntityType<? extends Animal> type,
            Vec3 pos, MobSpawnType cause) {
        Animal animal = type.create(level);
        animal.moveTo(pos.x, pos.y, pos.z, 0.0F, 0.0F);
        animal.finalizeSpawn(level, level.getCurrentDifficultyAt(animal.blockPosition()), cause, null);
        level.addFreshEntityWithPassengers(animal);
        return animal;
    }

    private static void drain(ServerLevel level) {
        MobReplacementHandler.onServerTickPost(new ServerTickEvent.Post(() -> true, level.getServer()));
    }

    /**
     * Настоящее разведение 1.21.1 ({@code Animal.spawnChildFromBreeding}): двое
     * животных ручного спавна, ребёнок добавляется в мир без finalizeSpawn.
     *
     * @return детёныш
     */
    private static Animal breed(GameTestHelper helper, Scene scene) {
        return breed(helper, scene, false, false);
    }

    /** То же с иммунитетом родителей по выбору (наследование иммунитета). */
    private static Animal breed(GameTestHelper helper, Scene scene, boolean motherImmune, boolean fatherImmune) {
        Animal mother = EntityType.COW.spawn(scene.level, scene.cell, MobSpawnType.COMMAND);
        Animal father = EntityType.COW.spawn(scene.level, scene.cell, MobSpawnType.COMMAND);
        scene.parents = List.of(mother, father);
        if (motherImmune) InfectionImmunity.grant(mother);
        if (fatherImmune) InfectionImmunity.grant(father);
        mother.spawnChildFromBreeding(scene.level, father);
        return scene.level.getEntitiesOfClass(Animal.class, scene.area, Animal::isBaby).getFirst();
    }

    private static boolean inWorld(ServerLevel level, Animal animal) {
        return level.getEntity(animal.getUUID()) == animal && animal.isAlive();
    }

    /**
     * Пункт 8: мировая попытка спавна каждого поддерживаемого вида даёт ровно
     * одного заражённого того же происхождения на месте оригинала, без дубля.
     * Штатное лечение шприцем возвращает исходный вид, вылеченное животное
     * не превращается повторно.
     */
    @GameTest(template = "empty_test", batch = "s582NaturalCure", timeoutTicks = 200)
    public static void naturalSpawnBecomesOneCurableCarrier(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        int oldMin = Config.CURE_MIN_SECONDS.get();
        int oldMax = Config.CURE_MAX_SECONDS.get();
        boolean oldImmunity = Config.CURE_IMMUNITY.get();
        try (Scene scene = new Scene(helper, 2, true)) {
            ServerLevel level = scene.level;
            // Длительность лечения 0: завершение в следующий тик
            Config.CURE_MIN_SECONDS.set(0);
            Config.CURE_MAX_SECONDS.set(0);
            Config.CURE_IMMUNITY.set(true);
            for (EntityType<? extends Animal> type : SUPPORTED) {
                int origin = MobOrigins.codeFor(type);
                helper.assertTrue(origin != 0 && MobOrigins.typeFor(origin) == type,
                        "Поддерживаемый вид " + type.toShortString() + " должен иметь излечимый вариант");
                helper.assertTrue(MobReplacementHandler.hasCurableVariant(type),
                        "hasCurableVariant: " + type.toShortString());
                scene.clear();

                Animal animal = spawnAttempt(level, type, scene.inside, MobSpawnType.NATURAL);
                helper.assertTrue(animal.getSpawnType() == MobSpawnType.NATURAL && inWorld(level, animal),
                        type.toShortString() + ": попытка спавна должна войти в мир");
                Component name = Component.literal("Natural " + type.toShortString());
                animal.setCustomName(name);
                animal.setCustomNameVisible(true);
                drain(level);

                var carriers = scene.carriers(origin);
                helper.assertTrue(animal.isRemoved() && carriers.size() == 1,
                        type.toShortString() + ": ровно один заражённый вместо оригинала, найдено "
                                + carriers.size() + ", оригинал удалён: " + animal.isRemoved());
                InfectedZombie carrier = carriers.getFirst();
                helper.assertTrue(scene.area.contains(carrier.position()),
                        type.toShortString() + ": замена стоит на месте оригинала");
                helper.assertTrue(carrier.isBaby() == animal.isBaby() && carrier.isPersistenceRequired()
                                && name.equals(carrier.getCustomName()) && carrier.isCustomNameVisible(),
                        type.toShortString() + ": возраст и имя перенесены, замена не деспавнится");

                // Штатное лечение: шприц запускает и расходуется, таймер завершает
                var syringe = new ItemStack(Outbreak.ANTIDOTE_SYRINGE.get(), 1);
                helper.assertTrue(AntidoteHandler.tryCureMob(player, syringe, carrier) && syringe.isEmpty()
                                && carrier.isCuring(),
                        type.toShortString() + ": шприц должен запустить лечение носителя");
                carrier.tick();

                helper.assertTrue(carrier.isRemoved(), type.toShortString() + ": заражённый удалён после лечения");
                var cured = scene.animals(type);
                helper.assertTrue(cured.size() == 1 && cured.getFirst() != animal,
                        type.toShortString() + ": лечение возвращает ровно одно исходное животное, найдено "
                                + cured.size());
                helper.assertTrue(scene.area.contains(cured.getFirst().position())
                                && inWorld(level, cured.getFirst()) && InfectionImmunity.has(cured.getFirst())
                                && name.equals(cured.getFirst().getCustomName())
                                && cured.getFirst().isCustomNameVisible()
                                && cured.getFirst().isBaby() == animal.isBaby(),
                        type.toShortString() + ": вылеченное животное в клетке, иммунно, с прежним именем и возрастом");
                // Повторная обработка очереди не превращает вылеченного снова
                drain(level);
                helper.assertTrue(scene.carriers(origin).isEmpty() && scene.animals(type).size() == 1,
                        type.toShortString() + ": вылеченное животное не превращается повторно");
            }
        } finally {
            Config.CURE_MIN_SECONDS.set(oldMin);
            Config.CURE_MAX_SECONDS.set(oldMax);
            Config.CURE_IMMUNITY.set(oldImmunity);
        }
        helper.succeed();
    }

    /**
     * Отключённая подмена: {@code infectAnimals=false} оставляет мирным и
     * натуральный спавн, и потомство.
     */
    @GameTest(template = "empty_test", batch = "s582NaturalDisabled")
    public static void disabledSubstitutionKeepsWorldSpawnedAnimals(GameTestHelper helper) {
        try (Scene scene = new Scene(helper, 3, false)) {
            ServerLevel level = scene.level;
            Animal cow = spawnAttempt(level, EntityType.COW, scene.inside, MobSpawnType.NATURAL);
            Animal calf = breed(helper, scene);
            drain(level);
            helper.assertTrue(inWorld(level, cow) && inWorld(level, calf) && scene.zombies().isEmpty(),
                    "При выключенной подмене животные и потомство остаются обычными");
        }
        helper.succeed();
    }

    /**
     * Потомство (правило 1.0: «новые животные от разведения тоже заражаются»):
     * в 1.21.1 {@code Animal.spawnChildFromBreeding} добавляет детёныша без
     * {@code finalizeSpawn} — причина появления пустая. Детёныш заменяется
     * одним детёнышем-носителем того же вида, лечение возвращает детёныша.
     */
    @GameTest(template = "empty_test", batch = "s582Bred", timeoutTicks = 200)
    public static void bredOffspringIsReplacedAndCuredBack(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.SURVIVAL);
        int oldMin = Config.CURE_MIN_SECONDS.get();
        int oldMax = Config.CURE_MAX_SECONDS.get();
        try (Scene scene = new Scene(helper, 2, true)) {
            ServerLevel level = scene.level;
            Config.CURE_MIN_SECONDS.set(0);
            Config.CURE_MAX_SECONDS.set(0);
            Animal calf = breed(helper, scene);
            Component name = Component.literal("Bred calf");
            calf.setCustomName(name);
            drain(level);
            var carriers = scene.carriers(MobOrigins.COW);
            helper.assertTrue(calf.isRemoved() && carriers.size() == 1 && carriers.getFirst().isBaby()
                            && name.equals(carriers.getFirst().getCustomName())
                            && scene.animals(EntityType.COW).size() == 2,
                    "Потомство заменяется одним детёнышем-носителем с тем же именем, родители остаются");
            InfectedZombie carrier = carriers.getFirst();
            var syringe = new ItemStack(Outbreak.ANTIDOTE_SYRINGE.get(), 1);
            helper.assertTrue(AntidoteHandler.tryCureMob(player, syringe, carrier) && syringe.isEmpty(),
                    "Шприц запускает лечение детёныша-носителя");
            carrier.tick();
            var cows = scene.animals(EntityType.COW);
            helper.assertTrue(carrier.isRemoved() && cows.size() == 3,
                    "После лечения к двум родителям вернулось одно животное, всего " + cows.size());
            for (Animal cow : cows) {
                if (cow != scene.parents.getFirst() && cow != scene.parents.get(1)) {
                    helper.assertTrue(cow.isBaby() && InfectionImmunity.has(cow) && inWorld(level, cow)
                                    && name.equals(cow.getCustomName()),
                            "Вернулся иммунный детёныш исходного вида с прежним именем");
                }
            }
        } finally {
            Config.CURE_MIN_SECONDS.set(oldMin);
            Config.CURE_MAX_SECONDS.set(oldMax);
        }
        helper.succeed();
    }

    /**
     * Наследование иммунитета (просьба владельца по CHECK-S58.2-01): потомство
     * двух иммунных животных рождается обычным и иммунным и остаётся таким при
     * старте волны и загрузке чанка — так вылеченные животные восстанавливают
     * поголовье.
     */
    @GameTest(template = "empty_test", batch = "s582ImmuneBred", timeoutTicks = 200)
    public static void offspringOfImmuneParentsIsBornImmune(GameTestHelper helper) {
        try (Scene scene = new Scene(helper, 3, true)) {
            ServerLevel level = scene.level;
            Animal calf = breed(helper, scene, true, true);
            drain(level);
            helper.assertTrue(inWorld(level, calf) && calf.isBaby() && InfectionImmunity.has(calf)
                            && scene.zombies().isEmpty() && scene.animals(EntityType.COW).size() == 3,
                    "Детёныш двух иммунных родителей рождается обычным и иммунным");

            Config.INFECT_ANIMAL_CHANCE.set(1.0);
            new ExistingMobReplacer().onWaveStart(level, 4);
            drain(level);
            helper.assertTrue(inWorld(level, calf) && scene.zombies().isEmpty() && scene.animals(EntityType.COW).size() == 3,
                    "Старт волны не превращает иммунное потомство и его родителей");

            CompoundTag saved = calf.saveWithoutId(new CompoundTag());
            calf.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
            Animal reloaded = EntityType.COW.create(level);
            reloaded.load(saved);
            level.addLegacyChunkEntities(Stream.of(reloaded));
            drain(level);
            helper.assertTrue(inWorld(level, reloaded) && reloaded.isBaby() && InfectionImmunity.has(reloaded)
                            && scene.zombies().isEmpty(),
                    "Иммунитет потомства переживает выгрузку и загрузку чанка");
        }
        helper.succeed();
    }

    /**
     * Допущение: иммунитет наследуется только от двух иммунных родителей.
     * Пара с одним иммунным родителем живёт по общему правилу — потомство
     * заменяется носителем.
     */
    @GameTest(template = "empty_test", batch = "s582HalfImmuneBred")
    public static void offspringWithOneImmuneParentFollowsWaveRule(GameTestHelper helper) {
        try (Scene scene = new Scene(helper, 3, true)) {
            ServerLevel level = scene.level;
            Animal calf = breed(helper, scene, true, false);
            var parents = scene.parents;
            helper.assertTrue(InfectionImmunity.has(parents.getFirst()) && !InfectionImmunity.has(parents.get(1))
                            && ImmunityInheritanceHandler.inheritsImmunity(parents.getFirst(), parents.getFirst())
                            && !ImmunityInheritanceHandler.inheritsImmunity(parents.getFirst(), parents.get(1)),
                    "Иммунитет наследуется, только когда иммунны оба родителя");
            drain(level);
            helper.assertTrue(calf.isRemoved() && scene.carriers(MobOrigins.COW).size() == 1
                            && inWorld(level, scene.parents.getFirst()) && inWorld(level, scene.parents.get(1)),
                    "Потомство пары с одним иммунным родителем заменяется носителем, родители остаются");
        }
        helper.succeed();
    }
    @GameTest(template = "empty_test", batch = "s582NaturalUnsupported")
    public static void unsupportedSpeciesStaysOrdinary(GameTestHelper helper) {
        try (Scene scene = new Scene(helper, 3, true)) {
            ServerLevel level = scene.level;
            for (EntityType<? extends Animal> type : UNSUPPORTED) {
                helper.assertTrue(MobOrigins.codeFor(type) == 0 && !MobReplacementHandler.hasCurableVariant(type),
                        type.toShortString() + ": вид без излечимого варианта");
                scene.clear();

                Animal natural = spawnAttempt(level, type, scene.inside, MobSpawnType.NATURAL);
                drain(level);
                helper.assertTrue(inWorld(level, natural) && scene.zombies().isEmpty(),
                        type.toShortString() + ": мировая попытка спавна остаётся обычным животным");

                CompoundTag saved = natural.saveWithoutId(new CompoundTag());
                natural.setRemoved(Entity.RemovalReason.UNLOADED_TO_CHUNK);
                Animal reloaded = type.create(level);
                reloaded.load(saved);
                level.addLegacyChunkEntities(Stream.of(reloaded));
                drain(level);
                helper.assertTrue(inWorld(level, reloaded) && scene.zombies().isEmpty(),
                        type.toShortString() + ": загрузка чанка не превращает и не удаляет животное");

                Config.INFECT_ANIMAL_CHANCE.set(1.0);
            new ExistingMobReplacer().onWaveStart(level, 4);
                drain(level);
                helper.assertTrue(inWorld(level, reloaded) && scene.zombies().isEmpty(),
                        type.toShortString() + ": старт волны не превращает и не удаляет животное");
            }
        }
        helper.succeed();
    }

    /**
     * Неудачная подмена: если замена не вошла в мир (добавление отменено),
     * исходная попытка спавна продолжается — животное остаётся на месте.
     */
    @GameTest(template = "empty_test", batch = "s582NaturalRejected")
    public static void rejectedReplacementLeavesNaturalAnimal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        boolean[] joinRejected = {false};
        Consumer<EntityJoinLevelEvent> reject = event -> {
            if (event.getLevel() == level && event.getEntity() instanceof InfectedZombie zombie
                    && zombie.getOrigin() == MobOrigins.COW) {
                joinRejected[0] = true;
                event.setCanceled(true);
            }
        };
        NeoForge.EVENT_BUS.addListener(reject);
        try (Scene scene = new Scene(helper, 2, true)) {
            Animal cow = spawnAttempt(level, EntityType.COW, scene.inside, MobSpawnType.NATURAL);
            drain(level);
            helper.assertTrue(joinRejected[0] && inWorld(level, cow) && cow.position().equals(scene.inside)
                            && scene.zombies().isEmpty(),
                    "Отменённая замена должна оставить то же живое животное на его месте");
        } finally {
            NeoForge.EVENT_BUS.unregister(reject);
        }
        helper.succeed();
    }

    /**
     * Подмена не обходит цель обычного спавна: при достигнутой дневной цели
     * животное остаётся мирным, ночью при свободной цели — заменяется.
     */
    @GameTest(template = "empty_test", batch = "s582NaturalTarget")
    public static void naturalAnimalStaysPeacefulWhileTargetReached(GameTestHelper helper) {
        // Волна 10: ночная цель не ниже 190 на игрока — выше остатка мобов мира
        try (Scene scene = new Scene(helper, 10, true)) {
            ServerLevel level = scene.level;
            var player = new ServerPlayer(level.getServer(), level,
                    new GameProfile(UUID.randomUUID(), "SubstitutionTarget"), ClientInformation.createDefault());
            double oldMultiplier = Config.DENSITY_DAY_MULTIPLIER.get();
            long oldTime = level.getDayTime();
            try {
                Config.DENSITY_DAY_MULTIPLIER.set(0.0);
                level.setDayTime(6000);
                player.setPos(scene.inside.add(0, 0, 4));
                level.players().add(player);
                helper.assertTrue(ZombieDensityController.ordinaryTargetReached(level),
                        "Дневная цель 0 должна быть достигнута");
                Animal day = spawnAttempt(level, EntityType.COW, scene.inside, MobSpawnType.NATURAL);
                drain(level);
                helper.assertTrue(inWorld(level, day) && scene.zombies().isEmpty(),
                        "При достигнутой цели попытка спавна остаётся обычным животным");

                level.setDayTime(18000);
                helper.assertTrue(!ZombieDensityController.ordinaryTargetReached(level),
                        "Ночная цель должна быть свободна для сценария");
                Animal night = spawnAttempt(level, EntityType.PIG, scene.inside, MobSpawnType.NATURAL);
                drain(level);
                helper.assertTrue(night.isRemoved() && scene.carriers(MobOrigins.PIG).size() == 1
                                && scene.carriers(MobOrigins.COW).isEmpty() && inWorld(level, day),
                        "Ночью при свободной цели попытка заменяется, дневное животное остаётся");
            } finally {
                level.players().remove(player);
                level.setDayTime(oldTime);
                Config.DENSITY_DAY_MULTIPLIER.set(oldMultiplier);
            }
        }
        helper.succeed();
    }

    /**
     * Ручной спавн ({@code /summon}, яйцо, раздатчик) не подменяется при
     * появлении. Позже такое животное превращается только как уже живущее
     * при старте волны.
     */
    @GameTest(template = "empty_test", batch = "s582Manual")
    public static void manualSpawnIsNotSubstitutedAtJoin(GameTestHelper helper) {
        Config.INFECT_ANIMAL_CHANCE.set(1.0);
        try (Scene scene = new Scene(helper, 3, true)) {
            ServerLevel level = scene.level;
            Animal summoned = EntityType.COW.spawn(level, scene.cell, MobSpawnType.COMMAND);
            Animal egg = EntityType.PIG.spawn(level, scene.cell, MobSpawnType.SPAWN_EGG);
            Animal dispenser = EntityType.RABBIT.spawn(level, scene.cell, MobSpawnType.DISPENSER);
            helper.assertTrue(summoned != null && egg != null && dispenser != null, "Ручной спавн создаёт животных");
            helper.assertTrue(MobReplacementHandler.isManualSpawn(MobSpawnType.COMMAND)
                            && MobReplacementHandler.isManualSpawn(MobSpawnType.SPAWN_EGG)
                            && MobReplacementHandler.isManualSpawn(MobSpawnType.DISPENSER)
                            && !MobReplacementHandler.isManualSpawn(MobSpawnType.NATURAL)
                            && !MobReplacementHandler.isManualSpawn(MobSpawnType.BREEDING)
                            && !MobReplacementHandler.isManualSpawn(null),
                    "Ручные и мировые причины появления разделены");
            drain(level);
            helper.assertTrue(inWorld(level, summoned) && inWorld(level, egg) && inWorld(level, dispenser)
                            && scene.zombies().isEmpty(),
                    "Ручной спавн не заменяется сразу после появления");

            Config.INFECT_ANIMAL_CHANCE.set(1.0);
            new ExistingMobReplacer().onWaveStart(level, 4);
            drain(level);
            helper.assertTrue(summoned.isRemoved() && egg.isRemoved() && dispenser.isRemoved()
                            && scene.zombies().size() == 3 && scene.carriers(MobOrigins.COW).size() == 1,
                    "При старте волны ручные животные превращаются как уже живущие");
        }
        Config.INFECT_ANIMAL_CHANCE.set(0.5);
        helper.succeed();
    }
}
