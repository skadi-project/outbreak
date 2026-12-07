package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforged.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest поведения в Креативе (S24.1): ящик с припасами ставится и ломается,
 * выбор блока средней кнопкой даёт предмет блока, лекарства в Креативе
 * применяются без расхода. Поведение зомби и заражение не изменены (этапы
 * 1.0/1.1 покрыты прежними тестами, здесь не дублируются).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class CreativeBehaviorGameTest {

    /**
     * Ящик с припасами ставится и ломается; выбор блока средней кнопкой даёт
     * предмет блока (серверная сторона выбора блока — Item.BY_BLOCK).
     */
    @GameTest(template = "empty_test", batch = "s241Creative")
    public static void cratePlaceBreakAndPickBlock(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 1, 1), Outbreak.SUPPLY_CRATE.get().defaultBlockState());
        if (!(helper.getBlockEntity(new BlockPos(1, 1, 1)) instanceof SupplyCrateBlockEntity)) {
            helper.fail("Блочная сущность ящика не создана");
            return;
        }
        // Выбор блока средней кнопкой: у блока зарегистрирован предмет блока
        BlockState state = helper.getBlockState(new BlockPos(1, 1, 1));
        ItemLike byBlock = Item.byBlock(state.getBlock());
        if (byBlock != Outbreak.SUPPLY_CRATE_ITEM.get()) {
            helper.fail("Выбор блока средней кнопкой даёт не предмет блока: " + byBlock);
            return;
        }
        // Ломается (в Креативе дроп не выпадает)
        helper.destroyBlock(new BlockPos(1, 1, 1));
        if (!helper.getBlockState(new BlockPos(1, 1, 1)).isAir()) {
            helper.fail("Ящик не сломался");
            return;
        }
        helper.succeed();
    }

    /**
     * Лекарства в Креативе применяются без расхода (ванильное поведение):
     * расход в finishUsingItem пропускается при hasInfiniteMaterials
     * (Креатив); в выживании расходуется.
     */
    @GameTest(template = "empty_test", batch = "s241Creative")
    public static void medicalCreativeNoConsume(GameTestHelper helper) {
        // Выживание: бинт расходуется по завершении применения
        var survival = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        survival.getAbilities().instabuild = false;
        ItemStack bandage = new ItemStack(Outbreak.BANDAGE.get());
        bandage.finishUsingItem(helper.getLevel(), survival);
        if (!bandage.isEmpty()) {
            helper.fail("Бинт в выживании не израсходован: " + bandage.getCount());
            return;
        }

        // Креатив: шприц не расходуется (instabuild)
        var creative = helper.makeMockPlayer(net.minecraft.world.level.GameType.CREATIVE);
        creative.getAbilities().instabuild = true;
        ItemStack antidote = new ItemStack(Outbreak.ANTIDOTE_SYRINGE.get(), 3);
        antidote.finishUsingItem(helper.getLevel(), creative);
        if (antidote.getCount() != 3) {
            helper.fail("Шприц в Креативе израсходовался: осталось " + antidote.getCount());
            return;
        }
        helper.succeed();
    }
}
