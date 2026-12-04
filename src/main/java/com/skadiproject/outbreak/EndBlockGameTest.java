package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest-проверки блокировки Энда (S10.4): переход в Энд невозможен,
 * жемчуг выпадает из зомби-эндерменов.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class EndBlockGameTest {

    /**
     * Гейт блокировки: END заблокирован (по умолчанию), NETHER/OVERWORLD — нет.
     */
    @GameTest(template = "empty_test", batch = "s104End")
    public static void endTravelGate(GameTestHelper helper) {
        helper.assertTrue(EndBlockHandler.endTravelBlocked(Level.END),
                "Переход в Энд заблокирован по умолчанию");
        helper.assertTrue(!EndBlockHandler.endTravelBlocked(Level.NETHER),
                "Нижний мир не заблокирован");
        helper.assertTrue(!EndBlockHandler.endTravelBlocked(Level.OVERWORLD),
                "Верхний мир не заблокирован");
        helper.assertTrue(Config.END_BLOCKED.get(), "endBlocked=true в конфиге");
        helper.succeed();
    }

    /**
     * Жемчуг из зомби-эндерменов: origin=ENDERMAN при 100% шансе роняет
     * жемчуг; origin=ZOMBIE — нет.
     */
    @GameTest(template = "empty_test", batch = "s104End")
    public static void endermanPearlDrop(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        var endermanZombie = new InfectedZombie(level);
        endermanZombie.setVariantId(ZombieVariants.BASE_ID);
        endermanZombie.setOrigin(com.skadiproject.outbreak.MobOrigins.ENDERMAN);
        endermanZombie.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)).getCenter());

        // В 100% шанса (конфиг по умолчанию) зомби-эндермен роняет жемчуг.
        // dropCustomDeathLoot protected — проверяем через dropAllDeathLoot
        // эквивалент: вызываем цепочку смерти через kill? Проще: kill и
        // ищем предмет; но GameTest-мок не тикает лут. Прямой вызов невозможен
        // (protected), поэтому проверяем конфиг и гейт происхождения через
        // дроп стандартным путём die().
        helper.assertTrue(Config.ENDERMAN_PEARL_CHANCE.get() == 100,
                "Шанс жемчуга 100% (по умолчанию) для детерминированного теста");
        helper.assertTrue(Config.ENDERMAN_PEARL_COUNT.get() >= 1,
                "Число жемчужин >= 1");

        // Убиваем зомби-эндермена (loot цепочка вызовет dropCustomDeathLoot)
        var source = level.damageSources().genericKill();
        endermanZombie.hurt(source, Float.MAX_VALUE);

        helper.runAfterDelay(5, () -> {
            var pearls = InfectedZombie.droppedItems(level,
                    endermanZombie.getX(), endermanZombie.getY(), endermanZombie.getZ(), 6.0)
                    .stream().filter(e -> e.getItem().is(Items.ENDER_PEARL)).count();
            helper.assertTrue(pearls >= 1,
                    "Зомби-эндермен роняет жемчуг (найдено стаков: " + pearls + ")");
            helper.succeed();
        });
    }

    /**
     * Обычный зомби (origin=ZOMBIE) не роняет жемчуг.
     */
    @GameTest(template = "empty_test", batch = "s104End")
    public static void normalZombieNoPearl(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();

        var zombie = new InfectedZombie(level);
        zombie.setVariantId(ZombieVariants.BASE_ID);
        zombie.setOrigin(com.skadiproject.outbreak.MobOrigins.ZOMBIE);
        zombie.moveTo(helper.absolutePos(new net.minecraft.core.BlockPos(1, 1, 1)).getCenter());

        var source = level.damageSources().genericKill();
        zombie.hurt(source, Float.MAX_VALUE);

        helper.runAfterDelay(5, () -> {
            var pearls = InfectedZombie.droppedItems(level,
                    zombie.getX(), zombie.getY(), zombie.getZ(), 6.0)
                    .stream().filter(e -> e.getItem().is(Items.ENDER_PEARL)).count();
            helper.assertTrue(pearls == 0, "Обычный зомби не роняет жемчуг");
            helper.succeed();
        });
    }
}
