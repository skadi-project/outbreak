package com.skadiproject.outbreak;

import java.util.EnumSet;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Умение BUILD (S7.4, PLAN.md раздел 4, волна 5): зомби ставит блоки
 * ступеньками и мостами, чтобы добраться до игрока.
 *
 * <p>Блоки — «подобранные» (зомби с умением BUILD подбирает BlockItem с
 * земли: запас пополняется) или «заранее заданные» (стартовый запас из
 * конфига). Ступенька: перед зомби воздух, над ним стена высотой 2+ и есть
 * место встать — блок ставится в воздух перед зомби, дальше зомби
 * запрыгивает (умение JUMP) и повторяет. Мост: впереди провал — блок
 * ставится в воздух над пропастью по ходу к цели. Прораб строит быстрее
 * (кулдаун делится на множитель).
 */
public class ZombieBuildGoal extends Goal {

    private final InfectedZombie zombie;
    /** Оставшийся кулдаун до следующей установки (тики). */
    private int cooldown;
    /** Позиция последней установки (для отладки/тестов). */
    private BlockPos lastPlaced;

    public ZombieBuildGoal(InfectedZombie zombie) {
        this.zombie = zombie;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /** Запас блоков в persistent data (переживает перезапуск, правило 5). */
    private static final String SUPPLY_KEY = "outbreak_build_supply";

    /** Текущий запас блоков зомби. */
    public int supply() {
        return Math.max(0, zombie.getPersistentData().getInt(SUPPLY_KEY));
    }

    /** Изменить запас (подбор блока, установка). */
    public void addSupply(int delta) {
        var data = zombie.getPersistentData();
        data.putInt(SUPPLY_KEY, Math.max(0, supply() + delta));
    }

    /** Позиция последней установленной ступеньки (для тестов). */
    public BlockPos lastPlaced() {
        return lastPlaced;
    }

    /**
     * Строит ли зомби блок прямо сейчас (кулдаун после установки идёт) —
     * для лимита одновременных строящих (S7.8).
     */
    public boolean isBuilding() {
        return this.cooldown > 0 && this.lastPlaced != null;
    }

    /**
     * Кулдаун установки для вида: Прораб строит быстрее (множитель 3).
     */
    private int cooldownTicks() {
        double divisor = "foreman".equals(zombie.getVariantId())
                ? Config.FOREMAN_BUILD_SPEED_MULTIPLIER.get() : 1.0;
        return Math.max(1, (int) Math.round(Config.BUILD_COOLDOWN_TICKS.get() / divisor));
    }

    /**
     * Блок, который ставит зомби (конфиг, по умолчанию булыжник).
     */
    private static Block buildBlock() {
        var id = ResourceLocation.tryParse(Config.BUILD_BLOCK_ID.get());
        if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) {
            return BuiltInRegistries.BLOCK.get(id);
        }
        return net.minecraft.world.level.block.Blocks.COBBLESTONE;
    }

    @Override
    public boolean canUse() {
        return zombie.level() instanceof ServerLevel level
                && zombie.getTarget() != null
                && zombie.onGround()
                && supply() > 0
                && cooldown <= 0
                && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, zombie)
                && findBuildSpot(level) != null
                // S7.8: лимит одновременно строящих зомби рядом с игроком
                && !PerformanceBudget.builderLimitReached(level,
                        zombie.getX(), zombie.getY(), zombie.getZ());
    }

    @Override
    public boolean canContinueToUse() {
        return cooldown > 0 && lastPlaced != null;
    }

    @Override
    public void tick() {
        if (cooldown > 0) {
            cooldown--;
        }
    }

    @Override
    public void start() {
        if (zombie.level() instanceof ServerLevel level) {
            BlockPos pos = findBuildSpot(level);
            if (pos == null) {
                return;
            }
            Block block = buildBlock();
            level.setBlock(pos, block.defaultBlockState(), 3);
            level.playSound(null, pos, block.defaultBlockState().getSoundType().getPlaceSound(),
                    SoundSource.HOSTILE, 0.8F, 1.0F);
            zombie.swing(zombie.getUsedItemHand());
            addSupply(-1);
            cooldown = cooldownTicks();
            lastPlaced = pos;
            var target = zombie.getTarget();
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.debug("[Outbreak] Zombie {} built a step at {} (supply={}, target={})",
                        zombie.getId(), pos.toShortString(), supply(),
                        target == null ? "none" : target.getName().getString());
            }
        }
    }

    @Override
    public void stop() {
        // Кулдаун продолжает тикать в tick(), здесь ничего сбрасывать не нужно
    }

    /**
     * Место установки: клетка перед зомби на уровне ног.
     * Ступенька — там воздух, перед зомби стена (твёрдый блок на уровне
     * головы) и над стеной есть место; мост — там воздух и под ним провал.
     */
    private BlockPos findBuildSpot(ServerLevel level) {
        Direction facing = zombie.getDirection();
        BlockPos feet = zombie.blockPosition();
        BlockPos front = feet.relative(facing);

        // Клетка перед зомби и место над ней должны быть свободны
        BlockState frontState = level.getBlockState(front);
        BlockState aboveFront = level.getBlockState(front.above());
        BlockState aboveFront2 = level.getBlockState(front.above(2));
        if (!frontState.isAir() || !aboveFront.isAir() || !aboveFront2.isAir()) {
            return null;
        }

        boolean targetHigher = zombie.getTarget() != null
                && zombie.getTarget().blockPosition().getY() > feet.getY();

        // Ступенька: цель выше, путь перегорожен стеной через клетку впереди
        // (зомби (1), ступенька (2), стена (3) — на уровне ног и головы).
        // Ставит блок в клетку (2): запрыгивает на неё (умение JUMP),
        // откуда стена ниже относительно новой позиции
        if (targetHigher) {
            BlockPos wallBase = front.relative(facing);
            BlockState wallFeet = level.getBlockState(wallBase);
            BlockState wallHead = level.getBlockState(wallBase.above());
            boolean wallAhead = wallFeet.blocksMotion() && wallHead.blocksMotion();
            if (wallAhead) {
                return front;
            }
            return null;
        }

        // Мост: перед зомби провал (две клетки вниз без опоры) — зомби
        // перекрывает пропасть по ходу к цели
        BlockState belowFront = level.getBlockState(front.below());
        BlockState belowFront2 = level.getBlockState(front.below(2));
        if (belowFront.isAir() && belowFront2.isAir()) {
            return front;
        }
        return null;
    }

    /**
     * Подходит ли предмет как строительный блок (для подбора с земли).
     */
    public static boolean isBuildableItem(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem;
    }
}
