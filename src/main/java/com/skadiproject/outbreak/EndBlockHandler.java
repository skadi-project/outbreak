package com.skadiproject.outbreak;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;

import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTravelToDimensionEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Энд заблокирован (S10.4, PLAN.md раздел 9: «портал не работает,
 * измерение недоступно»):
 *
 * <ul>
 * <li>Правый клик по раме портала Энда или вставка глаз в раму не
 * активируют портал (событие отменяется, звук отказа, сообщение).</li>
 * <li>Переход в Энд невозможен даже через уже открытый портал
 * ({@link EntityTravelToDimensionEvent} отменяется — защита от порталов,
 * открытых до включения мода или через команды).</li>
 * </ul>
 *
 * <p>Жемчуг Края (S10.4): выпадает из зомби-версий эндерменов —
 * {@code InfectedZombie.dropCustomDeathLoot} (origin ENDERMAN).
 * Шалкеры и элитры недоступны: без Энда нет Хенда и городов Края.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public final class EndBlockHandler {

    private EndBlockHandler() {
    }

    /** Переход в Энд запрещён (гейт для тестов и защиты). */
    public static boolean endTravelBlocked(net.minecraft.resources.ResourceKey<Level> dimension) {
        if (!Config.END_BLOCKED.get()) return false;
        return dimension == Level.END;
    }

    /**
     * Отмена перехода в Энд (любыми способами: портал, команды, кристаллы).
     */
    @SubscribeEvent
    public static void onTravelToDimension(EntityTravelToDimensionEvent event) {
        if (event.getEntity().level().isClientSide()) return;
        if (endTravelBlocked(event.getDimension())) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player) {
                OutbreakSounds.playForPlayer(OutbreakSounds.DENIED, player,
                        SoundSource.BLOCKS, 1.0F, 0.8F);
                player.sendSystemMessage(Component.literal(
                        "§5[Outbreak]§d Портал Энда мёртв: измерение недоступно."));
            }
            Outbreak.LOGGER.info("[Outbreak] End travel blocked for {}",
                    event.getEntity().getName().getString());
        }
    }

    /**
     * Взаимодействие с рамой портала Энда: глаз не вставляется, портал
     * не активируется (клик отменяется на сервере).
     */
    @SubscribeEvent
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        if (event.getLevel().isClientSide()) return;
        var state = event.getLevel().getBlockState(event.getPos());
        if (!Config.END_BLOCKED.get()) return;
        if (state.is(Blocks.END_PORTAL_FRAME) || state.is(Blocks.END_PORTAL)) {
            event.setCanceled(true);
            if (event.getEntity() instanceof ServerPlayer player) {
                OutbreakSounds.playForPlayer(OutbreakSounds.DENIED, player,
                        SoundSource.BLOCKS, 1.0F, 0.8F);
                player.sendSystemMessage(Component.literal(
                        "§5[Outbreak]§d Рама портала Энда мертва: глаз не вставляется."));
            }
            Outbreak.LOGGER.info("[Outbreak] End portal frame use blocked at {}",
                    event.getPos().toShortString());
        }
    }
}
