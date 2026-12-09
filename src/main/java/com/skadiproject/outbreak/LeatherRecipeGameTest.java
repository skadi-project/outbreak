package com.skadiproject.outbreak;

import java.util.ArrayList;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.3.1 (S41.1): тесты рецепта «гнилая плоть + антисептик → кожа»
 * ({@code outbreak:leather_from_rotten_flesh}, PLAN.md 1.3.1 раздел 4).
 *
 * <p>Образец — {@code InfectionDataGameTest.antisepticCleansInfectedMeat}:
 * рецепт через {@code RecipeManager} (правило 17), остаток антисептика —
 * {@code getCraftingRemainingItem} (прочность −1, сломанный не возвращается).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class LeatherRecipeGameTest {

    /**
     * Рецепт собирается из гнилой плоти и антисептика, даёт кожу;
     * остаток антисептика — с прочностью −1, сломанный не возвращается.
     */
    @GameTest(template = "empty_test", batch = "s411Leather", timeoutTicks = 200)
    public static void rottenFleshCuresIntoLeather(GameTestHelper helper) {
        var manager = helper.getLevel().getRecipeManager();

        // --- Рецепт: rotten_flesh + antiseptic -> leather ---
        var stacks = new ArrayList<ItemStack>();
        stacks.add(new ItemStack(Items.ROTTEN_FLESH));
        stacks.add(new ItemStack(Outbreak.ANTISEPTIC.get()));
        while (stacks.size() < 9) {
            stacks.add(ItemStack.EMPTY);
        }
        CraftingInput input = CraftingInput.of(3, 3, stacks);
        var recipe = manager.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .filter(r -> r.id().getNamespace().equals(Outbreak.MODID)
                        && r.id().getPath().equals("leather_from_rotten_flesh"));
        helper.assertTrue(recipe.isPresent(),
                "Рецепт outbreak:leather_from_rotten_flesh не найден или не совпадает");
        if (recipe.isPresent()) {
            ItemStack result = recipe.get().value().assemble(input, helper.getLevel().registryAccess());
            helper.assertTrue(result.is(Items.LEATHER),
                    "Рецепт должен давать кожу, получено " + result.getItem());
        }

        // --- Остаток антисептика: прочность -1 (универсальный getCraftingRemainingItem) ---
        ItemStack fresh = new ItemStack(Outbreak.ANTISEPTIC.get());
        ItemStack remainder = Outbreak.ANTISEPTIC.get().getCraftingRemainingItem(fresh);
        helper.assertTrue(!remainder.isEmpty() && remainder.is(Outbreak.ANTISEPTIC.get()),
                "Антисептик возвращается после крафта кожи");
        helper.assertTrue(remainder.getDamageValue() == fresh.getDamageValue() + 1,
                "Остаток антисептика имеет прочность -1 (damage "
                        + remainder.getDamageValue() + ", было " + fresh.getDamageValue() + ")");

        // --- Сломанный антисептик не возвращается ---
        ItemStack worn = new ItemStack(Outbreak.ANTISEPTIC.get());
        worn.setDamageValue(worn.getMaxDamage() - 1);
        ItemStack broken = Outbreak.ANTISEPTIC.get().getCraftingRemainingItem(worn);
        helper.assertTrue(broken.isEmpty(),
                "Сломанный антисептик не возвращается после крафта кожи");

        // --- Рецепт не конфликтует с очисткой мяса: другой результат ---
        var meatStacks = new ArrayList<ItemStack>();
        meatStacks.add(new ItemStack(Outbreak.INFECTED_MEAT.get()));
        meatStacks.add(new ItemStack(Outbreak.ANTISEPTIC.get()));
        while (meatStacks.size() < 9) {
            meatStacks.add(ItemStack.EMPTY);
        }
        var meatRecipe = manager.getRecipeFor(RecipeType.CRAFTING,
                CraftingInput.of(3, 3, meatStacks), helper.getLevel());
        helper.assertTrue(meatRecipe.isEmpty()
                        || !meatRecipe.get().value()
                                .assemble(CraftingInput.of(3, 3, meatStacks), helper.getLevel().registryAccess())
                                .is(Items.LEATHER),
                "Очистка мяса по-прежнему даёт говядину, а не кожу (конфликта нет)");
        helper.succeed();
    }

    /** Ачивка книги рецептов зарегистрирована и ссылается на рецепт (образец infected_meat_clean). */
    @GameTest(template = "empty_test", batch = "s411Leather")
    public static void leatherRecipeAdvancementExists(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var advancement = server.getAdvancements()
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Outbreak.MODID,
                        "recipes/misc/leather_from_rotten_flesh"));
        helper.assertTrue(advancement != null,
                "Ачивка книги рецептов leather_from_rotten_flesh зарегистрирована");
        helper.succeed();
    }
}
