package com.skadiproject.outbreak;

import java.util.List;
import java.util.Map;
import java.util.function.IntSupplier;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * 1.3.1 (S39.2): дополнительный дроп заражённых носителей — материалы
 * оригинала (PLAN.md 1.3.1 раздел 2.1, SPEC 1.2; перечень обновлён
 * указанием человека 2026-12-08: нити вместо паутины, кроличья лапка
 * вместо кожи у кролика, перо у курицы).
 *
 * <p>Таблица «код носителя → материалы»: паук — нити и паучий глаз;
 * пещерный паук — нити и паучий глаз; скелет — кость; корова и лошадь — кожа;
 * кролик — кроличья лапка; курица — перо;
 * овца — белая шерсть (д2). Материал падает при одном броске
 * {@code drops.extraChance} на убийство (вызов из
 * {@code InfectedZombie.dropCustomDeathLoot}); боссы и двойники игрока
 * дополнительного дропа не дают (д4).
 *
 * <p>Гнилая плоть с заражённых животных — отдельный бросок (S39.3).
 */
public final class InfectedDrops {

    /** Материал носителя: предмет и границы числа (вычисляются из конфига при броске). */
    private record Material(java.util.function.Supplier<Item> item,
            java.util.function.IntSupplier minCount,
            java.util.function.IntSupplier maxCount) {
    }

    /**
     * Код носителя → материал. Числа: у коровы/лошади диапазон
     * {@code leatherCount..leatherCount+1} (1-2 по умолчанию), у овцы —
     * {@code woolCount..woolCount+1} (1-2), у пауков, кролика и курицы —
     * фикс (SPEC 1.2, решения 18 и 25 в PROGRESS.md).
     */
    private static final Material STRING = fixed(() -> Items.STRING, () -> Config.DROPS_STRING_COUNT.get());
    private static final Material SPIDER_EYE = fixed(() -> Items.SPIDER_EYE, () -> Config.DROPS_SPIDER_EYE_COUNT.get());
    private static final Material LEATHER = material(() -> Items.LEATHER,
            () -> Config.DROPS_LEATHER_COUNT.get(), () -> Config.DROPS_LEATHER_COUNT.get() + 1);

    private static final Map<Integer, List<Material>> MATERIALS = Map.ofEntries(
            Map.entry(MobOrigins.SKELETON, List.of(fixed(() -> Items.BONE, () -> Config.DROPS_BONE_COUNT.get()))),
            Map.entry(MobOrigins.SPIDER, List.of(STRING, SPIDER_EYE)),
            Map.entry(MobOrigins.CAVE_SPIDER, List.of(STRING, SPIDER_EYE)),
            Map.entry(MobOrigins.COW, List.of(LEATHER)),
            Map.entry(MobOrigins.HORSE, List.of(LEATHER)),
            Map.entry(MobOrigins.RABBIT, List.of(fixed(() -> Items.RABBIT_FOOT, () -> Config.DROPS_RABBIT_FOOT_COUNT.get()))),
            Map.entry(MobOrigins.CHICKEN, List.of(fixed(() -> Items.FEATHER, () -> Config.DROPS_FEATHER_COUNT.get()))),
            Map.entry(MobOrigins.SHEEP, List.of(material(() -> Items.WHITE_WOOL,
                    () -> Config.DROPS_WOOL_COUNT.get(), () -> Config.DROPS_WOOL_COUNT.get() + 1))));

    private InfectedDrops() {
    }

    private static Material material(java.util.function.Supplier<Item> item,
            java.util.function.IntSupplier min, java.util.function.IntSupplier max) {
        return new Material(item, min, max);
    }

    private static Material fixed(java.util.function.Supplier<Item> item, IntSupplier count) {
        return material(item, count, count);
    }

    /**
     * Материал носителя по коду (для тестов и дропа): предмет и границы числа.
     *
     * @return null — код не в таблице дополнительного дропа
     */
    public static Material materialFor(int origin) {
        var materials = MATERIALS.get(origin);
        return materials == null ? null : materials.getFirst();
    }

    /**
     * Дополнительный дроп материалов оригинала и гнилая плоть с животных:
     * один бросок {@code drops.extraChance} на смерть для материала и
     * отдельный бросок {@code drops.rottenFleshChance} для гнилой плоти.
     * Не дропает: выключенный конфиг, босс, двойник игрока (д4).
     */
    public static void dropFor(InfectedZombie zombie, net.minecraft.server.level.ServerLevel level) {
        if (!Config.DROPS_ENABLED.get()) {
            return;
        }
        if (zombie.getPlayerUuid() != null || BossSpawnHandler.isBoss(zombie)) {
            return; // д4: двойник игрока и боссы дополнительного дропа не дают
        }
        dropMaterial(zombie, level);
        dropRottenFlesh(zombie, level);
    }

    /** Материал носителя: бросок extraChance, число в границах материала (SPEC 1.2). */
    private static void dropMaterial(InfectedZombie zombie, net.minecraft.server.level.ServerLevel level) {
        // S76.2 (владелец): заражённая коза (origin GOAT) роняет козий рог маленьким шансом (10%)
        if (zombie.getOrigin() == MobOrigins.GOAT && level.getRandom().nextInt(100) < 10) {
            zombie.spawnAtLocation(new ItemStack(net.minecraft.world.item.Items.GOAT_HORN));
        }
        var materials = MATERIALS.get(zombie.getOrigin());
        if (materials == null) {
            return;
        }
        if (level.random.nextInt(100) >= Config.DROPS_EXTRA_CHANCE.get()) {
            return;
        }
        for (Material material : materials) {
            int min = material.minCount().getAsInt();
            int max = Math.max(min, material.maxCount().getAsInt());
            int count = min + (max > min ? level.random.nextInt(max - min + 1) : 0);
            if (count > 0) {
                zombie.spawnAtLocation(new ItemStack(material.item().get(), count));
            }
        }
    }

    /**
     * 1.3.1 (S39.3, SPEC 1.3): гнилая плоть с заражённых животных
     * (origin 21-30) — отдельный бросок {@code drops.rottenFleshChance},
     * число в границах {@code drops.rottenFleshMin..Max} (0-2 по умолчанию).
     * У не-животных гнилую плоть даёт ванильная таблица зомби (д3) —
     * второй гнилой плоти не появляется.
     */
    private static void dropRottenFlesh(InfectedZombie zombie, net.minecraft.server.level.ServerLevel level) {
        if (!zombie.isAnimalOrigin()) {
            return;
        }
        if (level.random.nextInt(100) >= Config.DROPS_ROTTEN_FLESH_CHANCE.get()) {
            return;
        }
        int min = Config.DROPS_ROTTEN_FLESH_MIN.get();
        int max = Math.max(min, Config.DROPS_ROTTEN_FLESH_MAX.get());
        int count = min + (max > min ? level.random.nextInt(max - min + 1) : 0);
        if (count > 0) {
            zombie.spawnAtLocation(new ItemStack(net.minecraft.world.item.Items.ROTTEN_FLESH, count));
        }
    }

    /** 1.3.1 (S39.4): предмет материала по коду; null — код не в таблице. */
    public static Item itemFor(int origin) {
        Material material = materialFor(origin);
        return material == null ? null : material.item().get();
    }

    /** 1.3.1 (S39.4): границы [min, max] числа материала по коду; null — код не в таблице. */
    public static int[] boundsFor(int origin) {
        Material material = materialFor(origin);
        return material == null ? null
                : new int[] { material.minCount().getAsInt(), material.maxCount().getAsInt() };
    }
}
