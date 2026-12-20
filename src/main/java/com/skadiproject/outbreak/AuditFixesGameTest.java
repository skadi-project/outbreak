package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S79.2 (ревизия 1.5.0): регрессионные проверки исправленных дефектов F01–F08, F10.
 * Отдельный батч, чтобы не менять существующие тестовые батчи 1.4.4.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class AuditFixesGameTest {

    /** F01: дефолтный список бонусных предметов содержит валидный wheat_seeds, а не seeds. */
    @GameTest(template = "empty_test", batch = "s79Audit")
    public static void bonusDefaultsUseValidWheatSeeds(GameTestHelper helper) {
        List<? extends String> ids = Config.SUPPLY_BONUS_ITEMS.getDefault();
        helper.assertTrue(ids.contains("minecraft:wheat_seeds"), "F01: дефолт содержит minecraft:wheat_seeds");
        helper.assertTrue(!ids.contains("minecraft:seeds"), "F01: дефолт не содержит несуществующий minecraft:seeds");
        ResourceLocation id = ResourceLocation.tryParse("minecraft:wheat_seeds");
        helper.assertTrue(id != null && BuiltInRegistries.ITEM.get(id) == Items.WHEAT_SEEDS,
                "F01: minecraft:wheat_seeds — валидный предмет 1.21.1");
        helper.succeed();
    }

    /** F02: шлем из конфига выдаётся независимой копией стека, а не общим mutable-шаблоном. */
    @GameTest(template = "empty_test", batch = "s79Audit")
    public static void villageHelmetStacksAreIndependentCopies(GameTestHelper helper) {
        ItemStack first = Config.villageInfectedHelmetItem();
        ItemStack second = Config.villageInfectedHelmetItem();
        helper.assertTrue(!first.isEmpty(), "F02: шлем из дефолтного конфига не пуст");
        helper.assertTrue(first != second, "F02: два вызова возвращают разные экземпляры ItemStack");
        first.setCount(5);
        helper.assertTrue(second.getCount() == 1, "F02: мутация первого стека не меняет второй");
        helper.succeed();
    }

    /** F03: битый/неизвестный id дебаффа в старом NBT не роняет лечение и наложение. */
    @GameTest(template = "empty_test", batch = "s79Audit")
    public static void malformedDebuffIdDoesNotCrash(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        InfectionData data = InfectionData.get(player);
        data.addDebuff(new InfectionData.DebuffEntry("not a valid id ???", 0, 100, true));
        MedicalItemEffects.applyMedkit(player);
        helper.assertTrue(data.getDebuffs().isEmpty(), "F03: аптечка очистила запись с битым id без исключения");

        InfectionData.DebuffEntry bad = new InfectionData.DebuffEntry("bad id / effect", 0, 100, true);
        PlayerDebuffHandler.applyDebuff(player, data, bad);
        helper.assertTrue(data.getDebuffs().isEmpty(), "F03: битый id не добавился и не уронил applyDebuff");
        helper.succeed();
    }

    /** F04: битый #тег в storageBlocks не роняет проверку хранилища, валидный id продолжает работать. */
    @GameTest(template = "empty_test", batch = "s79Audit")
    public static void invalidStorageTagDoesNotCrash(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(new BlockPos(1, 1, 1));
        level.setBlock(pos, Blocks.CHEST.defaultBlockState(), 3);
        List<String> saved = new ArrayList<>();
        for (String s : Config.STORAGE_BLOCKS.get()) {
            saved.add(s);
        }
        try {
            Config.STORAGE_BLOCKS.set(List.of("#bad id ???", "minecraft:chest"));
            helper.assertTrue(StorageIndex.isStorage(level.getBlockState(pos), level, pos),
                    "F04: битый #тег пропущен, валидный minecraft:chest найден");
        } finally {
            Config.STORAGE_BLOCKS.set(saved);
        }
        helper.succeed();
    }

    /** F07: interruptUseOnMovement по умолчанию не трогает применение, включённый — прерывает при движении. */
    @GameTest(template = "empty_test", batch = "s79Audit")
    public static void movementInterruptsMedicalUseWhenEnabled(GameTestHelper helper) {
        boolean saved = Config.USE_INTERRUPT_ON_MOVEMENT.get();
        try {
            Player player = helper.makeMockPlayer(GameType.SURVIVAL);
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Outbreak.PILLS.get()));
            Outbreak.PILLS.get().use(helper.getLevel(), player, InteractionHand.MAIN_HAND);
            helper.assertTrue(player.isUsingItem(), "F07: применение началось");

            Config.USE_INTERRUPT_ON_MOVEMENT.set(false);
            player.setDeltaMovement(0.3, 0.0, 0.0);
            MedicalInterruptHandler.onPlayerTickPost(new PlayerTickEvent.Post(player));
            helper.assertTrue(player.isUsingItem(), "F07: при false движение не прерывает применение");

            Config.USE_INTERRUPT_ON_MOVEMENT.set(true);
            MedicalInterruptHandler.onPlayerTickPost(new PlayerTickEvent.Post(player));
            helper.assertTrue(!player.isUsingItem(), "F07: при true движение прерывает применение");
        } finally {
            Config.USE_INTERRUPT_ON_MOVEMENT.set(saved);
        }
        helper.succeed();
    }

    /** F08: variantWeightScale=0 отключает специальные виды, значение 1.0 сохраняет выбор. */
    @GameTest(template = "empty_test", batch = "s79Audit")
    public static void variantWeightScaleAffectsPick(GameTestHelper helper) {
        double saved = Config.VARIANT_WEIGHT_SCALE.get();
        try {
            Config.VARIANT_WEIGHT_SCALE.set(0.0);
            helper.assertTrue(ZombieVariants.pick(9, helper.getLevel().getRandom()) == null,
                    "F08: при variantWeightScale=0 специальные виды не выбираются");
            Config.VARIANT_WEIGHT_SCALE.set(1.0);
            helper.assertTrue(ZombieVariants.pick(9, helper.getLevel().getRandom()) != null,
                    "F08: при variantWeightScale=1.0 специальные виды выбираются");
        } finally {
            Config.VARIANT_WEIGHT_SCALE.set(saved);
        }
        helper.succeed();
    }

    /** F11/F12 (S79.3): resetAll очищает очередь замен и статические кэши, не падая. */
    @GameTest(template = "empty_test", batch = "s79Audit")
    public static void resetAllClearsStaticQueues(GameTestHelper helper) {
        ServerLevel level = helper.getLevel().getServer().overworld();
        InfectedZombie zombie = new InfectedZombie(level);
        zombie.setPos(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        MobReplacementHandler.queueExisting(zombie, level);
        helper.assertTrue(MobReplacementHandler.pendingCount() > 0, "F11: очередь замен непуста до сброса");
        OutbreakStateReset.resetAll();
        helper.assertTrue(MobReplacementHandler.pendingCount() == 0,
                "F11: OutbreakStateReset.resetAll очищает очередь замен");
        helper.succeed();
    }

    /** F10: при количестве трофеев > 1 каждый ItemEntity получает независимый ItemStack. */
    @GameTest(template = "empty_test", batch = "s79Audit")
    public static void bossTrophyDropsUseIndependentStacks(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        Vec3 at = helper.absolutePos(new BlockPos(2, 2, 2)).getCenter();
        InfectedZombie boss = new InfectedZombie(level);
        boss.setPos(at.x, at.y, at.z);
        BossSpawnHandler.dropTrophy(level, boss, new ItemStack(Outbreak.BOSS_SERUM.get()), 2);
        var drops = level.getEntitiesOfClass(ItemEntity.class, AABB.ofSize(at, 4.0, 4.0, 4.0),
                item -> item.getItem().is(Outbreak.BOSS_SERUM.get()));
        helper.assertTrue(drops.size() == 2, "F10: выпало два трофея, найдено " + drops.size());
        helper.assertTrue(drops.get(0).getItem() != drops.get(1).getItem(),
                "F10: ItemEntity не делят один и тот же экземпляр ItemStack");
        drops.forEach(ItemEntity::discard);
        helper.succeed();
    }
}
