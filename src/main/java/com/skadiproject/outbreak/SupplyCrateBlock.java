package com.skadiproject.outbreak;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Ящик с припасами (S9.2): простая полная текстура (как рельсовый
 * блок-подобный рендер), открывается правым кликом — меню как у сундука.
 *
 * <p>Первое открытие запускает таймер стягивания зомби
 * ({@link SupplyDropHandler#onCrateOpened}).
 */
public class SupplyCrateBlock extends BaseEntityBlock {

    public static final com.mojang.serialization.MapCodec<SupplyCrateBlock> CODEC =
            simpleCodec(SupplyCrateBlock::new);

    @Override
    protected com.mojang.serialization.MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    public SupplyCrateBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        // Простая кубическая модель (blockstate + model, без entity-рендера)
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SupplyCrateBlockEntity(pos, state);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
            Player player, net.minecraft.world.phys.BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof SupplyCrateBlockEntity crate) {
            if (!level.isClientSide) {
                boolean first = crate.markOpened(player);
                if (first) {
                    SupplyDropHandler.onCrateOpened((net.minecraft.server.level.ServerLevel) level, pos, crate);
                }
            }
            player.openMenu(crate);
            return InteractionResult.CONSUME;
        }
        return InteractionResult.PASS;
    }
}
