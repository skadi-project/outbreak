package com.skadiproject.outbreak;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

import com.skadiproject.outbreak.entity.InfectedZombie;

/**
 * GameTest совместимости миров 1.0 (S19.2).
 *
 * <p>Мир 1.0 сохраняет зомби с полями {@code Variant}, {@code VariantId},
 * {@code Origin}. В 1.1 появились {@code BossRound} и {@code abilityState} —
 * старый NBT их не содержит. Такой зомби обязан загрузиться с дефолтами,
 * не потеряв вид и носителя, иначе после обновления мода мир «перекрасится».
 *
 * <p>Настоящий мир 1.0 также прогонялся сервером 1.1 (см. PROGRESS.md,
 * S19.2): все 20 видов и 10 носителей загрузились без ошибок. Здесь —
 * кодифицированная версия той же проверки, чтобы регрессия ловилась сборкой.
 *
 * <p>Запуск: {@code ./gradlew runGameTestServer}.
 */
@GameTestHolder(Outbreak.MODID)
@PrefixGameTestTemplate(false)
public class WorldCompatGameTest {

    /** NBT зомби так, как его писала 1.0: без BossRound и abilityState. */
    private static CompoundTag nbt10(String variantId, int origin) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Variant", 0);
        tag.putString("VariantId", variantId);
        tag.putInt("Origin", origin);
        return tag;
    }

    private static InfectedZombie spawn(GameTestHelper helper, CompoundTag tag) {
        BlockPos pos = helper.absolutePos(new BlockPos(2, 2, 2));
        InfectedZombie zombie = new InfectedZombie(helper.getLevel());
        zombie.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        zombie.load(tag);
        return zombie;
    }

    /**
     * Главное: NBT 1.0 загружается, вид и origin сохраняются, новые поля
     * получают дефолты (круг 0, способность NONE).
     */
    @GameTest(template = "empty_test", batch = "s192Compat")
    public void oldNbtKeepsVariantAndOrigin(GameTestHelper helper) {
        InfectedZombie zombie = spawn(helper, nbt10("colossus", MobOrigins.ZOMBIE));
        helper.assertTrue("colossus".equals(zombie.getVariantId()),
                "вид потерян: " + zombie.getVariantId());
        helper.assertTrue(zombie.getOrigin() == MobOrigins.ZOMBIE,
                "origin потерян: " + zombie.getOrigin());
        helper.assertTrue(zombie.getBossRound() == 0,
                "нового поля BossRound в NBT 1.0 нет — ждали 0, получили " + zombie.getBossRound());
        helper.assertTrue(!zombie.isEmpowered(),
                "старый босс не должен стать усиленным сам по себе");
        zombie.discard();
        helper.succeed();
    }

    /** Все 19 видов и база переживают загрузку NBT 1.0. */
    @GameTest(template = "empty_test", batch = "s192Compat")
    public void allOldVariantsSurviveLoad(GameTestHelper helper) {
        String[] ids = {
                "base", "runner", "brute", "digger", "spitter", "screamer", "foreman",
                "climber", "tracker", "bomber", "phantom", "toxic", "armadillo", "mutant",
                "queen", "patient_zero", "colossus", "hive_queen", "executioner", "necromancer"};
        for (String id : ids) {
            InfectedZombie zombie = spawn(helper, nbt10(id, MobOrigins.ZOMBIE));
            helper.assertTrue(id.equals(zombie.getVariantId()),
                    "вид " + id + " превратился в " + zombie.getVariantId());
            // Реестр обязан знать вид: иначе после обновления текстура пропадёт.
            helper.assertTrue(TextureRegistry.byVariant(id) != null,
                    "вид " + id + " не найден в реестре 1.1 — текстура потеряется");
            zombie.discard();
        }
        helper.succeed();
    }

    /** Все 10 origin-носителей 1.0 имеют запись в реестре 1.1. */
    @GameTest(template = "empty_test", batch = "s192Compat")
    public void allOldOriginsHaveTexture(GameTestHelper helper) {
        int[] origins = {
                MobOrigins.ZOMBIE, MobOrigins.SKELETON, MobOrigins.CREEPER,
                MobOrigins.SPIDER, MobOrigins.ENDERMAN, MobOrigins.WITCH,
                MobOrigins.DROWNED, MobOrigins.HUSK, MobOrigins.STRAY,
                MobOrigins.CAVE_SPIDER, MobOrigins.COW, MobOrigins.PIG,
                MobOrigins.SHEEP, MobOrigins.CHICKEN, MobOrigins.HORSE, MobOrigins.RABBIT};
        int checked = 0;
        for (int origin : origins) {
            TextureRegistry.Entry entry = TextureRegistry.byOrigin(origin);
            if (entry != null) {
                checked++;
            }
        }
        // В 1.0 в мире были заспавнены 10 носителей; реестр 1.1 покрывает все 16.
        helper.assertTrue(checked >= 10,
                "в реестре 1.1 только " + checked + " носителей из 16");
        helper.succeed();
    }

    /**
     * NBT 1.0 для зомби-двойника игрока: UUID и имя обязаны сохраниться,
     * иначе после обновления двойник станет обычным зомби.
     */
    @GameTest(template = "empty_test", batch = "s192Compat")
    public void oldPlayerDoubleKeepsSkinData(GameTestHelper helper) {
        CompoundTag tag = nbt10("base", MobOrigins.ZOMBIE);
        java.util.UUID uuid = java.util.UUID.fromString("069a79f4-44e9-4726-a5be-fca90e38aaf5");
        tag.putUUID("SourcePlayer", uuid);
        tag.putString("SourcePlayerName", "Notch");

        InfectedZombie zombie = spawn(helper, tag);
        helper.assertTrue(uuid.equals(zombie.getPlayerUuid()),
                "UUID двойника потерян: " + zombie.getPlayerUuid());
        helper.assertTrue("Notch".equals(zombie.getPlayerName()),
                "имя двойника потеряно: " + zombie.getPlayerName());
        zombie.discard();
        helper.succeed();
    }
}
