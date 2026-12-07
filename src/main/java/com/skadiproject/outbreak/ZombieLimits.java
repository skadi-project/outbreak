package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerLevel;

/**
 * S30.3: лимиты числа зомби без верхних границ ({@code PLAN.md} 1.2.1, 5.2).
 *
 * <p>Значение {@code 0} в конфиге означает «без лимита». Все места, где раньше
 * стояло {@code Math.min(size, Config.MAX_...get())} или бюджет
 * {@code limit - count}, должны спрашивать этот класс, иначе {@code 0}
 * превратится в ноль зомби вместо отсутствия предела.
 */
public final class ZombieLimits {

    private ZombieLimits() {
    }

    /** Действующий лимит на игрока: 0 = без лимита. */
    public static int perPlayer() {
        int config = Config.MAX_ZOMBIES_PER_PLAYER.get();
        if (config <= 0) {
            return 0;
        }
        int command = ZombieCapHandler.getPerPlayerCap();
        return command <= 0 ? 0 : Math.min(config, command);
    }

    /**
     * Лимит на игрока как бюджет для {@link #boundedBy}: при отсутствии лимита
     * возвращает {@link Integer#MAX_VALUE}, чтобы формула не превратилась в 0.
     */
    public static int perPlayerBudget() {
        int limit = perPlayer();
        return limit <= 0 ? Integer.MAX_VALUE : limit;
    }

    /** Действующий лимит на мир: 0 = без лимита. */
    public static int perWorld() {
        return Math.max(0, Config.MAX_ZOMBIES_PER_WORLD.get());
    }

    /** Лимит на мир как бюджет для {@link #boundedBy}. */
    public static int perWorldBudget() {
        int limit = perWorld();
        return limit <= 0 ? Integer.MAX_VALUE : limit;
    }

    /**
     * Сколько зомби ещё можно добавить вокруг игрока. {@link Integer#MAX_VALUE},
     * если лимита нет.
     */
    public static int remainingForPlayer(ServerLevel level, net.minecraft.world.entity.player.Player player) {
        int limit = perPlayer();
        if (limit <= 0) {
            return Integer.MAX_VALUE;
        }
        return Math.max(0, limit - ZombieCapHandler.countNearPlayer(level, player));
    }

    /**
     * Сколько зомби ещё можно добавить в мир. {@link Integer#MAX_VALUE},
     * если лимита нет.
     */
    public static int remainingInWorld(ServerLevel level) {
        int limit = perWorld();
        if (limit <= 0) {
            return Integer.MAX_VALUE;
        }
        return Math.max(0, limit - ZombieCapHandler.worldCount(level));
    }

    /** Ограничить размер пачки бюджетом; бюджет «без лимита» не режет. */
    public static int boundedBy(int size, int budget) {
        if (budget == Integer.MAX_VALUE) {
            return Math.max(0, size);
        }
        return Math.max(0, Math.min(size, budget));
    }

    /** Строка лимита для HUD и {@code /outbreak cap}: «0» показывается как «∞». */
    public static String display(int limit) {
        return limit <= 0 ? "∞" : String.valueOf(limit);
    }

    /** Предупреждать ли о большом значении ({@code PLAN.md} 5.2.3). */
    public static boolean aboveWarningThreshold(int limit) {
        return limit > 0 && limit > Config.LIMITS_WARN_THRESHOLD.get();
    }
}
