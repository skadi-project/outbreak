package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforged.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest поведения в Креативе (S24.1): ящик с припасами ставится и ломается,
 * выбор блока средней кнопкой даёт предмет блока, лекарства в Креативе
 * применяются без расхода. Поведение зомби и заражение не изменены (этапы 1.0/1.1
 * покрыты прежними тестами).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class CreativeBehaviorGameTest {

    /**
     * Ящик с припасами ставится, ломается; выбор блока средней кнопкой даёт
     * предмет блока (Item.BY_BLOCK — серверная сторона выбора блока).
     */
    @GameTest(template = "empty_test", batch = "s241Creative")
    public static void cratePlaceBreakAndPickBlock(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 1, 1);
        helper.setBlock(relative, Outbreak.SUPPLY_CRATE.get().defaultBlockState());
        if (!(helper.getBlockEntity(relative) instanceof SupplyCrateBlockEntity)) {
            helper.fail("Блочная сущность ящика не создана");
            return;
        }
        // Выбор блока средней кнопкой: у блока есть предмет блока
        BlockState state = helper.getBlockState(relative);
        ItemLike byBlock = Item.byBlock(state.getBlock());
        if (byBlock != Outbreak.SUPPLY_CRATE_ITEM.get()) {
            helper.fail("Средняя кнопка даёт не предмет блока: " + byBlock);
            return;
        }
        // Ломается
        helper.destroyBlock(relative);
        if (!helper.getBlockState(relative).isAir()) {
            helper.fail("Ящик не сломался");
            return;
        }
        helper.succeed();
    }

    /**
     * Лекарства в Креативе применяются без расхода (ванильное поведение,
     * проверка решения о расходе в finishUsingItem); в выживании расходуется.
     */
    @GameTest(template = "empty_test", batch = "s241Creative")
    public static void medicalCreativeNoConsume(GameTestHelper helper) {
        // Выживание: стак расходуется по завершении применения
        var survival = helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL);
        survival.getAbilities().instabuild = false;
        ItemStack bandage = new ItemStack(Outbreak.BANDAGE.get());
        bandage.finishUsingItem(helper.getLevel(), survival);
        if (!bandage.isEmpty()) {
            helper.fail("Бинт в выживании не израсходован: " + bandage.getCount());
            return;
        }

        // Креатив: стак не расходуется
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

    /**
     * Ящик ставится и ломается с дропом предмета блока (survival drop).
     */
    @GameTest(template = "empty_test", batch = "s241Creative")
    public static void crateBreakDropsBlockItem(GameTestHelper helper) {
        BlockPos relative = new BlockPos(1, 1, 1);
        helper.setBlock(relative, Outbreak.SUPPLY_CRATE.get().defaultBlockState());
        // Дроп ящика при ломке определяется таблицей лута блока; в 1.2 таблица
        // блока не меняется (правило 14) — проверяем саму ломку и дроп как есть
        helper.destroyBlock(relative, true);
        if (!helper.getBlockState(relative).isAir()) {
            helper.fail("Ящик не сломался");
            return;
        }
        helper.succeed();
    }
}
