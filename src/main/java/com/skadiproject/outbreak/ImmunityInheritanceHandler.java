package com.skadiproject.outbreak;

import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;

/**
 * 1.4.2 (S58.2): наследование иммунитета при разведении — просьба владельца
 * по итогам проверки {@code checks/CHECK-S58.2-01.md}.
 *
 * <p>Потомство двух животных с иммунитетом (вылеченных антидотом) рождается
 * обычным и иммунным: носителем оно не становится ни при появлении, ни при
 * смене волны, ни при загрузке чанка. Так вылеченные животные восстанавливают
 * поголовье.
 *
 * <p>Допущение: иммунитет наследуется, только когда иммунны оба родителя.
 * Пара с одним иммунным родителем живёт по общему правилу волны.
 *
 * <p>Событие приходит до добавления детёныша в мир ({@code Animal.
 * spawnChildFromBreeding}); приоритет LOWEST — чтобы видеть детёныша
 * окончательного, даже если другой мод заменил его в этом событии.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class ImmunityInheritanceHandler {

    private ImmunityInheritanceHandler() {
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onBabySpawn(BabyEntitySpawnEvent event) {
        if (event.getChild() == null || event.getParentA().level().isClientSide()) {
            return;
        }
        if (inheritsImmunity(event.getParentA(), event.getParentB())) {
            InfectionImmunity.grant(event.getChild());
        }
    }

    /** Рождается ли потомство иммунным: да, когда иммунны оба родителя. */
    static boolean inheritsImmunity(Entity parentA, Entity parentB) {
        return InfectionImmunity.has(parentA) && InfectionImmunity.has(parentB);
    }
}
