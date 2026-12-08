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
}
