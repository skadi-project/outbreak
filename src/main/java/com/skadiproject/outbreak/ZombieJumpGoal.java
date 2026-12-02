package com.skadiproject.outbreak;

import java.util.EnumSet;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Умение JUMP (S7.2, PLAN.md раздел 4, волна 3): зомби прыгает через
 * препятствие в 1 блок. Срабатывает, когда зомби упёрся в стенку высотой 1
 * (горизонтальное столкновение), над препятствием и за ним есть проход.
 *
 * <p>Прыжок: ванильная вертикальная скорость прыжка (0.42) плюс импульс к
 * препятствию — пролетает над блоком и продолжает путь. Умение включается
 * только при знании цели (идёт к игроку), иначе зомби прыгали бы на месте.
 */
public class ZombieJumpGoal extends Goal {

    /** Горизонтальный импульс прыжка (ванильный прыжок вверх — 0.42 по Y). */
    private static final double JUMP_FORWARD = 0.3;

    private final InfectedZombie zombie;
    private int cooldown;

    public ZombieJumpGoal(InfectedZombie zombie) {
        this.zombie = zombie;
        this.setFlags(EnumSet.of(Flag.JUMP, Flag.MOVE));
    }

    @Override
    public boolean canUse() {
        if (cooldown > 0) {
            cooldown--;
            return false;
        }
        // Прыгает только идущий к цели зомби, упёршийся в препятствие
        return zombie.onGround() && zombie.getTarget() != null
                && zombie.horizontalCollision
                && findJumpDirection() != null;
    }

    @Override
    public boolean canContinueToUse() {
        return false; // одиночный прыжок; повторно — после следующего столкновения
    }

    @Override
    public void start() {
        Direction dir = findJumpDirection();
        if (dir != null) {
            // Вертикаль — ванильная сила прыжка, горизонталь — к препятствию
            Vec3 current = zombie.getDeltaMovement();
            zombie.setDeltaMovement(
                    current.x + dir.getStepX() * JUMP_FORWARD,
                    Math.max(current.y, 0.42),
                    current.z + dir.getStepZ() * JUMP_FORWARD);
            cooldown = 10;
            zombie.hasImpulse = true;
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.debug("[Outbreak] Zombie {} jumped over a 1-block obstacle ({})",
                        zombie.getId(), dir);
            }
        }
    }

    /**
     * Ищет направление, в котором через одно препятствие высотой 1 есть
     * проход: блок на уровне ног — твёрдый (препятствие), два блока над ним
     * — проходимые (пролетим), за препятствием — земля и проход.
     */
    private Direction findJumpDirection() {
        BlockPos feet = zombie.blockPosition();
        for (Direction dir : Direction.Plane.HORIZONTAL) {
            BlockPos obstacle = feet.relative(dir);
            BlockState obstacleState = zombie.level().getBlockState(obstacle);
            if (!obstacleState.blocksMotion()) {
                continue; // там, куда прыгаем, и так проход — столкновение не с этим
            }
            // Над препятствием должно быть место для пролёта
            if (zombie.level().getBlockState(obstacle.above()).blocksMotion()
                    || zombie.level().getBlockState(obstacle.above(2)).blocksMotion()) {
                continue;
            }
            // За препятствием — проход на уровне ног и земля (иначе прыгать некуда)
            BlockPos beyond = obstacle.relative(dir);
            if (zombie.level().getBlockState(beyond).blocksMotion()
                    || zombie.level().getBlockState(beyond.above()).blocksMotion()) {
                continue;
            }
            if (!zombie.level().getBlockState(below(beyond)).blocksMotion()) {
                continue;
            }
            return dir;
        }
        return null;
    }

    private static BlockPos below(BlockPos pos) {
        return pos.below();
    }
}
