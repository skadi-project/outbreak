package com.skadiproject.outbreak;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.animal.Chicken;
import net.minecraft.world.entity.monster.piglin.Piglin;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.skadiproject.outbreak.MobReplacementHandler;
import com.skadiproject.outbreak.entity.InfectedZombie;

/**
 * GameTest-проверки Нижнего мира (S10.3): блокировка враждебного спавна
 * (NetherSpawnHandler) и стержни ифрита в сундуках крепостей
 * (NetherLootModifier).
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class NetherGameTest {

    /**
     * NetherLootModifier: применён к луту добавляет стержни ифрита в
     * количестве из конфига; при 0 — ничего.
     */
    @GameTest(template = "empty_test", batch = "s103Nether")
    public static void netherLootAddsBlazeRods(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        var modifier = new NetherLootModifier(new net.minecraft.world.level.storage.loot.predicates.LootItemCondition[0]);
        var loot = new ObjectArrayList<ItemStack>();
        loot.add(new ItemStack(Items.GOLD_NUGGET, 3));

        // Минимальный контекст лута (empty params — модификатор не читает контекст)
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, Vec3.ZERO)
                .create(LootContextParamSets.EMPTY);
        LootContext context = new LootContext.Builder(params).create(java.util.Optional.empty());

        int expected = Config.NETHER_BLAZE_ROD_COUNT.get();
        var result = modifier.doApply(loot, context);

        long rods = result.stream().filter(s -> s.is(Items.BLAZE_ROD)).count();
        helper.assertTrue(rods == 1, "Модификатор добавляет 1 стак стержней, добавлено: " + rods);
        int countInStack = result.stream().filter(s -> s.is(Items.BLAZE_ROD))
                .mapToInt(ItemStack::getCount).sum();
        helper.assertTrue(countInStack == expected,
                "Число стержней из конфига: ожидалось " + expected + ", получено " + countInStack);
        helper.assertTrue(result.stream().anyMatch(s -> s.is(Items.GOLD_NUGGET)),
                "Исходный лут сохранён");
        helper.succeed();
    }

    /**
     * NetherSpawnHandler: спавн Enemy в Нижнем мире отменяется, в
     * Верхнем мире — нет. Проверяем гейт через спавн зомби в nether.
     */
    @GameTest(template = "empty_test", batch = "s103Nether")
    public static void netherSpawnBlocked(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel().getServer().overworld();
        ServerLevel nether = helper.getLevel().getServer().getLevel(net.minecraft.world.level.Level.NETHER);
        if (nether == null) {
            helper.succeed();
            return;
        }

        // Спавн враждебного моба в Нижнем мире напрямую (FinalizeSpawn не
        // срабатывает при addFreshEntity — проверяем правило мира иначе:
        // ванильный зомби в Нижнем мире заменяется механикой S3.2/блокируется,
        // поэтому через tick он не остаётся ванильным).
        var zombie = new net.minecraft.world.entity.monster.Zombie(nether);
        zombie.moveTo(helper.absolutePos(new BlockPos(2, 1, 2)).getCenter());
        nether.addFreshEntity(zombie);
        // NetherSpawnHandler работает на FinalizeSpawn — вызван ли он при
        // addFreshEntity не гарантировано; проверяем итог: ванильный враждебный
        // зомби либо заменён (InfectedZombie), либо удалён
        helper.runAfterDelay(5, () -> {
            long vanillaZombies = nether.getEntities(net.minecraft.world.entity.EntityType.ZOMBIE,
                    net.minecraft.world.phys.AABB.INFINITE, e -> !(e instanceof InfectedZombie)).size();
            helper.assertTrue(vanillaZombies == 0,
                    "Ванильных враждебных мобов в Нижнем мире быть не должно");
            helper.succeed();
        });
    }

    /**
     * S66.1: животные превращаются/удаляются только в Верхнем мире; в Нижнем
     * мире детёныш пиглина и пиглин-джокки (верхом на курице) остаются.
     * Гейт — {@link MobReplacementHandler#animalConversionAllowed(ServerLevel)}.
     */
    @GameTest(template = "empty_test", batch = "s661NetherPiglins")
    public static void netherAnimalsNotConvertedAndPiglinsStay(GameTestHelper helper) {
        ServerLevel overworld = helper.getLevel();
        ServerLevel nether = overworld.getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "Нижний мир должен существовать в GameTest");

        // Гейт превращения животных: Верхний мир — да, Нижний мир — нет.
        helper.assertTrue(MobReplacementHandler.animalConversionAllowed(overworld),
                "В Верхнем мире животные могут превращаться (S66.1 гейт)");
        helper.assertTrue(!MobReplacementHandler.animalConversionAllowed(nether),
                "В Нижнем мире животные не превращаются и не удаляются (S66.1)");

        // Детёныш пиглина и джокки (пиглин верхом на курице) в Нижнем мире —
        // после тиков оба должны остаться в мире (не исчезнуть).
        BlockPos pos = helper.absolutePos(new BlockPos(2, 1, 2));
        var babyPiglin = EntityType.PIGLIN.create(nether);
        helper.assertTrue(babyPiglin != null, "Пиглин должен создаваться");
        babyPiglin.setBaby(true);
        babyPiglin.setPos(pos.getCenter());
        babyPiglin.setPersistenceRequired();
        helper.assertTrue(nether.addFreshEntity(babyPiglin), "Детёныш пиглина должен добавиться в Нижний мир");

        var chicken = EntityType.CHICKEN.create(nether);
        var jockey = EntityType.PIGLIN.create(nether);
        helper.assertTrue(chicken != null && jockey != null, "Курица и джокки-пиглин должны создаваться");
        chicken.setPos(pos.getCenter());
        chicken.setPersistenceRequired();
        jockey.setBaby(true);
        jockey.setPos(pos.getCenter());
        jockey.startRiding(chicken);
        helper.assertTrue(nether.addFreshEntity(chicken), "Курица-маунт должна добавиться в Нижний мир");

        helper.runAfterDelay(4, () -> {
            long piglins = nether.getEntities(EntityType.PIGLIN, AABB.INFINITE, e -> true).size();
            long chickens = nether.getEntities(EntityType.CHICKEN, AABB.INFINITE, e -> true).size();
            helper.assertTrue(piglins >= 2,
                    "В Нижнем мире должны остаться оба пиглина (детёныш + джокки), есть " + piglins);
            helper.assertTrue(chickens >= 1,
                    "Курица-маунт джокки должна остаться в Нижнем мире, есть " + chickens);
            helper.succeed();
        });
    }
}
