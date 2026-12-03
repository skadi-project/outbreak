package com.skadiproject.outbreak;

import java.util.EnumSet;
import java.util.List;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Умение STORAGE (S7.7, PLAN.md раздел 10, волна 8): если игрок дальше
 * 32 блоков (конфиг), зомби в радиусе обнаружения идут ломать ближайшее
 * хранилище — содержимое выпадает на пол.
 *
 * <p>Механизм: раз в storageRepathTicks зомби запрашивает индекс хранилищ
 * в радиусе (кэш по чанкам, правило 6), выбирает ближайшее и идёт к нему;
 * рядом с хранилищем зомби ломает его через ванильную механику
 * {@code startDestroyBlock}/{@code destroyBlock} — так анимация ломки,
 * звук и выпадение содержимого совпадают с игроком.
 */
public class ZombieStorageGoal extends Goal {

    private final InfectedZombie zombie;
    /** Целевое хранилище. */
    private BlockPos storage;
    /** Оставшийся кулдаун поиска (тики). */
    private int searchCooldown;
    /** Прогресс ломки (тикает зомби, не игрок). */
    private int breakProgress;
    /** Сколько тиков надо ломать. */
    private int breakTotal;
    /** Кулдаун звука/анимации удара. */
    private int hitCooldown;

    public ZombieStorageGoal(InfectedZombie zombie) {
        this.zombie = zombie;
        this.setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
    }

    /**
     * Активно ли умение: волна 8+ и игрок дальше порога.
     */
    private boolean active(ServerLevel level) {
        int wave = WaveState.get(level).getWave();
        if (wave < Config.SKILL_STORAGE_WAVE.get()) {
            return false;
        }
        var player = zombie.level().getNearestPlayer(zombie, Config.STORAGE_PLAYER_FAR_DISTANCE.get());
        return player == null; // никого ближе порога — игрок «далеко»
    }

    @Override
    public boolean canUse() {
        if (!(zombie.level() instanceof ServerLevel level)) {
            return false;
        }
        // Пока игрок близко — зомби занят им, хранилища не трогаем
        if (!active(level)) {
            return false;
        }
        // Упёрся во что-то (или долго никуда не идёт) — ищем хранилище
        return zombie.horizontalCollision || zombie.getNavigation().isDone();
    }

    @Override
    public boolean canContinueToUse() {
        if (!(zombie.level() instanceof ServerLevel level)) {
            return false;
        }
        return active(level) && storage != null && !level.getBlockState(storage).isAir();
    }

    @Override
    public void start() {
        searchCooldown = 0;
        breakProgress = 0;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void stop() {
        if (zombie.level() instanceof ServerLevel level && storage != null) {
            level.destroyBlockProgress(zombie.getId(), storage, -1);
        }
        storage = null;
        breakProgress = 0;
    }

    @Override
    public void tick() {
        if (!(zombie.level() instanceof ServerLevel level)) {
            return;
        }
        if (searchCooldown > 0) {
            searchCooldown--;
        }

        // 1) Ломка выбранного хранилища
        if (storage != null) {
            BlockState state = level.getBlockState(storage);
            if (state.isAir()) {
                stop();
                return;
            }
            double distSqr = storage.distSqr(zombie.blockPosition());
            if (distSqr > 4.0) {
                // Идём к хранилищу (S7.8: бюджет перепрокладок на тик)
                if (!PerformanceBudget.tryRepath(level)) {
                    return;
                }
                zombie.getLookControl().setLookAt(storage.getX(), storage.getY(), storage.getZ());
                zombie.getNavigation().moveTo(storage.getX() + 0.5, storage.getY(), storage.getZ() + 0.5, 1.0);
                return;
            }
            // Рядом — ломаем
            if (hitCooldown > 0) {
                hitCooldown--;
            } else {
                zombie.swing(zombie.getUsedItemHand());
                level.playSound(null, storage, state.getSoundType().getHitSound(),
                        net.minecraft.sounds.SoundSource.HOSTILE, 0.5F, 0.8F);
                hitCooldown = 4;
            }
            breakProgress++;
            int stage = (int) ((float) breakProgress / breakTotal * 10.0F);
            level.destroyBlockProgress(zombie.getId(), storage, Math.min(stage, 9));
            if (breakProgress >= breakTotal) {
                // Содержимое выпадает на пол: ванильный destroyBlock
                // дропает содержимое контейнера
                level.destroyBlock(storage, true, zombie);
                level.destroyBlockProgress(zombie.getId(), storage, -1);
                if (Config.DEBUG.get()) {
                    Outbreak.LOGGER.debug("[Outbreak] Zombie {} broke a storage at {}",
                            zombie.getId(), storage.toShortString());
                }
                stop();
            }
            return;
        }

        // 2) Поиск хранилища (не чаще storageRepathTicks)
        if (searchCooldown > 0) {
            return;
        }
        searchCooldown = Config.STORAGE_REPATH_TICKS.get();
        List<BlockPos> storages = StorageIndex.near(level, zombie.blockPosition(),
                Config.STORAGE_SEARCH_RADIUS.get());
        BlockPos nearest = null;
        double best = Double.MAX_VALUE;
        for (BlockPos pos : storages) {
            double d = pos.distSqr(zombie.blockPosition());
            if (d < best) {
                best = d;
                nearest = pos;
            }
        }
        if (nearest == null) {
            return;
        }
        storage = nearest;
        // Время ломки как у руки игрока (ZombieBreakBlockGoal) — сундук
        // hardness 2.5, требует топор (×150): долго, игрок успевает
        float hardness = stateAt(level, nearest).getDestroySpeed(level, nearest);
        float ticksPerHardness = stateAt(level, nearest).requiresCorrectToolForDrops()
                ? 150.0F : 30.0F;
        breakTotal = Math.max(1, (int) Math.ceil(hardness * ticksPerHardness
                / Config.BREAK_SPEED_MULTIPLIER.get()));
        breakProgress = 0;
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.debug("[Outbreak] Zombie {} targets storage at {} ({} ticks)",
                    zombie.getId(), nearest.toShortString(), breakTotal);
        }
    }

    private static BlockState stateAt(ServerLevel level, BlockPos pos) {
        return level.getBlockState(pos);
    }
}
