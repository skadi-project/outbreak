package com.skadiproject.outbreak;

import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;

/**
 * Ограничения производительности (S7.8, PLAN.md раздел 4/10, правило 6):
 * бюджет перепрокладок пути на тик и лимит одновременно ломающих зомби
 * на игрока. Все пороги в конфиге.
 *
 * <p>Бюджет перепрокладок: тяжёлые операции ({@code navigation.moveTo})
 * расходуют общий на тик счётчик; кончился — операция откладывается до
 * следующего тика (цель перепрокладывает на своём следующем тике —
 * растяжка во времени вместо спайка). Счётчики самовосстанавливаются
 * каждый тик.
 */
public final class PerformanceBudget {

    private PerformanceBudget() {
    }

    /** dimension -> {gameTime, использовано в этом тике}. */
    private static final Map<ResourceKey<Level>, long[]> REPATH_USAGE =
            new ConcurrentHashMap<>();

    /**
     * Попытка израсходовать одну перепрокладку пути из бюджета тика.
     * false — бюджет исчерпан, операцию нужно отложить.
     */
    public static boolean tryRepath(ServerLevel level) {
        int budget = Config.REPATH_BUDGET_PER_TICK.get();
        long[] usage = REPATH_USAGE.computeIfAbsent(level.dimension(),
                k -> new long[] { -1L, 0L });
        long now = level.getGameTime();
        if (usage[0] != now) {
            usage[0] = now;
            usage[1] = 0;
        }
        if (usage[1] >= budget) {
            return false;
        }
        usage[1]++;
        return true;
    }

    /** Сброс бюджета при старте/остановке сервера (S79.3, F11). */
    public static void resetForTests() {
        REPATH_USAGE.clear();
    }

    /**
     * Число зомби, прямо сейчас ломающих блок (есть активная цель ломки),
     * в радиусе от точки.
     */
    public static int countBreakersNear(ServerLevel level, AABB box) {
        List<InfectedZombie> zombies = level.getEntitiesOfClass(InfectedZombie.class, box,
                InfectedZombie::isBreakingBlock);
        return zombies.size();
    }

    /**
     * Лимит одновременных ломающих достигнут: рядом с игроком (радиус
     * лимита — 128 блоков, как лимит спавна) уже ломают
     * maxBreakingZombiesPerPlayer зомби.
     */
    public static boolean breakerLimitReached(ServerLevel level, double x, double y, double z) {
        int limit = Config.MAX_BREAKING_ZOMBIES_PER_PLAYER.get();
        if (limit >= 1000) {
            return false;
        }
        AABB box = new AABB(x - 128, y - 64, z - 128, x + 128, y + 64, z + 128);
        return countBreakersNear(level, box) >= limit;
    }

    /**
     * Число зомби, прямо сейчас строящих блок (кулдаун установки идёт), в
     * радиусе лимита от точки.
     */
    public static int countBuildersNear(ServerLevel level, AABB box) {
        List<InfectedZombie> zombies = level.getEntitiesOfClass(InfectedZombie.class, box,
                InfectedZombie::isBuildingBlock);
        return zombies.size();
    }

    /**
     * Лимит одновременных строящих достигнут (радиус 128 блоков, как у
     * лимита спавна и ломающих).
     */
    public static boolean builderLimitReached(ServerLevel level, double x, double y, double z) {
        int limit = Config.MAX_BUILDING_ZOMBIES_PER_PLAYER.get();
        if (limit >= 1000) {
            return false;
        }
        AABB box = new AABB(x - 128, y - 64, z - 128, x + 128, y + 64, z + 128);
        return countBuildersNear(level, box) >= limit;
    }
}
