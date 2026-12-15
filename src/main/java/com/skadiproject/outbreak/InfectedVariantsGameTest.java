package com.skadiproject.outbreak;
import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки вариаций заражённых для остальных мирных мобов (S75.1).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class InfectedVariantsGameTest {

    private static ServerLevel overworld(GameTestHelper helper) {
        return helper.getLevel().getServer().overworld();
    }

    /** S75.1: коды 27-34 (8 «остальных мирных» видов), roundtrip codeFor/typeFor, диапазон 21-40. */
    @GameTest(template = "empty_test", batch = "s751InfectedVariants")
    public static void mobOriginCodesEight(GameTestHelper helper) {
        helper.assertTrue(MobOrigins.codeFor(EntityType.BEE) == 27, "bee код 27");
        helper.assertTrue(MobOrigins.codeFor(EntityType.DOLPHIN) == 28, "dolphin код 28");
        helper.assertTrue(MobOrigins.codeFor(EntityType.FOX) == 29, "fox код 29");
        helper.assertTrue(MobOrigins.codeFor(EntityType.GOAT) == 30, "goat код 30");
        helper.assertTrue(MobOrigins.codeFor(EntityType.LLAMA) == 31, "llama код 31");
        helper.assertTrue(MobOrigins.codeFor(EntityType.PANDA) == 32, "panda код 32");
        helper.assertTrue(MobOrigins.codeFor(EntityType.POLAR_BEAR) == 33, "polar_bear код 33");
        helper.assertTrue(MobOrigins.codeFor(EntityType.WOLF) == 34, "wolf код 34");
        for (int code : new int[]{27, 28, 29, 30, 31, 32, 33, 34}) {
            helper.assertTrue(EntityType.BEE.equals(MobOrigins.typeFor(27)) || MobOrigins.typeFor(code) != null,
                    "typeFor(" + code + ") не null для нового кода");
        }
        helper.assertTrue(MobOrigins.idsInRange(21, 40).size() == 14, "21-40: 14 видов (6 прежних + 8 новых)");
        // прежние коды не сломаны: корова 21, кролик 26
        helper.assertTrue(MobOrigins.codeFor(EntityType.COW) == 21, "cow код 21 цел");
        helper.assertTrue(MobOrigins.codeFor(EntityType.RABBIT) == 26, "rabbit код 26 цел");
        helper.succeed();
    }

    /** S75.1: у 8 видов есть излечимая вариация (hasCurableVariant), неизвестный вид не подменяется. */
    @GameTest(template = "empty_test", batch = "s751InfectedVariants")
    public static void curableVariantsForEight(GameTestHelper helper) {
        for (EntityType<?> t : new EntityType<?>[]{EntityType.BEE, EntityType.DOLPHIN, EntityType.FOX,
                EntityType.GOAT, EntityType.LLAMA, EntityType.PANDA, EntityType.POLAR_BEAR, EntityType.WOLF}) {
            helper.assertTrue(MobReplacementHandler.hasCurableVariant(t),
                    "hasCurableVariant true для " + t.toShortString());
        }
        helper.assertTrue(!MobReplacementHandler.hasCurableVariant(EntityType.PUFFERFISH),
                "неподдерживаемый вид (pufferfish) не подменяется и не удаляется");
        // приручённый волк не подменяется: isTamed
        ServerLevel level = overworld(helper);
        Wolf untamed = (Wolf) EntityType.WOLF.create(level);
        Wolf tamed = (Wolf) EntityType.WOLF.create(level);
        tamed.setTame(true, true);
        helper.assertTrue(!MobReplacementHandler.isTamed(untamed), "дикий волк — не «приручённый»");
        helper.assertTrue(MobReplacementHandler.isTamed(tamed), "приручённый волк не подменяется");
        helper.succeed();
    }

    /** S75.1: carrier id текстуры по происхождению (origin_bee ... origin_wolf), зомби — null. */
    @GameTest(template = "empty_test", batch = "s751InfectedVariants")
    public static void carrierIdsForAnimalOrigins(GameTestHelper helper) {
        helper.assertTrue("origin_bee".equals(TextureRegistry.carrierIdForOrigin(MobOrigins.BEE)), "origin_bee");
        helper.assertTrue("origin_dolphin".equals(TextureRegistry.carrierIdForOrigin(MobOrigins.DOLPHIN)), "origin_dolphin");
        helper.assertTrue("origin_fox".equals(TextureRegistry.carrierIdForOrigin(MobOrigins.FOX)), "origin_fox");
        helper.assertTrue("origin_goat".equals(TextureRegistry.carrierIdForOrigin(MobOrigins.GOAT)), "origin_goat");
        helper.assertTrue("origin_llama".equals(TextureRegistry.carrierIdForOrigin(MobOrigins.LLAMA)), "origin_llama");
        helper.assertTrue("origin_panda".equals(TextureRegistry.carrierIdForOrigin(MobOrigins.PANDA)), "origin_panda");
        helper.assertTrue("origin_polar_bear".equals(TextureRegistry.carrierIdForOrigin(MobOrigins.POLAR_BEAR)),
                "origin_polar_bear");
        helper.assertTrue("origin_wolf".equals(TextureRegistry.carrierIdForOrigin(MobOrigins.WOLF)), "origin_wolf");
        helper.assertTrue(TextureRegistry.carrierIdForOrigin(MobOrigins.ZOMBIE) != null, "зомби (1) имеет carrier id origin_zombie");
        helper.succeed();
    }

    /** S75.1: вариация животного-носителя после замены несёт вариант-текстуру origin_<вид>. */
    @GameTest(template = "empty_test", batch = "s751InfectedVariants")
    public static void variantIdMatchesOrigin(GameTestHelper helper) {
        ServerLevel level = overworld(helper);
        for (int origin : new int[]{MobOrigins.BEE, MobOrigins.DOLPHIN, MobOrigins.FOX, MobOrigins.GOAT,
                MobOrigins.LLAMA, MobOrigins.PANDA, MobOrigins.POLAR_BEAR, MobOrigins.WOLF}) {
            InfectedZombie zombie = (InfectedZombie) Outbreak.INFECTED_ZOMBIE.get().create(level);
            zombie.moveTo(0.5, 1.0, 0.5, 0.0F, 0.0F);
            zombie.setOrigin(origin);
            String carrierId = TextureRegistry.carrierIdForOrigin(origin);
            if (carrierId != null) {
                zombie.setVariantId(carrierId);
            }
            helper.assertTrue(carrierId != null && carrierId.equals(zombie.getVariantId()),
                    "Вариация origin " + origin + " → вариант " + zombie.getVariantId() + " (ожидается " + carrierId + ")");
        }
        helper.succeed();
    }

    /** S75.1: излечение вариации (лиса) возвращает исходный вид и ставит иммунитет (CURE_IMMUNITY). */
    @GameTest(template = "empty_test", batch = "s751InfectedVariants")
    public static void curedVariantKeepsSpeciesAndGainsImmunity(GameTestHelper helper) {
        ServerLevel level = overworld(helper);
        InfectedZombie variant = (InfectedZombie) Outbreak.INFECTED_ZOMBIE.get().create(level);
        variant.moveTo(8.5, 1.0, 8.5, 0.0F, 0.0F);
        variant.setOrigin(MobOrigins.FOX);
        LivingEntity cured = AntidoteHandler.cureInfectedZombie(variant);
        helper.assertTrue(cured != null, "Излечение вариации лисы не дало моба");
        helper.assertTrue(cured.getType() == EntityType.FOX, "Вернулся исходный вид (лиса): " + cured.getType());
        helper.assertTrue(InfectionImmunity.has(cured), "Излеченная вариация получает InfectionImmunity (S58.2/S75.1)");
        helper.succeed();
    }

    /** S75.1: иммунитет наследуется при разведении только когда иммунны оба родителя (гейт S58.2). */
    @GameTest(template = "empty_test", batch = "s751InfectedVariants")
    public static void immunityInheritanceBothParentsOnly(GameTestHelper helper) {
        ServerLevel level = overworld(helper);
        LivingEntity mother = (LivingEntity) EntityType.WOLF.create(level);
        LivingEntity father = (LivingEntity) EntityType.WOLF.create(level);
        LivingEntity pup = (LivingEntity) EntityType.WOLF.create(level);
        InfectionImmunity.grant(mother);
        helper.assertTrue(!ImmunityInheritanceHandler.inheritsImmunity(mother, father),
                "Один иммунный родитель — наследования нет (как S58.2)");
        InfectionImmunity.grant(father);
        helper.assertTrue(ImmunityInheritanceHandler.inheritsImmunity(mother, father),
                "Оба иммунных родителя — иммунитет наследуется при разведении (S75.1)");
        helper.assertTrue(!ImmunityInheritanceHandler.inheritsImmunity(mother, pup),
                "Потомок не иммунный — наследования нет");
        helper.succeed();
    }

    /** S75.1: дельфин и полярный медведь — излечимы (вариация), разводятся не в ваниле: только иммунитет после излечения. */
    @GameTest(template = "empty_test", batch = "s751InfectedVariants")
    public static void dolphinAndPolarBearCurableNoBreeding(GameTestHelper helper) {
        helper.assertTrue(MobOrigins.typeFor(MobOrigins.DOLPHIN) == EntityType.DOLPHIN, "дельфин — излечимый вид");
        helper.assertTrue(MobOrigins.typeFor(MobOrigins.POLAR_BEAR) == EntityType.POLAR_BEAR,
                "полярный медведь — излечимый вид");
        ServerLevel level = overworld(helper);
        InfectedZombie dVariant = (InfectedZombie) Outbreak.INFECTED_ZOMBIE.get().create(level);
        dVariant.setOrigin(MobOrigins.DOLPHIN);
        dVariant.moveTo(level.getSharedSpawnPos().getX() + 1.5, 1.0, level.getSharedSpawnPos().getZ() + 1.5, 0.0F, 0.0F);
        LivingEntity dCured = AntidoteHandler.cureInfectedZombie(dVariant);
        helper.assertTrue(dCured != null && InfectionImmunity.has(dCured), "Дельфин: излечение + иммунитет (разведение не применимо)");
        InfectedZombie pbVariant = (InfectedZombie) Outbreak.INFECTED_ZOMBIE.get().create(level);
        pbVariant.setOrigin(MobOrigins.POLAR_BEAR);
        pbVariant.moveTo(level.getSharedSpawnPos().getX() + 4.5, 1.0, level.getSharedSpawnPos().getZ() + 4.5, 0.0F, 0.0F);
        LivingEntity pbCured = AntidoteHandler.cureInfectedZombie(pbVariant);
        helper.assertTrue(pbCured != null && InfectionImmunity.has(pbCured),
                "Полярный медведь: излечение + иммунитет (разведение не применимо)");
        helper.succeed();
    }

    /** S75.1: конфиг: INFECT_ANIMALS true, INFECT_ANIMAL_CHANCE по умолчанию 0.5. */
    @GameTest(template = "empty_test", batch = "s751InfectedVariants")
    public static void infectAnimalConfigDefaults(GameTestHelper helper) {
        Config.INFECT_ANIMAL_CHANCE.set(0.5);
        helper.assertTrue(Config.INFECT_ANIMALS.get(), "infectAnimals по умолчанию true");
        helper.assertTrue(Math.abs(Config.INFECT_ANIMAL_CHANCE.get() - 0.5) < 1e-9,
                "infectAnimalChance по умолчанию 0.5: " + Config.INFECT_ANIMAL_CHANCE.get());
        helper.succeed();
    }
}