package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * S61.1: рецепт «гнилая плоть + антисептик → кожа»
 * ({@code outbreak:leather_from_rotten_flesh}, расход антисептика по
 * PLAN.md 1.3.1 раздел 4): 4 плоти + 1 антисептик → 4 кожи; 3 плоти —
 * без результата; 8 плоти без второго антисептика одним крафтом не
 * сходятся (с одним остаётся 4 плоти); два крафта по 4 плоти + 2
 * антисептика — 8 кожи. Остаток антисептика: прочность −1, сломанный
 * не возвращается.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class LeatherRecipeGameTest {

    /** S61.1: 4 плоти + 1 антисептик → 4 кожи; 3 — нет; 8 одним крафтом — нет. */
    @GameTest(template = "empty_test", batch = "s611LeatherRecipe", timeoutTicks = 200)
    public static void rottenFleshCuresIntoLeather(GameTestHelper helper) {
        RecipeManager manager = helper.getLevel().getRecipeManager();

        // 4 плоти + 1 антисептик → 4 кожи
        CraftingInput fourFlesh = craftingOf(rotten(4), antiseptic(1));
        Optional<RecipeHolder<CraftingRecipe>> recipe = leatherRecipe(manager, helper, fourFlesh);
        helper.assertTrue(recipe.isPresent(),
                "Рецепт outbreak:leather_from_rotten_flesh: 4 плоти + 1 антисептик должен совпадать");
        ItemStack result = recipe.map(r -> r.value().assemble(fourFlesh, helper.getLevel().registryAccess()))
                .orElse(ItemStack.EMPTY);
        helper.assertTrue(result.getCount() == 4 && result.is(Items.LEATHER),
                "4 плоти + 1 антисептик дают 4 кожи, получено " + result.getCount() + " " + result.getItem());

        // 3 плоти + антисептик — результата нет
        helper.assertTrue(leatherRecipe(manager, helper, craftingOf(rotten(3), antiseptic(1))).isEmpty(),
                "3 плоти с антисептиком результата не дают");

        // 8 плоти + 1 антисептик одним крафтом не сходятся (2-й антисептик
        // нужен на второй крафт; с одним — 4 кожи, 4 плоти остаются)
        helper.assertTrue(leatherRecipe(manager, helper, craftingOf(rotten(8), antiseptic(1))).isEmpty(),
                "8 плоти с одним антисептиком одним крафтом не сходятся (нужны 2 антисептика на два крафта)");

        // Два крафта по 4 плоти + 2 антисептика — 8 кожи суммарно
        ItemStack first = leatherRecipe(manager, helper, craftingOf(rotten(4), antiseptic(1)))
                .map(r -> r.value().assemble(craftingOf(rotten(4), antiseptic(1)), helper.getLevel().registryAccess()))
                .orElse(ItemStack.EMPTY);
        ItemStack second = leatherRecipe(manager, helper, craftingOf(rotten(4), antiseptic(1)))
                .map(r -> r.value().assemble(craftingOf(rotten(4), antiseptic(1)), helper.getLevel().registryAccess()))
                .orElse(ItemStack.EMPTY);
        helper.assertTrue(first.getCount() + second.getCount() == 8 && first.is(Items.LEATHER) && second.is(Items.LEATHER),
                "8 плоти + 2 антисептика дают 8 кожи суммарно: " + first.getCount() + " + " + second.getCount());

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
        List<ItemStack> meatStacks = new ArrayList<>();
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
    @GameTest(template = "empty_test", batch = "s611LeatherRecipe")
    public static void leatherRecipeAdvancementExists(GameTestHelper helper) {
        var server = helper.getLevel().getServer();
        var advancement = server.getAdvancements()
                .get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Outbreak.MODID,
                        "recipes/misc/leather_from_rotten_flesh"));
        helper.assertTrue(advancement != null,
                "Ачивка книги рецептов leather_from_rotten_flesh зарегистрирована");
        helper.succeed();
    }

    private static Optional<RecipeHolder<CraftingRecipe>> leatherRecipe(RecipeManager manager, GameTestHelper helper,
            CraftingInput input) {
        return manager.getRecipeFor(RecipeType.CRAFTING, input, helper.getLevel())
                .filter(r -> r.id().getNamespace().equals(Outbreak.MODID)
                        && r.id().getPath().equals("leather_from_rotten_flesh"));
    }

    private static List<ItemStack> rotten(int count) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(new ItemStack(Items.ROTTEN_FLESH));
        }
        return out;
    }

    private static List<ItemStack> antiseptic(int count) {
        List<ItemStack> out = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            out.add(new ItemStack(Outbreak.ANTISEPTIC.get()));
        }
        return out;
    }

    private static CraftingInput craftingOf(List<ItemStack> flesh, List<ItemStack> antiseptic) {
        List<ItemStack> all = new ArrayList<>();
        all.addAll(flesh);
        all.addAll(antiseptic);
        while (all.size() < 9) {
            all.add(ItemStack.EMPTY);
        }
        return CraftingInput.of(3, 3, all);
    }
}