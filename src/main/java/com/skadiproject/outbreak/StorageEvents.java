package com.skadiproject.outbreak;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Обновление индекса хранилищ (S7.7): при установке блока игроком или
 * существом — добавление в индекс, при поломке (BlockDropsEvent приходит
 * после удаления блока) — удаление позиции. События дёшевы: это только
 * запись/удаление позиции в map по чанку.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class StorageEvents {

    private StorageEvents() {
    }

    @SubscribeEvent
    public static void onBlockPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel().isClientSide()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        BlockPos pos = event.getPos();
        BlockState state = level.getBlockState(pos);
        if (StorageIndex.isStorage(state, level, pos)) {
            StorageIndex.index(level, pos);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.debug("[Outbreak] Storage indexed at {}", pos.toShortString());
            }
        }
        // S60.2: установка ящика с припасами не наследует «хвост» очереди
        // стягивания от разрушенного ящика на той же позиции
        if (state.is(Outbreak.SUPPLY_CRATE.get())) {
            SupplyDropHandler.forgetCrate(pos);
        }
    }

    @SubscribeEvent
    public static void onBlockDrops(BlockDropsEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        // Событие приходит после удаления блока; убираем позицию из индекса
        // безусловно (протухшие позиции чистятся и при чтении индекса)
        StorageIndex.unindex(level, event.getPos());
    }
}
