package com.skadiproject.outbreak;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Умение BREAK_BLOCKS (S7.3, PLAN.md раздел 4, волна 4): зомби ломает блоки
 * на пути к цели. Время ломки = время ломки блока голой рукой игрока
 * × коэффициент (волна, вид).
 *
 * <p>Уровни прочности по волнам (hardness блока, конфиг): уровень 1 —
 * до 1.0 (волна 4: земля, песок, гравий, листва, шерсть, стекло), уровень 2 —
 * до 2.5 (волна 5: дерево, двери, булыжник, кирпич), уровень 3 — до 5
 * (волна 6: камень, руды, железо), уровень 4 — всё, кроме защищённых блоков
 * (волна 8); в Безумии — всё, кроме защищённых. Защищённые блоки (бедрок,
 * обсидиан и т. п.) не ломаются никогда. Землекоп ломает ×3 быстрее.
 *
 * <p>Анимация ломки — ванильный destroyBlockProgress, звук удара — звук
 * типа блока; выпадение — по правилам (блоки, требующие инструмент,
 * не выпадают зомби без инструмента).
 */
public class ZombieBreakBlockGoal extends Goal {

    /** Вертикальная скорость разрушения (ванильная формула руки: ×30 тиков). */
    private static final float HAND_TICKS_PER_HARDNESS = 30.0F;
    /** Блоки, требующие инструмент, рукой игрока ломаются в 5 раз дольше. */
    private static final float WRONG_TOOL_PENALTY = 5.0F;

    private final InfectedZombie zombie;
    private int progressTicks;
    private int totalTicks;
    private BlockPos targetPos;
    private int soundCooldown;

    public ZombieBreakBlockGoal(InfectedZombie zombie) {
        this.zombie = zombie;
        this.setFlags(EnumSet.of(Flag.LOOK, Flag.MOVE));
    }

    /** Время ломки в тиках (для тестов). */
    public int totalTicks() {
        return this.totalTicks;
    }

    /**
     * Ломает ли зомби блок прямо сейчас (для лимита одновременно
     * ломающих, S7.8).
     */
    public boolean isBreaking() {
        return this.targetPos != null;
    }

    /**
     * Максимальная прочность блока, которую ломает зомби на этой волне.
     * Уровень 4 (волна 8+) и Безумие — без ограничения (защищённые блоки
     * проверяются отдельно).
     */
    public static double maxBreakHardness(int wave, boolean madness) {
        if (madness || wave >= Config.BREAK_LEVEL4_WAVE.get()) {
            return Double.MAX_VALUE;
        }
        if (wave >= Config.SKILL_CLIMB_WAVE.get()) {
            return Config.BREAK_LEVEL3_MAX_HARDNESS.get();
        }
        if (wave >= Config.SKILL_BUILD_WAVE.get()) {
            return Config.BREAK_LEVEL2_MAX_HARDNESS.get();
        }
        if (wave >= Config.SKILL_BREAK_WAVE.get()) {
            return Config.BREAK_LEVEL1_MAX_HARDNESS.get();
        }
        return -1.0; // умение ломки не включено
    }

    /**
     * Защищённые блоки из конфига не ломаются никогда.
     */
    public static boolean isProtected(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        ResourceLocation blockId = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        List<? extends String> protectedIds = Config.PROTECTED_BLOCKS.get();
        if (protectedIds.contains(blockId.toString())) {
            return true;
        }
        // Поддержка тегов вида "#minecraft:..." — по умолчанию только явные id
        return protectedIds.contains("#" + blockId.getNamespace() + ":" + blockId.getPath());
    }

    /**
     * Коэффициент скорости ломки для вида: Землекоп ломает ×3 быстрее
     * (время делится на множитель).
     */
    private double kindMultiplier() {
        if ("digger".equals(zombie.getVariantId())) {
            return Config.DIGGER_BREAK_SPEED_MULTIPLIER.get();
        }
        return Config.BREAK_SPEED_MULTIPLIER.get();
    }

    @Override
    public boolean canUse() {
        if (!(zombie.level() instanceof ServerLevel level)) {
            return false;
        }
        // S7.8: зомби ломает только реально упёршись в блок на время
        // (без этого ломал любой ломаемый блок перед собой — перепрыгиваемые
        // ступеньки, и ломал вблизи игрока вместо атаки)
        if (zombie.stuckTicks < Config.BREAK_STUCK_DELAY_TICKS.get()) {
            return false;
        }
        WaveState waveState = WaveState.get(level);
        if (!canUseForWave(level, waveState.getWave(),
                waveState.isMadness() || Config.FORCED_MADNESS.get())) {
            return false;
        }
        // S7.8: лимит одновременно ломающих зомби рядом с игроком —
        // лишние ждут (цель перепроверяется на следующих тиках)
        if (PerformanceBudget.breakerLimitReached(level,
                zombie.getX(), zombie.getY(), zombie.getZ())) {
            targetPos = null;
            return false;
        }
        return true;
    }

