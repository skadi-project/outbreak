package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;

/**
 * S4.7: в Нижнем мире враждебные мобы не спавнятся (PLAN.md раздел 9):
 * Нижний мир — источник заражения, а не поле боя. Натуральные источники
 * спавна блокируются всегда, независимо от волны (командные спавны и
 * яйца призыва работают — иначе невозможно ничего проверить).
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class NetherSpawnHandler {

    @SubscribeEvent
    public static void onFinalizeSpawn(FinalizeSpawnEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        if (!(event.getEntity() instanceof Mob mob)) {
            return;
        }
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        if (level.dimension() != Level.NETHER) {
            return;
        }
        if (!(mob instanceof Enemy)) {
            return;
        }
        if (!ZombieCapHandler.isCappedSpawnType(event.getSpawnType())) {
            return;
        }
        event.setSpawnCancelled(true);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Nether spawn blocked: {} ({}) at ({}, {}, {})",
                    mob.getType(), event.getSpawnType(), mob.getX(), mob.getY(), mob.getZ());
        }
    }
}
