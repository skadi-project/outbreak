package com.skadiproject.outbreak;

import net.minecraft.world.entity.EntityDimensions;

/**
 * Таблица габаритов зомби (S14.3). Одно место, где хранятся ширина, высота
 * и высота глаз; используется сущностью через {@code getDefaultDimensions}.
 *
 * <p>Правило PLAN 4.4: у всех, кроме боссов, ширина не больше 0,9 и
 * высота не больше 1,95 — тогда зомби проходит дверь 1×2 и умения
 * прыжка/ломки 1.0 работают без изменений. Боссы лимитом не ограничены.
 */
public final class ZombieDimensions {

    /** Максимальные габариты не-босса (PLAN 4.4). */
    public static final float MAX_WIDTH = 0.9F;
    public static final float MAX_HEIGHT = 1.95F;

    private static final EntityDimensions BASE = EntityDimensions.scalable(0.6F, 1.95F).withEyeHeight(1.74F);

    /** Вид → габариты. Значения из PLAN 4.4. */
    private static final java.util.Map<String, EntityDimensions> BY_VARIANT = java.util.Map.ofEntries(
            java.util.Map.entry("runner", EntityDimensions.scalable(0.55F, 1.80F).withEyeHeight(1.62F)),
            java.util.Map.entry("brute", EntityDimensions.scalable(0.90F, 1.90F).withEyeHeight(1.70F)),
            java.util.Map.entry("digger", EntityDimensions.scalable(0.60F, 1.90F).withEyeHeight(1.55F)),
            java.util.Map.entry("spitter", EntityDimensions.scalable(0.60F, 1.95F).withEyeHeight(1.74F)),
            java.util.Map.entry("foreman", EntityDimensions.scalable(0.65F, 1.95F).withEyeHeight(1.74F)),
            java.util.Map.entry("screamer", EntityDimensions.scalable(0.60F, 1.90F).withEyeHeight(1.72F)),
            java.util.Map.entry("climber", EntityDimensions.scalable(0.60F, 1.60F).withEyeHeight(1.40F)),
            java.util.Map.entry("tracker", EntityDimensions.scalable(0.60F, 1.70F).withEyeHeight(1.52F)),
            java.util.Map.entry("bomber", EntityDimensions.scalable(0.70F, 1.95F).withEyeHeight(1.74F)),
            java.util.Map.entry("phantom", EntityDimensions.scalable(0.50F, 1.95F).withEyeHeight(1.76F)),
            java.util.Map.entry("armadillo", EntityDimensions.scalable(0.90F, 1.90F).withEyeHeight(1.70F)),
            java.util.Map.entry("toxic", EntityDimensions.scalable(0.70F, 1.95F).withEyeHeight(1.74F)),
            java.util.Map.entry("mutant", EntityDimensions.scalable(0.90F, 1.95F).withEyeHeight(1.74F)),
            java.util.Map.entry("queen", EntityDimensions.scalable(0.90F, 1.95F).withEyeHeight(1.74F)),
            // Боссы: лимит не действует (PLAN 4.4)
            java.util.Map.entry("patient_zero", EntityDimensions.scalable(0.80F, 2.40F).withEyeHeight(2.16F)),
            java.util.Map.entry("colossus", EntityDimensions.scalable(2.40F, 5.50F).withEyeHeight(4.95F)),
            java.util.Map.entry("hive_queen", EntityDimensions.scalable(1.80F, 2.60F).withEyeHeight(2.34F)),
            java.util.Map.entry("executioner", EntityDimensions.scalable(1.00F, 2.60F).withEyeHeight(2.34F)),
            java.util.Map.entry("necromancer", EntityDimensions.scalable(0.70F, 2.30F).withEyeHeight(2.07F)));

    private ZombieDimensions() {
    }

    /**
     * Габариты по виду. Неизвестный вид и пустой id — базовые
     * (ванильные зомби 0,6 × 1,95), они уже соблюдают лимит.
     *
     * <p>У детёныша размер уменьшает сама ванильная сущность
     * ({@code Zombie.isBaby()} → масштаб 0,5).
     */
    public static EntityDimensions forVariant(String variantId) {
        if (variantId == null || variantId.isEmpty()) {
            return BASE;
        }
        return BY_VARIANT.getOrDefault(variantId, BASE);
    }

    /** Габариты для проверки лимита в тестах. */
    public static java.util.Map<String, EntityDimensions> table() {
        return BY_VARIANT;
    }

    /** Босс ли этот вид (лимит не действует). */
    public static boolean isBoss(String variantId) {
        return switch (variantId == null ? "" : variantId) {
            case "patient_zero", "colossus", "hive_queen", "executioner", "necromancer" -> true;
            default -> false;
        };
    }
}