    /**
     * Доступна ли ломка при заданной волне (без чтения WaveState —
     * тесты вызывают напрямую, не трогая глобальное состояние волны).
     */
    public boolean canUseForWave(ServerLevel level, int wave, boolean madness) {
        // Ломает только зомби, идущий к цели и упёршийся в блок
        if (zombie.getTarget() == null || !zombie.onGround()) {
            return false;
        }
        BlockPos block = findBreakableBlock(level, wave, madness);
        if (block == null) {
            return false;
        }
        targetPos = block;
        BlockState state = level.getBlockState(block);
        float hardness = state.getDestroySpeed(level, block);
        // Время ломки игроком без инструмента: hardness × 30 тиков
        // (правильный инструмент не требуется) или × 150 (×5 штраф)
        float ticksPerHardness = canPlayerHarvestByHand(state)
                ? HAND_TICKS_PER_HARDNESS : HAND_TICKS_PER_HARDNESS * WRONG_TOOL_PENALTY;
        totalTicks = Math.max(1, (int) Math.ceil(hardness * ticksPerHardness / kindMultiplier()));
        progressTicks = 0;
        zombie.setAbilityState(com.skadiproject.outbreak.AbilityState.BREAK, 10);
        return true;
    }

    @Override
    public boolean canContinueToUse() {
        if (!(zombie.level() instanceof ServerLevel level)) {
            return false;
        }
        return targetPos != null
                && level.getBlockState(targetPos).getDestroySpeed(level, targetPos) >= 0.0F
                && !level.getBlockState(targetPos).isAir();
    }

    @Override
    public void tick() {
        if (!(zombie.level() instanceof ServerLevel level) || targetPos == null) {
            return;
        }
        // Смотрим на ломаемый блок (анимация удара)
        Vec3 center = Vec3.atCenterOf(targetPos);
        zombie.getLookControl().setLookAt(center.x, center.y, center.z);
        zombie.swing(zombie.getUsedItemHand());

        progressTicks++;
        // S14.4: держим позу ломки, пока копаем
        zombie.setAbilityState(com.skadiproject.outbreak.AbilityState.BREAK, 10);
        soundCooldown--;
        if (soundCooldown <= 0) {
            BlockState state = level.getBlockState(targetPos);
            level.playSound(null, targetPos, state.getSoundType().getHitSound(),
                    SoundSource.HOSTILE, 0.5F, 0.8F);
            soundCooldown = 4;
        }
        // Анимация ломки: 10 ступеней (ванильный destroyBlockProgress)
        int stage = (int) ((float) progressTicks / totalTicks * 10.0F);
        level.destroyBlockProgress(zombie.getId(), targetPos,
                Math.min(stage, 9));

        if (progressTicks >= totalTicks) {
            BlockState state = level.getBlockState(targetPos);
            // Выпадение по правилам: как у игрока голой рукой — блоки,
            // требующие инструмент, не выпадают
            boolean drop = canPlayerHarvestByHand(state);
            level.destroyBlock(targetPos, drop, zombie);
            level.destroyBlockProgress(zombie.getId(), targetPos, -1);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.debug("[Outbreak] Zombie {} broke {} in {} ticks",
                        zombie.getId(), BuiltInRegistries.BLOCK.getKey(state.getBlock()), progressTicks);
            }
            targetPos = null;
            progressTicks = 0;
        zombie.setAbilityState(com.skadiproject.outbreak.AbilityState.BREAK, 10);
        }
    }

    @Override
    public void stop() {
        if (zombie.level() instanceof ServerLevel level && targetPos != null) {
            level.destroyBlockProgress(zombie.getId(), targetPos, -1);
        }
        targetPos = null;
        progressTicks = 0;
        zombie.setAbilityState(com.skadiproject.outbreak.AbilityState.BREAK, 10);
    }

    /**
     * Ломает ли игрок голой рукой этот блок с выпадением дропа
     * (блоки, требующие инструмент, не дают дроп).
     */
    private static boolean canPlayerHarvestByHand(BlockState state) {
        return !state.requiresCorrectToolForDrops();
    }

    /**
     * Ищет допустимый для ломки блок перед зомби (уровень ног и головы).
     */
    private BlockPos findBreakableBlock(ServerLevel level, int wave, boolean madness) {
        double maxHardness = maxBreakHardness(wave, madness);
        if (maxHardness < 0) {
            return null;
        }
        Direction facing = zombie.getDirection();
        BlockPos feet = zombie.blockPosition();
        // Проверяем сначала уровень ног, затем головы
        for (int dy = 0; dy <= 1; dy++) {
            BlockPos pos = feet.relative(facing).above(dy);
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !state.blocksMotion()) {
                continue;
            }
            if (isProtected(level, pos)) {
                continue;
            }
            float hardness = state.getDestroySpeed(level, pos);
            if (hardness < 0.0F || hardness > maxHardness) {
                continue;
            }
            return pos;
        }
        return null;
    }
}
