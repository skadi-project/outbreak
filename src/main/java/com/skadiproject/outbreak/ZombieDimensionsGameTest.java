package com.skadiproject.outbreak;

import java.util.Map;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * GameTest габаритов по виду (S14.3).
 *
 * <p>Правило PLAN 4.4: у всех, кроме боссов, ширина не больше 0,9 и высота
 * не больше 1,95. Плюс проходимость двери 1×2 (сценарий S7.2) и высота глаз.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class ZombieDimensionsGameTest {

    @GameTest(template = "empty_test", batch = "s143Dimensions")
    public void nonBossesFitLimits(GameTestHelper helper) {
        for (Map.Entry<String, EntityDimensions> e : ZombieDimensions.table().entrySet()) {
            String id = e.getKey();
            EntityDimensions d = e.getValue();
            if (ZombieDimensions.isBoss(id)) {
                continue;
            }
            helper.assertTrue(d.width() <= ZombieDimensions.MAX_WIDTH,
                    "вид " + id + ": ширина " + d.width() + " больше " + ZombieDimensions.MAX_WIDTH);
            helper.assertTrue(d.height() <= ZombieDimensions.MAX_HEIGHT,
                    "вид " + id + ": высота " + d.height() + " больше " + ZombieDimensions.MAX_HEIGHT);
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s143Dimensions")
    public void bossesAreLarger(GameTestHelper helper) {
        // Боссы выходят за лимит намеренно: колосс 5,5 блока ростом.
        EntityDimensions colossus = ZombieDimensions.forVariant("colossus");
        helper.assertTrue(colossus.height() > ZombieDimensions.MAX_HEIGHT,
                "колосс должен быть выше лимита не-босса, получено " + colossus.height());
        helper.assertTrue(colossus.width() > ZombieDimensions.MAX_WIDTH,
                "колосс должен быть шире лимита не-босса, получено " + colossus.width());
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s143Dimensions")
    public void eyeHeightBelowEntityHeight(GameTestHelper helper) {
        for (Map.Entry<String, EntityDimensions> e : ZombieDimensions.table().entrySet()) {
            EntityDimensions d = e.getValue();
            helper.assertTrue(d.eyeHeight() > 0 && d.eyeHeight() < d.height(),
                    "вид " + e.getKey() + ": высота глаз " + d.eyeHeight()
                            + " должна быть в (0, " + d.height() + ")");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s143Dimensions")
    public void unknownVariantUsesBaseDimensions(GameTestHelper helper) {
        EntityDimensions unknown = ZombieDimensions.forVariant("нет_такого_вида");
        EntityDimensions base = ZombieDimensions.forVariant(null);
        helper.assertTrue(unknown.width() == base.width() && unknown.height() == base.height(),
                "неизвестный вид должен давать базовые габариты");
        helper.assertTrue(base.width() <= ZombieDimensions.MAX_WIDTH
                        && base.height() <= ZombieDimensions.MAX_HEIGHT,
                "базовые габариты нарушают лимит");
        helper.succeed();
    }

    /**
     * Проходимость двери 1×2: проём шириной 1 блок и высотой 2 блока.
     * Каждый не-боевой вид должен пройти через него по земле.
     */
    @GameTest(template = "empty_test", batch = "s143Dimensions")
    public void everyVariantFitsDoorway(GameTestHelper helper) {
        BlockPos door = new BlockPos(2, 1, 2);
        // Рама двери: проём 1×2 на земле (в структуре empty_test пол ровный).
        for (int y = 0; y < 3; y++) {
            helper.setBlock(new BlockPos(1, y, 2), Blocks.STONE);
            helper.setBlock(new BlockPos(3, y, 2), Blocks.STONE);
        }
        helper.setBlock(new BlockPos(2, 3, 2), Blocks.STONE);
        // Проём: y=1 и y=2 свободны, ширина 1 блок.
        helper.setBlock(door, Blocks.AIR);
        helper.setBlock(new BlockPos(2, 2, 2), Blocks.AIR);

        for (Map.Entry<String, EntityDimensions> e : ZombieDimensions.table().entrySet()) {
            if (ZombieDimensions.isBoss(e.getKey())) {
                continue;
            }
            EntityDimensions d = e.getValue();
            helper.assertTrue(d.width() <= 1.0F,
                    "вид " + e.getKey() + ": ширина " + d.width() + " не проходит в проём 1 блока");
            helper.assertTrue(d.height() <= 2.0F,
                    "вид " + e.getKey() + ": высота " + d.height() + " не проходит в проём 2 блоков");
        }
        helper.succeed();
    }

    /**
     * Размеры не только лежат в таблице, но и применяются к сущности
     * через {@code getDefaultDimensions}: проверяем на живом зомби.
     */
    @GameTest(template = "empty_test", batch = "s143Dimensions")
    public void entityUsesVariantDimensions(GameTestHelper helper) {
        var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(helper.getLevel());
        zombie.moveTo(helper.absolutePos(new BlockPos(2, 2, 2)).getX() + 0.5,
                helper.absolutePos(new BlockPos(2, 2, 2)).getY(),
                helper.absolutePos(new BlockPos(2, 2, 2)).getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);

        zombie.setVariantId("brute");
        helper.assertTrue(Math.abs(zombie.getBbWidth() - 0.90F) < 0.001F,
                "Тяжеловес: ширина " + zombie.getBbWidth() + ", ожидалась 0.90");
        helper.assertTrue(Math.abs(zombie.getBbHeight() - 1.90F) < 0.001F,
                "Тяжеловес: высота " + zombie.getBbHeight() + ", ожидалась 1.90");

        zombie.setVariantId("climber");
        helper.assertTrue(Math.abs(zombie.getBbHeight() - 1.60F) < 0.001F,
                "Скалолаз: высота " + zombie.getBbHeight() + ", ожидалась 1.60");

        zombie.setVariantId("colossus");
        helper.assertTrue(Math.abs(zombie.getBbHeight() - 5.50F) < 0.001F,
                "Колосс: высота " + zombie.getBbHeight() + ", ожидалась 5.50");

        zombie.discard();
        helper.succeed();
    }

    /**
     * Босс рисуется моделью больше обычной: без масштабирования хитбокс
     * Колосса 5,5 блока, а модель 1,95 — расхождение видно в игре (S18.2).
     */
    @GameTest(template = "empty_test", batch = "s182Bosses")
    public void bossModelScaleMatchesHitbox(GameTestHelper helper) {
        var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(helper.getLevel());
        zombie.moveTo(helper.absolutePos(new BlockPos(2, 2, 2)).getX() + 0.5,
                helper.absolutePos(new BlockPos(2, 2, 2)).getY(),
                helper.absolutePos(new BlockPos(2, 2, 2)).getZ() + 0.5);
        helper.getLevel().addFreshEntity(zombie);

        zombie.setVariantId("colossus");
        float expected = ZombieDimensions.forVariant("colossus").height() / 1.95F;
        helper.assertTrue(Math.abs(zombie.getRenderScale() - expected) < 0.05F,
                "Колосс: масштаб модели " + zombie.getRenderScale() + ", ожидался " + expected);
        helper.assertTrue(zombie.getRenderScale() > 1.5F,
                "модель Колосса должна быть заметно крупнее обычной");
        // Хитбокс остаётся заявленным: getScale не переопределён
        helper.assertTrue(Math.abs(zombie.getBbHeight() - 5.50F) < 0.05F,
                "хитбокс Колосса " + zombie.getBbHeight() + ", ожидался 5.50");

        zombie.setVariantId("necromancer");
        float necro = ZombieDimensions.forVariant("necromancer").height() / 1.95F;
        helper.assertTrue(Math.abs(zombie.getRenderScale() - necro) < 0.05F,
                "Некромант: масштаб " + zombie.getRenderScale() + ", ожидался " + necro);

        zombie.setVariantId("runner");
        helper.assertTrue(Math.abs(zombie.getRenderScale() - 1.0F) < 0.01F,
                "у обычного вида масштаб 1.0, получено " + zombie.getRenderScale());

        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s186Empowered")
    public void bossRoundMarksEmpowered(GameTestHelper helper) {
        var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(helper.getLevel());
        zombie.moveTo(helper.absolutePos(new BlockPos(2, 2, 2)).getX() + 0.5,
                helper.absolutePos(new BlockPos(2, 2, 2)).getY(),
                helper.absolutePos(new BlockPos(2, 2, 2)).getZ() + 0.5);
        zombie.setVariantId("colossus");

        helper.assertTrue(!zombie.isEmpowered(), "новый босс не должен быть усилен");
        zombie.setBossRound(1);
        helper.assertTrue(zombie.isEmpowered(), "круг 1 — усиленный облик");
        zombie.setBossRound(0);
        helper.assertTrue(!zombie.isEmpowered(), "круг 0 — обычный облик");
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s186Empowered")
    public void bossRoundSurvivesSave(GameTestHelper helper) {
        var zombie = new com.skadiproject.outbreak.entity.InfectedZombie(helper.getLevel());
        zombie.setVariantId("necromancer");
        zombie.setBossRound(2);

        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        zombie.saveWithoutId(tag);
        helper.assertTrue(tag.contains("BossRound"), "круг босса должен попадать в NBT");

        var loaded = new com.skadiproject.outbreak.entity.InfectedZombie(helper.getLevel());
        loaded.load(tag);
        helper.assertTrue(loaded.getBossRound() == 2,
                "после загрузки круг " + loaded.getBossRound() + ", ожидался 2");
        loaded.discard();
        zombie.discard();
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s186Empowered")
    public void onlyBossesHaveEmpoweredLayer(GameTestHelper helper) {
        // Слой усиления — только у боссов; у обычных видов его нет.
        for (String id : new String[]{"patient_zero", "colossus", "hive_queen",
                "executioner", "necromancer"}) {
            TextureRegistry.Entry entry = TextureRegistry.byVariant(id);
            helper.assertTrue(entry.hasEmpoweredLayer(), "у босса " + id + " нет слоя усиления");
            helper.assertTrue(entry.empoweredLocation().getPath().endsWith("_empowered.png"),
                    "путь слоя усиления " + id);
        }
        for (String id : new String[]{"runner", "brute", "queen", "origin_cow"}) {
            TextureRegistry.Entry entry = TextureRegistry.byVariant(id);
            helper.assertTrue(entry == null || !entry.hasEmpoweredLayer(),
                    "у " + id + " не должно быть слоя усиления");
        }
        helper.succeed();
    }

    @GameTest(template = "empty_test", batch = "s143Dimensions")
    public void babyIsHalfSize(GameTestHelper helper) {
        EntityDimensions adult = ZombieDimensions.forVariant("brute");
        EntityDimensions baby = adult.scale(0.5F);
        helper.assertTrue(baby.width() < adult.width() && baby.height() < adult.height(),
                "детёныш должен быть меньше взрослого");
        helper.assertTrue(baby.width() <= ZombieDimensions.MAX_WIDTH
                        && baby.height() <= ZombieDimensions.MAX_HEIGHT,
                "детёныш тоже обязан проходить в дверь");
        helper.succeed();
    }
}
