package com.skadiproject.outbreak;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.4.0 (S46.1): тесты предмета «шина» — рецепт через RecipeManager,
 * запись в под-таблице лута, наличие предмета/модели/локализации.
 * Действие шины — S46.2 (LimbMedicalGameTest).
 *
 * <p>Образцы: прогоны рецепта и лут-таблицы из
 * {@code InfectionDataGameTest} (1.3.1, S41.4).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class SplintItemGameTest {

    @GameTest(template = "empty_test", batch = "s461Splint")
    public static void splintRecipeCraftable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var recipeManager = level.getServer().getRecipeManager();

        // Рецепт зарегистрирован
        ResourceLocation recipeId = ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "splint");
        var recipe = recipeManager.byKey(recipeId);
        helper.assertTrue(recipe.isPresent(), "Рецепт outbreak:splint существует");
        helper.assertTrue(recipe.get().value() instanceof CraftingRecipe,
                "Рецепт шины — крафтовый");

        // Ачивка разблокировки рецепта существует
        var advancement = level.getServer().getAdvancements()
                .get(ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "recipes/misc/splint"));
        helper.assertTrue(advancement != null, "Ачивка recipes/misc/splint существует");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s461Splint")
    public static void splintInMedicalLootTable(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        // Под-таблица medical_loot: шина весом 12 (между антисептиком 20 и шприцем 10)
        var table = level.getServer().reloadableRegistries().getLootTable(
                net.minecraft.resources.ResourceKey.create(net.minecraft.core.registries.Registries.LOOT_TABLE,
                        ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "chests/medical_loot")));
        var params = new net.minecraft.world.level.storage.loot.LootParams.Builder(level)
                .withParameter(net.minecraft.world.level.storage.loot.parameters.LootContextParams.ORIGIN,
                        helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)).getCenter())
                .create(net.minecraft.world.level.storage.loot.parameters.LootContextParamSets.CHEST);

        // Прогон: шина выпадает в разумной доле (вес 12 из 125)
        Item splint = Outbreak.SPLINT.get();
        int hits = 0;
        int rolls = 300;
        // 1.4.2: один датчик с фиксированным seed на все броски — выборка
        // детерминирована и несмещённа. При общем random полоса 6–14% на 300
        // бросков давала ~2% сбоев на прогон; seed на каждый бросок нельзя:
        // соседние seed LCG дают коррелированные потоки (замер: 6–59 из 300)
        long seed = 2026L;
        net.minecraft.util.RandomSource random = net.minecraft.util.RandomSource.create(seed);
        for (int i = 0; i < rolls; i++) {
            List<ItemStack> stacks = new ArrayList<>(table.getRandomItems(params, random));
            for (ItemStack stack : stacks) {
                if (stack.is(splint)) {
                    hits++;
                    break;
                }
            }
        }
        // 12/125 = 9.6%: ждём 6–14% при 300 бросках (детерминированно 28/300)
        double share = hits / (double) rolls;
        Outbreak.LOGGER.info("[Outbreak][CHECK] splint loot share {} ({}/{}) at fixed seed {}",
                String.format(java.util.Locale.ROOT, "%.1f%%", share * 100), hits, rolls, seed);
        helper.assertTrue(share > 0.06 && share < 0.14,
                "Шина в луте с весом ~9.6%: " + (share * 100) + "% (" + hits + "/" + rolls + ")");
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s461Splint")
    public static void splintItemRegistered(GameTestHelper helper) {
        // Предмет в реестре, модель и локализация существуют (проверка ресурсов
        // через список assets мода невозможна в GameTest — ключи проверены
        // текстурным тестом 1.3.1; здесь реестр и свойства)
        Item splint = Outbreak.SPLINT.get();
        helper.assertTrue(splint instanceof MedicalItem, "Шина — MedicalItem");
        MedicalItem medical = (MedicalItem) splint;
        helper.assertTrue(medical.useKind() == MedicalItem.UseKind.SPLINT,
                "UseKind.SPLINT");
        helper.assertTrue(new ItemStack(splint).getMaxStackSize() == 16, "Стак до 16");

        // Длительность применения из конфига (5 секунд по умолчанию)
        int useTicks = medical.getUseDuration(new ItemStack(splint),
                helper.makeMockPlayer(net.minecraft.world.level.GameType.SURVIVAL));
        helper.assertTrue(useTicks == Config.LIMB_SPLINT_USE_SECONDS.get() * 20,
                "Длительность = limb.splintUseSeconds: " + useTicks + " тиков");
        helper.succeed();
    }
}
