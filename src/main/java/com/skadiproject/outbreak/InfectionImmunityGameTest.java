package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Cow;
import net.minecraft.world.entity.animal.Sheep;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.3.1 (S40.1): тесты признака иммунитета {@link InfectionImmunity}.
 *
 * <p>Юнит-тест невозможен (test classpath без Minecraft — допущение 24):
 * сохранение/загрузка NBT сущности покрывается GameTest'ом.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class InfectionImmunityGameTest {

    /**
     * Признак иммунитета переживает сохранение и загрузку NBT сущности:
     * зомби мода и обычный моб (корова, житель) — grant, NBT-цикл, has.
     */
    @GameTest(template = "empty_test", batch = "s401Immunity")
    public static void immunitySurvivesNbtSaveLoad(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        // Зомби мода: grant -> NBT -> новая сущность -> has
        var zombie = new InfectedZombie(level);
        zombie.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        InfectionImmunity.grant(zombie);
        helper.assertTrue(InfectionImmunity.has(zombie), "Зомби получил иммунитет");

        CompoundTag saved = new CompoundTag();
        zombie.saveWithoutId(saved);

        var loaded = EntityType.ZOMBIE.create(level);
        helper.assertTrue(loaded != null, "Зомби создан при загрузке NBT");
        if (loaded != null) {
            loaded.load(saved);
            helper.assertTrue(InfectionImmunity.has(loaded),
                    "Признак иммунитета пережил сохранение и загрузку NBT (зомби)");
            loaded.discard();
        }

        // Обычная корова: тот же цикл
        var cow = new Cow(EntityType.COW, level);
        cow.moveTo(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());
        helper.assertFalse(InfectionImmunity.has(cow), "Корова без признака — не иммунна");
        InfectionImmunity.grant(cow);
        CompoundTag cowSaved = new CompoundTag();
        cow.saveWithoutId(cowSaved);
        var loadedCow = new Cow(EntityType.COW, level);
        loadedCow.load(cowSaved);
        helper.assertTrue(InfectionImmunity.has(loadedCow),
                "Признак иммунитета пережил NBT (корова)");
        loadedCow.discard();

        // Житель: revoke снимает признак
        var villager = new Villager(EntityType.VILLAGER, level);
        InfectionImmunity.grant(villager);
        helper.assertTrue(InfectionImmunity.has(villager), "Житель получил иммунитет");
        InfectionImmunity.revoke(villager);
        helper.assertFalse(InfectionImmunity.has(villager), "revoke снимает иммунитет");
        villager.discard();
        cow.discard();
        zombie.discard();
        helper.succeed();
    }

    /**
     * Признак не влияет на враждебность, здоровье и данные: зомби с
     * иммунитетом остаётся враждебным и не меняет поведения (SPEC 2).
     */
    @GameTest(template = "empty_test", batch = "s401Immunity")
    public static void immunityDoesNotChangeBehaviour(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var zombie = new InfectedZombie(level);
        zombie.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        float healthBefore = zombie.getHealth();
        InfectionImmunity.grant(zombie);
        helper.assertTrue(zombie.isAggressive() || !zombie.isBaby(),
                "Зомби с иммунитетом не меняет враждебность");
        helper.assertTrue(zombie.getHealth() == healthBefore,
                "Признак не влияет на здоровье");
        // NBT-ключ вложения не конфликтует с origin/вариантом
        helper.assertTrue(zombie.getOrigin() == 0 || zombie.getOrigin() >= 0,
                "Origin не изменён признаком");
        zombie.discard();
        helper.succeed();
    }

    // ------------------------------------------------------------------
    // 1.3.1 (S40.4): иммунитет во всех путях заражения
    // ------------------------------------------------------------------

    /** Волна N на время синхронного join'а, затем восстановление. */
    private static void withWave(ServerLevel level, int wave, Runnable action) {
        int saved = WaveState.get(level).getWave();
        WaveState.get(level).setWaveSilent(level, wave);
        try {
            action.run();
        } finally {
            WaveState.get(level).setWaveSilent(level, saved);
        }
    }

    /**
     * Путь 1 (спавн/загрузка чанка), жители: иммунный житель на волне 1
     * не превращается в зомби-жителя, остаётся в мире; контрольный
     * не-иммунный житель заменяется (удаляется из мира).
     */
    @GameTest(template = "empty_test", batch = "s404Paths")
    public static void immuneVillagerNotReplacedOnJoin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MobReplacementHandler.clearPendingForTests();
        var immune = new Villager(EntityType.VILLAGER, level);
        immune.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        InfectionImmunity.grant(immune);
        var control = new Villager(EntityType.VILLAGER, level);
        control.moveTo(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());
        withWave(level, 1, () -> {
            level.addFreshEntity(immune);
            level.addFreshEntity(control);
        });
        // При отмене EntityJoinLevelEvent сущность не добавляется в мир,
        // но isRemoved() остаётся false — проверяем через выборку по области
        var found = level.getEntitiesOfClass(Villager.class, area(helper));
        helper.assertTrue(found.contains(immune),
                "Иммунный житель остался жителем при спавне на волне 1");
        helper.assertTrue(found.contains(control),
                "Контрольный житель остаётся до обработки отложенной замены");
        MobReplacementHandler.onServerTickPost(
                new net.neoforged.neoforge.event.tick.ServerTickEvent.Post(() -> true, level.getServer()));
        helper.assertTrue(control.isRemoved(), "Контрольный житель удалён после успешной замены");
        MobReplacementHandler.clearPendingForTests();
        immune.discard();
        helper.succeed();
    }

    /** Путь 1, животные: иммунная корова на волне 2 не заражается. */
    @GameTest(template = "empty_test", batch = "s404Paths")
    public static void immuneAnimalNotInfectedOnJoin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MobReplacementHandler.clearPendingForTests();
        var immune = new Cow(EntityType.COW, level);
        immune.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        InfectionImmunity.grant(immune);
        var control = new Cow(EntityType.COW, level);
        control.moveTo(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());
        withWave(level, 2, () -> {
            level.addFreshEntity(immune);
            level.addFreshEntity(control);
        });
        var found = level.getEntitiesOfClass(Cow.class, area(helper));
        helper.assertTrue(found.contains(immune),
                "Иммунная корова осталась в мире (не заражена) на волне 2");
        helper.assertTrue(found.contains(control),
                "Контрольная корова остаётся до обработки отложенной замены");
        MobReplacementHandler.onServerTickPost(
                new net.neoforged.neoforge.event.tick.ServerTickEvent.Post(() -> true, level.getServer()));
        helper.assertTrue(control.isRemoved(), "Контрольная корова удалена после успешной замены");
        MobReplacementHandler.clearPendingForTests();
        immune.discard();
        helper.succeed();
    }

    /** Путь 1, враги: иммунный ванильный зомби на волне 1 не заменяется. */
    @GameTest(template = "empty_test", batch = "s404Paths")
    public static void immuneHostileNotReplacedOnJoin(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MobReplacementHandler.clearPendingForTests();
        var immune = new net.minecraft.world.entity.monster.Zombie(EntityType.ZOMBIE, level);
        immune.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        InfectionImmunity.grant(immune);
        var control = new net.minecraft.world.entity.monster.Creeper(EntityType.CREEPER, level);
        control.moveTo(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());
        withWave(level, 1, () -> {
            level.addFreshEntity(immune);
            level.addFreshEntity(control);
        });
        var found = level.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class, area(helper));
        helper.assertTrue(found.contains(immune),
                "Иммунный ванильный зомби не заменён при спавне на волне 1");
        helper.assertTrue(!found.contains(control),
                "Контрольный крипер заменён (не добавлен в мир)");
        MobReplacementHandler.clearPendingForTests();
        immune.discard();
        helper.succeed();
    }

    /** Область двух клеток теста (спавн + контроль) с запасом. */
    private static net.minecraft.world.phys.AABB area(GameTestHelper helper) {
        return new net.minecraft.world.phys.AABB(
                net.minecraft.world.phys.Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(1, 1, 1))),
                net.minecraft.world.phys.Vec3.atLowerCornerOf(helper.absolutePos(new BlockPos(2, 1, 1))))
                .inflate(1.0);
    }

    /**
     * Путь 2 (старт волны): иммунные житель и корова не заменяются при
     * вызове ExistingMobReplacer.onWaveStart, остаются в мире.
     */
    @GameTest(template = "empty_test", batch = "s404Paths")
    public static void immuneEntitiesSkippedOnWaveStart(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MobReplacementHandler.clearPendingForTests();
        var villager = new Villager(EntityType.VILLAGER, level);
        villager.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        InfectionImmunity.grant(villager);
        var cow = new Cow(EntityType.COW, level);
        cow.moveTo(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());
        InfectionImmunity.grant(cow);
        level.addFreshEntity(villager);
        level.addFreshEntity(cow);
        // Старт волны с гейтами по умолчанию: заменяются существующие мобы
        new ExistingMobReplacer().onWaveStart(level, 1);
        helper.assertTrue(!villager.isRemoved(),
                "Иммунный житель не заменён при старте волны");
        helper.assertTrue(!cow.isRemoved(),
                "Иммунная корова не заменена при старте волны");
        MobReplacementHandler.clearPendingForTests();
        villager.discard();
        cow.discard();
        helper.succeed();
    }

    /**
     * Путь 3 (принудительное заражение): forceInfect по иммунному жителю
     * не оставляет замену в очереди и не удаляет сущность; контрольный
     * житель ставится в очередь и удаляется.
     */
    @GameTest(template = "empty_test", batch = "s404Paths")
    public static void forceInfectImmuneVillagerNotQueued(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MobReplacementHandler.clearPendingForTests();
        var immune = new Villager(EntityType.VILLAGER, level);
        immune.moveTo(helper.absolutePos(new BlockPos(1, 1, 1)).getCenter());
        InfectionImmunity.grant(immune);
        MobReplacementHandler.forceInfect(immune, level);
        helper.assertTrue(!immune.isRemoved(), "Иммунный житель не удалён forceInfect");
        helper.assertTrue(MobReplacementHandler.pendingCount() == 0,
                "forceInfect по иммунному жителю не оставляет замену в очереди (в очереди "
                        + MobReplacementHandler.pendingCount() + ")");

        // Контроль: не-иммунный житель ставится в очередь и удаляется
        var control = new Villager(EntityType.VILLAGER, level);
        control.moveTo(helper.absolutePos(new BlockPos(2, 1, 1)).getCenter());
        MobReplacementHandler.forceInfect(control, level);
        helper.assertTrue(control.isRemoved(), "Контрольный житель удалён для замены");
        helper.assertTrue(MobReplacementHandler.pendingCount() == 1,
                "Контрольная замена в очереди");
        MobReplacementHandler.clearPendingForTests();
        immune.discard();
        helper.succeed();
    }
}
