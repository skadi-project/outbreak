package com.skadiproject.outbreak;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Лимиты зомби (S3.8): не больше maxZombiesPerPlayer на игрока и
 * maxZombiesPerWorld на мир. Пока простой счётчик, без Безумия.
 *
 * <p>Точка блокировки — FinalizeSpawnEvent (натуральный спавн, спавнеры,
 * осады и т.д.): setSpawnCancelled(true) запрещает вход моба в мир и на
 * фазе генерации чанков (WorldGenRegion), и через builtinMobSpawnBlocker.
 * Замена из очереди (MobReplacementHandler) проверяет лимит перед спавном
 * сама: замена — не «новый» зомби, но при переполнении откладывается, а не
 * теряется.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class ZombieCapHandler {

    /** Лимит на игрока: текущее значение задаётся командой /outbreak cap. */
    static volatile int perPlayerCap = 100;

    public static void setPerPlayerCap(int cap) {
        perPlayerCap = Math.max(1, cap);
    }

    public static int getPerPlayerCap() {
        return perPlayerCap;
    }

    /**
     * Зомби мода, подлежащие лимиту (наш InfectedZombie и зомби-жители,
     * которые остаются в мире). Ванильные зомби к моменту проверки уже
     * заменены, но считаем и их на случай отключённой замены.
     */
    static boolean isCapped(EntityType<?> type) {
        return type == Outbreak.INFECTED_ZOMBIE.get()
                || type == EntityType.ZOMBIE
                || type == EntityType.ZOMBIE_VILLAGER
                || type == EntityType.DROWNED
                || type == EntityType.HUSK
                || type == EntityType.ZOMBIFIED_PIGLIN;
    }

    /**
     * Число зомби, приходящихся на игрока: зомби в радиусе 128 блоков
     * (дальше мобы от игрока не тикают и не представляют угрозы).
     */
    public static int countNearPlayer(ServerLevel level, net.minecraft.world.entity.player.Player player) {
        double r2 = 128.0 * 128.0;
        int count = 0;
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof Mob mob && isCapped(mob.getType())
                    && mob.distanceToSqr(player) <= r2) {
                count++;
            }
        }
        return count;
    }

    /**
     * Общее число зомби в измерении; с ограничивающей коробкой — только в ней.
     */
    public static int countInWorld(ServerLevel level) {
        return countInWorld(level, null);
    }

    public static int countInWorld(ServerLevel level, @org.jetbrains.annotations.Nullable net.minecraft.world.phys.AABB box) {
        int count = 0;
        for (var entity : level.getEntities().getAll()) {
            if (entity instanceof Mob mob && isCapped(mob.getType())
                    && (box == null || box.contains(mob.position()))) {
                count++;
            }
        }
        return count;
    }

    /**
     * true, когда хоть один лимит превышен для позиции этого моба.
     */
    static boolean capExceeded(ServerLevel level, Mob mob) {
        if (!isCapped(mob.getType())) {
            return false;
        }
        if (countInWorld(level) >= Config.MAX_ZOMBIES_PER_WORLD.get()) {
            return true;
        }
        int perPlayer = Math.min(Config.MAX_ZOMBIES_PER_PLAYER.get(), perPlayerCap);
        for (var player : level.players()) {
            // Лимит игрока считается только для зомби рядом с ним
            if (mob.distanceToSqr(player) <= 128.0 * 128.0
                    && countNearPlayer(level, player) >= perPlayer) {
                return true;
            }
        }
        return false;
    }

    /**
     * Натуральный спавн и спавнеры: при превышении лимита моб не входит в мир.
     */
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
        // Только Верхний мир и только на волне 1+ (до начала волн мир живёт как ваниль)
        if (level.dimension() != net.minecraft.world.level.Level.OVERWORLD) {
            return;
        }
        if (WaveState.get(level.getServer().overworld()).getWave() < 1) {
            return;
        }
        if (!(mob instanceof Enemy || mob instanceof ZombieVillager)) {
            return;
        }
        if (capExceeded(level, mob)) {
            event.setSpawnCancelled(true);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Cap: cancelled natural spawn of {} at ({}, {}, {})",
                        mob.getType(), mob.getX(), mob.getY(), mob.getZ());
            }
        }
    }

    /**
     * Компенсация счетчиков: лимит считается по факту, отдельный учёт не нужен.
     * Заглушка на будущий учёт толп (S7).
     */
    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        // Счётчик живой (считается по сущностям), постоянного пересчёта не требуется.
    }
}
