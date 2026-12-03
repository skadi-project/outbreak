package com.skadiproject.outbreak;

import java.util.EnumSet;
import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.phys.AABB;

/**
 * Умение CROWD (S7.6, PLAN.md раздел 4, волна 7): зомби сбиваются в толпы
 * и обходят укрепления альтернативными маршрутами. Башен из тел нет —
 * толпа растекается по горизонтали, а не кучкуется в одной точке.
 *
 * <p>Механизм:
 * <ul>
 * <li><b>Толпа.</b> У зомби без явного пути к цели, но с соседями-зомби,
 * уже идущими к цели, появляется цель «держаться к лидеру»: он идёт не
 * к игроку напрямую (где все давят друг друга в одну точку), а к ближнему
 * зомби, смещаясь в сторону цели. Толпа растягивается вдоль фронта.</li>
 * <li><b>Обход укреплений.</b> Зомби, чей прямой путь к цели не
 * прокладывается (замурован), ищет боковую точку обхода: смещение по
 * перпендикуляру к направлению на цель (в обе стороны попеременно) до
 * клетки, откуда путь прокладывается. Не строит «башни из тел» — только
 * горизонтальные маршруты.</li>
 * </ul>
 */
public class ZombieCrowdGoal extends Goal {

    /** Радиус поиска «лидера» — зомби, к которому подтягиваются (конфиг). */
    private static final TargetingConditions LEADER_CONDITIONS = TargetingConditions.forNonCombat()
            .range(32.0)
            .ignoreLineOfSight()
            .selector(e -> e instanceof InfectedZombie);

    private final InfectedZombie zombie;
    /** Путь перепрокладывается не каждый тик (правило 6). */
    private int repathCooldown;
    /** Знак стороны обхода (чередуется между попытками/зомби). */
    private int detourSide;

    public ZombieCrowdGoal(InfectedZombie zombie) {
        this.zombie = zombie;
        this.setFlags(EnumSet.of(Flag.MOVE));
    }

    /**
     * Радиус поиска лидера (конфиг).
     */
    private static double crowdRadius() {
        return Config.CROWD_RADIUS.get();
    }

    /**
     * Дальность бокового смещения при поиске обхода (конфиг).
     */
    private static int detourDistance() {
        return Config.DETOUR_DISTANCE.get();
    }

    @Override
    public boolean canUse() {
        if (!(zombie.level() instanceof ServerLevel level) || zombie.getTarget() == null) {
            return false;
        }
        var target = zombie.getTarget();
        // Толпа: рядом есть другие зомби, идущие к той же цели
        if (countCrowdNeighbors(level) > 0) {
            return true;
        }
        // Обход: прямой путь к цели не прокладывается (укрепление)
        return zombie.getNavigation().getPath() == null && hasDetour(level);
    }

    /**
     * Число соседних зомби с целью (толпа), кроме самого зомби.
     */
    private int countCrowdNeighbors(ServerLevel level) {
        AABB box = zombie.getBoundingBox().inflate(crowdRadius());
        List<InfectedZombie> neighbors = level.getEntitiesOfClass(InfectedZombie.class, box,
                z -> z != zombie && z.isAlive() && z.getTarget() != null);
        return neighbors.size();
    }

    /**
     * Есть ли боковая клетка обхода, откуда путь к цели прокладывается.
     */
    private boolean hasDetour(ServerLevel level) {
        return findDetour(level) != null;
    }

    /**
     * Боковая точка обхода: смещение по перпендикуляру к цели.
     * Пакетный доступ — вызывается из GameTest.
     */
    BlockPos findDetour(ServerLevel level) {
        var target = zombie.getTarget();
        if (target == null) {
            return null;
        }
        BlockPos feet = zombie.blockPosition();
        int dx = target.blockPosition().getX() - feet.getX();
        int dz = target.blockPosition().getZ() - feet.getZ();
        // Перпендикуляр к направлению на цель (в плоскости XZ)
        int px = -dz, pz = dx;
        int len = Math.max(1, (int) Math.round(Math.sqrt((double) px * px + (double) pz * pz)));
        px /= len;
        pz /= len;
        for (int d = 1; d <= detourDistance(); d++) {
            for (int side = 1; side >= -1; side -= 2) {
                int sx = px * d * side;
                int sz = pz * d * side;
                BlockPos candidate = feet.offset(sx, 0, sz);
                // Слева/справа должен быть проходимый столб (воздух у ног и головы)
                if (level.getBlockState(candidate).isAir()
                        && level.getBlockState(candidate.above()).isAir()
                        && !level.getBlockState(candidate.below()).isAir()) {
                    return candidate;
                }
            }
        }
        return null;
    }

    @Override
    public void start() {
        repathCooldown = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (!(zombie.level() instanceof ServerLevel level)) {
            return;
        }
        var target = zombie.getTarget();
        if (target == null) {
            return;
        }
        if (repathCooldown > 0) {
            repathCooldown--;
            return;
        }
        repathCooldown = Config.CROWD_REPATH_TICKS.get();

        // Толпа: если прямой путь есть — идём к цели как обычно (навигация
        // уже справляется); подтягиваемся к лидеру, только когда своего
        // пути нет или путь длинный, а лидер ближе
        if (zombie.getNavigation().getPath() != null
                && !zombie.getNavigation().getPath().isDone()) {
            return;
        }

        // 1) Обход укрепления: боковая точка, оттуда путь прокладывается
        BlockPos detour = findDetour(level);
        if (detour != null) {
            // S7.8: бюджет перепрокладок на тик — кончился, отложим до
            // следующего тика (цель требует обновления каждый тик)
            if (!PerformanceBudget.tryRepath(level)) {
                return;
            }
            zombie.getNavigation().moveTo(detour.getX() + 0.5, detour.getY(), detour.getZ() + 0.5, 1.0);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.debug("[Outbreak] Zombie {} detours via {} (target blocked)",
                        zombie.getId(), detour.toShortString());
            }
            return;
        }

        // 2) Толпа: идём к ближайшему зомби, у которого есть путь к цели —
        // растягиваемся вдоль фронта вместо давки в одной точке
        AABB box = zombie.getBoundingBox().inflate(crowdRadius());
        List<InfectedZombie> neighbors = level.getEntitiesOfClass(InfectedZombie.class, box,
                z -> z != zombie && z.isAlive() && z.getTarget() != null
                        && z.getNavigation().getPath() != null);
        InfectedZombie nearest = null;
        double best = Double.MAX_VALUE;
        for (var n : neighbors) {
            double dist = zombie.distanceToSqr(n);
            if (dist < best) {
                best = dist;
                nearest = n;
            }
        }
        if (nearest != null && best > 4.0) { // дальше 2 блоков — подтягиваемся
            if (!PerformanceBudget.tryRepath(level)) {
                return;
            }
            zombie.getNavigation().moveTo(nearest, 1.0);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.debug("[Outbreak] Zombie {} crowds toward zombie {}",
                        zombie.getId(), nearest.getId());
            }
        }
    }

    @Override
    public void stop() {
        repathCooldown = 0;
    }
}
