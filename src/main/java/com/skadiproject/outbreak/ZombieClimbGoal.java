package com.skadiproject.outbreak;

import java.util.EnumSet;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;

/**
 * Умение CLIMB (S7.5, PLAN.md раздел 4, волна 6): зомби взбирается по
 * вертикальным стенам (поведение паука).
 *
 * <p>Уперся в стену (horizontalCollision), идя к цели выше себя — зомби
 * включается флаг «на стене» ({@link InfectedZombie#onClimbable()}): ваниль
 * перестаёт давать падать и поднимает сущность со скоростью лазания.
 * Скалолаз лезет быстрее (множитель в конфиге).
 */
public class ZombieClimbGoal extends Goal {

    private final InfectedZombie zombie;

    public ZombieClimbGoal(InfectedZombie zombie) {
        this.zombie = zombie;
        this.setFlags(EnumSet.of(Flag.JUMP, Flag.MOVE));
    }

    /**
     * Скорость подъёма по стене (тика/блоки): ванильные 0.2 — как у паука
     * в {@code LivingEntity}; Скалолаз умножает на свой множитель.
     */
    private double climbSpeed() {
        double speed = Config.CLIMB_SPEED.get();
        if ("climber".equals(zombie.getVariantId())) {
            speed *= Config.CLIMBER_SPEED_MULTIPLIER.get();
        }
        return speed;
    }

    @Override
    public boolean canUse() {
        if (zombie.level().isClientSide() || zombie.getTarget() == null) {
            return false;
        }
        // Лезет только упершись в стену, когда цель заметно выше
        return zombie.horizontalCollision
                && zombie.getTarget().getY() > zombie.getY() + 0.5;
    }

    @Override
    public boolean canContinueToUse() {
        return canUse();
    }

    @Override
    public void start() {
        zombie.setClimbing(true);
        // S14.4: поза лазания (конечности врозь)
        zombie.setAbilityState(com.skadiproject.outbreak.AbilityState.CLIMB, 20);
    }

    @Override
    public void tick() {
        if (!(zombie.level() instanceof ServerLevel) || !zombie.horizontalCollision) {
            return;
        }
        zombie.setClimbing(true);
        zombie.setAbilityState(com.skadiproject.outbreak.AbilityState.CLIMB, 20);
        // Подъём: ванильный handleOnClimbable пропускает положительную
        // вертикальную скорость как есть (клампит только падение до -0.15)
        var motion = zombie.getDeltaMovement();
        zombie.setDeltaMovement(motion.x, climbSpeed(), motion.z);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.debug("[Outbreak] Zombie {} climbing (speed={})",
                    zombie.getId(), String.format("%.2f", climbSpeed()));
        }
    }

    @Override
    public void stop() {
        zombie.setClimbing(false);
    }
}
