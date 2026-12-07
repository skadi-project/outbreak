package com.skadiproject.outbreak;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S29.1/S29.3: перелив редкой сыворотки босса ({@code PLAN.md} 1.2.1, раздел 4).
 *
 * <p>Перелив включён компонентом {@code ENCHANTMENT_GLINT_OVERRIDE} в свойствах
 * предмета — как у зачарованного золотого яблока. Это свойство предмета, а не
 * стека, поэтому перелив получают и стеки из миров 1.2.0, и лут босса.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class BossSerumGlintGameTest {

    /** Перелив включён у любого стека сыворотки. */
    @GameTest(template = "empty_test", batch = "s29Serum")
    public static void serumHasGlint(GameTestHelper helper) {
        ItemStack serum = new ItemStack(Outbreak.BOSS_SERUM.get());
        helper.assertTrue(serum.hasFoil(), "У редкой сыворотки должен быть перелив");
        // Стек из «старого мира»: данные стека не менялись, свойство предмета работает
        ItemStack legacy = new ItemStack(Outbreak.BOSS_SERUM.get(), 4);
        helper.assertTrue(legacy.hasFoil(), "Перелив есть и у стека из четырёх штук (старый мир)");
        helper.succeed();
    }

    /** Перелив ровно как у эталона — зачарованного золотого яблока. */
    @GameTest(template = "empty_test", batch = "s29Serum")
    public static void glintMatchesEnchantedGoldenApple(GameTestHelper helper) {
        ItemStack serum = new ItemStack(Outbreak.BOSS_SERUM.get());
        ItemStack apple = new ItemStack(net.minecraft.world.item.Items.ENCHANTED_GOLDEN_APPLE);
        helper.assertTrue(apple.hasFoil(), "Эталон: у зачарованного яблока перелив есть");
        helper.assertTrue(serum.hasFoil() == apple.hasFoil(),
                "Перелив сыворотки должен совпадать с эталоном");
        helper.succeed();
    }

    /** Другие лекарства мода перелив не получили. */
    @GameTest(template = "empty_test", batch = "s29Serum")
    public static void otherMedicalItemsHaveNoGlint(GameTestHelper helper) {
        var items = new net.minecraft.world.item.Item[] {
                Outbreak.BANDAGE.get(), Outbreak.PILLS.get(), Outbreak.MEDKIT.get(),
                Outbreak.EMPTY_SYRINGE.get(), Outbreak.ANTIDOTE_SYRINGE.get(),
                Outbreak.ANTISEPTIC.get(), Outbreak.INFECTED_MEAT.get()};
        for (var item : items) {
            ItemStack stack = new ItemStack(item);
            helper.assertFalse(stack.hasFoil(),
                    "У " + item.getDescriptionId() + " не должно быть перелива");
        }
        helper.succeed();
    }

    /** Редкость и цвет названия сохранены (PLAN.md 4.2). */
    @GameTest(template = "empty_test", batch = "s29Serum")
    public static void serumRarityPreserved(GameTestHelper helper) {
        ItemStack serum = new ItemStack(Outbreak.BOSS_SERUM.get());
        helper.assertTrue(serum.getRarity() == Rarity.EPIC,
                "Редкость сыворотки должна остаться EPIC, а не " + serum.getRarity());
        helper.assertTrue(Outbreak.BOSS_SERUM.get().getDefaultMaxStackSize() == 4,
                "Стек остаётся 4, а не " + Outbreak.BOSS_SERUM.get().getDefaultMaxStackSize());
        helper.succeed();
    }
}
