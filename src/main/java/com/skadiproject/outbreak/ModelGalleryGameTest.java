package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest стенда моделей (S14.6): число зомби равно числу записей группы,
 * {@code clear} убирает всех, лимиты не затрагиваются.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ModelGalleryGameTest {

    @GameTest(template = "empty_test", batch = "s146Gallery")
    public void gallerySpawnsEveryVariant(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().x,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getY() + 1.0,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().z);
        int placed = ModelGallery.spawn(helper.getLevel(), player, ModelGallery.Group.VARIANTS, 1.0);
        helper.assertTrue(placed == 14, "ожидалось 14 видов, поставлено " + placed);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s146Gallery")
    public void gallerySpawnsBosses(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().x,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getY() + 1.0,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().z);
        int placed = ModelGallery.spawn(helper.getLevel(), player, ModelGallery.Group.BOSSES, 1.0);
        helper.assertTrue(placed == 5, "ожидалось 5 боссов, поставлено " + placed);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s146Gallery")
    public void gallerySpawnsCarriers(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().x,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getY() + 1.0,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().z);
        int placed = ModelGallery.spawn(helper.getLevel(), player, ModelGallery.Group.CARRIERS, 1.0);
        helper.assertTrue(placed == 24, "ожидалось 24 носителя (16 прежних + 8 новых 27–34), поставлено " + placed);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s146Gallery")
    public void allGroupCountsAddUp(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().x,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getY() + 1.0,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().z);
        int placed = ModelGallery.spawn(helper.getLevel(), player, ModelGallery.Group.ALL, 1.0);
        // 14 видов + 5 боссов + 24 носителя + зомби-житель = 44
        helper.assertTrue(placed == 44, "в группе all ожидалось 44, поставлено " + placed);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s146Gallery")
    public void clearRemovesAll(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().x,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getY() + 1.0,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().z);
        ModelGallery.spawn(helper.getLevel(), player, ModelGallery.Group.VARIANTS, 1.0);
        int before = countGallery(helper);
        helper.assertTrue(before == 14, "до clear должно быть 14 галерейных, найдено " + before);
        int removed = ModelGallery.clear(helper.getLevel());
        helper.assertTrue(removed == 14, "clear убрал " + removed + ", ожидалось 14");
        int after = countGallery(helper);
        helper.assertTrue(after == 0, "после clear осталось " + after + " галерейных зомби");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s146Gallery")
    public void respawnReplacesPreviousGallery(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().x,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getY() + 1.0,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().z);
        ModelGallery.spawn(helper.getLevel(), player, ModelGallery.Group.VARIANTS, 1.0);
        ModelGallery.spawn(helper.getLevel(), player, ModelGallery.Group.BOSSES, 1.0);
        int count = countGallery(helper);
        helper.assertTrue(count == 5, "после переспавна должно остаться 5, найдено " + count);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s146Gallery")
    public void galleryNotCountedInLimits(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().x,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getY() + 1.0,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().z);
        int worldBefore = ZombieCapHandler.countInWorld(helper.getLevel());
        ModelGallery.spawn(helper.getLevel(), player, ModelGallery.Group.VARIANTS, 1.0);
        int worldAfter = ZombieCapHandler.countInWorld(helper.getLevel());
        helper.assertTrue(worldAfter == worldBefore,
                "галерея не должна попадать в лимит: было " + worldBefore + ", стало " + worldAfter);
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s146Gallery")
    public void galleryZombiesArePassive(GameTestHelper helper) {
        var player = helper.makeMockPlayer(GameType.CREATIVE);
        player.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().x,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getY() + 1.0,
                helper.absolutePos(new net.minecraft.core.BlockPos(2, 2, 2)).getCenter().z);
        ModelGallery.spawn(helper.getLevel(), player, ModelGallery.Group.VARIANTS, 1.0);
        for (var z : ModelGallery.all(helper.getLevel())) {
            helper.assertTrue(z.isNoAi(), "галерейный зомби должен быть без ИИ");
            helper.assertTrue(z.isInvulnerable(), "галерейный зомби должен быть неуязвим");
            helper.assertTrue(z.isPersistenceRequired(), "галерейный зомби не должен исчезать");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s146Gallery")
    public void originCodesMatchMobOrigins(GameTestHelper helper) {
        helper.assertTrue(ModelGallery.originFor("origin_cow") == MobOrigins.COW, "cow");
        helper.assertTrue(ModelGallery.originFor("origin_skeleton") == MobOrigins.SKELETON, "skeleton");
        helper.assertTrue(ModelGallery.originFor("origin_rabbit") == MobOrigins.RABBIT, "rabbit");
        helper.assertTrue(ModelGallery.originFor("origin_bee") == MobOrigins.BEE, "bee");
        helper.assertTrue(ModelGallery.originFor("origin_dolphin") == MobOrigins.DOLPHIN, "dolphin");
        helper.assertTrue(ModelGallery.originFor("origin_fox") == MobOrigins.FOX, "fox");
        helper.assertTrue(ModelGallery.originFor("origin_goat") == MobOrigins.GOAT, "goat");
        helper.assertTrue(ModelGallery.originFor("origin_llama") == MobOrigins.LLAMA, "llama");
        helper.assertTrue(ModelGallery.originFor("origin_panda") == MobOrigins.PANDA, "panda");
        helper.assertTrue(ModelGallery.originFor("origin_polar_bear") == MobOrigins.POLAR_BEAR, "polar_bear");
        helper.assertTrue(ModelGallery.originFor("origin_wolf") == MobOrigins.WOLF, "wolf");
        helper.assertTrue(ModelGallery.originFor("нет_такого") == 0, "неизвестный id → 0");
        helper.succeed();
    }

    private static int countGallery(GameTestHelper helper) {
        return ModelGallery.all(helper.getLevel()).size();
    }
}
