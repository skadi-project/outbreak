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

/**
 * Умение BUILD (S7.4, PLAN.md раздел 4, волна 5): зомби ставит блоки
 * ступеньками и мостами, чтобы добраться до игрока.
 *
 * <p>Блоки — «подобранные» (зомби с умением BUILD подбирает BlockItem с
 * земли: запас пополняется) или «заранее заданные» (стартовый запас из
 * конфига). Прораб строит быстрее (кулдаун делится на множитель).
 *
 * <p>Три сценария (проверка этапа S7 показала, что зомби подходит к стене
 * ВПЛОТНУЮ, поэтому главный механизм — «столбик»: прыжок и блок под себя,
 * как это делают игроки):
 * <ul>
 * <li><b>Столбик у стены</b> (зомби вплотную к стене, цель выше): зомби
 * прыгает и на высоте ставит блок в клетку, где только что стоял сам, —
 * приземляется на него на 1 блок выше; повторяет, пока стена не станет
 * ниже относительно зомби (дальше — обычный прыжок умения JUMP).</li>
 * <li><b>Ступенька через клетку</b> (зомби — воздух — стена, цель выше):
 * блок ставится в воздух перед зомби, зомби запрыгивает умением JUMP.</li>
 * <li><b>Мост</b> (перед зомби провал): блок ставится в воздух над
 * пропастью по ходу к цели.</li>
 * </ul>
 */
public class ZombieBuildGoal extends Goal {

    private final InfectedZombie zombie;
    /** Оставшийся кулдаун до следующей установки (тики). */
    private int cooldown;
    /** Позиция последней установки (для отладки/тестов). */
    private BlockPos lastPlaced;

    /** Режим цели: мгновенная установка, столбик, нет варианта. */
    private enum Mode { PLACE, POLE, NONE }

    private Mode mode = Mode.NONE;

    // Состояние режима POLE (столбик: прыжок + блок под себя)
    private boolean poling;
    private double poleBaseY;
    private BlockPos poleCell;
    private boolean polePlaced;
    private int poleAttempts;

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
     * Строит ли зомби блок прямо сейчас (кулдаун после установки или
     * идёт столбик) — для лимита одновременных строящих (S7.8).
     */
    public boolean isBuilding() {
        return (this.cooldown > 0 && this.lastPlaced != null) || this.poling;
    }

    /** Идёт ли столбик (прыжок + блок под себя) — для тестов. */
    public boolean isPoling() {
        return this.poling;
    }

    /** Распознан ли режим столбика последним canUse — для тестов. */
    public boolean isPoleMode() {
        return this.mode == Mode.POLE;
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
        if (!(zombie.level() instanceof ServerLevel level)) {
            return false;
        }
        if (!(zombie.getTarget() != null
                && zombie.onGround()
                && supply() > 0
                && cooldown <= 0
                && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, zombie)
                // S7.8: лимит одновременно строящих зомби рядом с игроком
                && !PerformanceBudget.builderLimitReached(level,
                        zombie.getX(), zombie.getY(), zombie.getZ()))) {
            return false;
        }
        this.mode = findMode(level);
        return this.mode != Mode.NONE;
    }

    @Override
    public boolean canContinueToUse() {
        if (this.mode == Mode.POLE) {
            return this.poling;
        }
        return cooldown > 0 && lastPlaced != null;
    }

    @Override
    public boolean requiresUpdateEveryTick() {
        return true;
    }

    @Override
    public void tick() {
        if (cooldown > 0) {
            cooldown--;
        }
        if (this.mode == Mode.POLE) {
            poleTick();
        }
    }

    @Override
    public void start() {
        if (!(zombie.level() instanceof ServerLevel level)) {
            return;
        }
        // S14.4: поза стройки (руки ставят блок)
        zombie.setAbilityState(com.skadiproject.outbreak.AbilityState.BUILD, 30);
        if (this.mode == Mode.POLE) {
            // Столбик: прыжок делается в poleTick на следующих тиках
            this.poling = true;
            this.poleBaseY = zombie.getY();
            this.poleCell = zombie.blockPosition();
            this.polePlaced = false;
            this.poleAttempts = 0;
            return;
        }
        BlockPos pos = findBuildSpot(level);
        if (pos == null) {
            return;
        }
        placeBlock(level, pos);
    }

    @Override
    public void stop() {
        // Кулдаун продолжает тикать в tick(), здесь ничего сбрасывать не нужно
        if (this.mode == Mode.POLE) {
            this.poling = false;
        }
    }

    /**
     * Машинa столбика: на земле — прыжок; в воздухе на высоте >= 0.99
     * блока над стартовой позицией — блок в клетку, где стоял зомби.
     * Ванильный прыжок поднимает на ~1.25 блока, окно для установки
     * ~7 тиков. Приземлившись на блок, зомби на 1 блок выше — стена
     * стала ниже относительно него; цель повторяется сама (canUse).
     */
    private void poleTick() {
        if (!poling) {
            return;
        }
        if (zombie.onGround()) {
            if (polePlaced) {
                // Приземлился на свой блок — столбик закончен
                poling = false;
                this.mode = Mode.NONE;
                return;
            }
            if (poleAttempts >= 4) {
                // Не получилось подлететь (потолок?) — сдаться
                poling = false;
                this.mode = Mode.NONE;
                return;
            }
            poleAttempts++;
            zombie.getJumpControl().jump();
            return;
        }
        // В воздухе: на высоте — ставим блок в клетку под стартовой позицией
        double dy = zombie.getY() - poleBaseY;
        if (!polePlaced && dy >= 0.99) {
            if (zombie.level() instanceof ServerLevel level
                    && level.getBlockState(poleCell).isAir()) {
                placeBlock(level, poleCell);
            }
            polePlaced = true;
        }
    }

    /**
     * Установка блока, звук, жест, запас, кулдаун.
     */
    private void placeBlock(ServerLevel level, BlockPos pos) {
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
            Outbreak.LOGGER.debug("[Outbreak] Zombie {} built at {} (supply={}, target={})",
                    zombie.getId(), pos.toShortString(), supply(),
                    target == null ? "none" : target.getName().getString());
        }
    }

    /**
     * Какой вариант строительства возможен в текущей геометрии.
     * Ступенька через клетку (зомби — воздух — стена) или мост — PLACE;
     * стена вплотную (перед зомби твёрдый блок, цель выше) — POLE.
     */
    private Mode findMode(ServerLevel level) {
        Direction facing = zombie.getDirection();
        BlockPos feet = zombie.blockPosition();
        BlockPos front = feet.relative(facing);
        BlockState frontState = level.getBlockState(front);

        boolean targetHigher = zombie.getTarget() != null
                && zombie.getTarget().blockPosition().getY() > feet.getY();

        if (targetHigher) {
            // Стена вплотную: столбик только для стены высотой 2+ ОТНОСИТЕЛЬНО
            // зомби (ноги и голова перед ним твёрдые). Стена в 1 блок —
            // обычный ванильный прыжок, быстрее столбика (задержка с
            // проверки этапа S7)
            if (frontState.blocksMotion()) {
                boolean wallTwoHigh = level.getBlockState(front.above()).blocksMotion();
                if (wallTwoHigh
                        && level.getBlockState(feet.above(2)).isAir()
                        && level.getBlockState(front.above(2)).isAir()) {
                    return Mode.POLE;
                }
                return Mode.NONE;
            }
            // Ступенька через клетку: воздух перед зомби, стена дальше
            BlockState aboveFront = level.getBlockState(front.above());
            if (frontState.isAir() && aboveFront.isAir()) {
                BlockPos wallBase = front.relative(facing);
                BlockState wallFeet = level.getBlockState(wallBase);
                BlockState wallHead = level.getBlockState(wallBase.above());
                if (wallFeet.blocksMotion() && wallHead.blocksMotion()) {
                    return Mode.PLACE;
                }
            }
            return Mode.NONE;
        }

        // Мост: перед зомби воздух и провал (две клетки вниз без опоры)
        if (frontState.isAir()
                && level.getBlockState(front.above()).isAir()
                && level.getBlockState(front.below()).isAir()
                && level.getBlockState(front.below(2)).isAir()) {
            return Mode.PLACE;
        }
        return Mode.NONE;
    }

    /**
     * Место установки для режима PLACE (мост/ступенька через клетку).
     */
    private BlockPos findBuildSpot(ServerLevel level) {
        Direction facing = zombie.getDirection();
        BlockPos feet = zombie.blockPosition();
        BlockPos front = feet.relative(facing);
        BlockState frontState = level.getBlockState(front);
        if (!frontState.isAir() || !level.getBlockState(front.above()).isAir()) {
            return null;
        }
        boolean targetHigher = zombie.getTarget() != null
                && zombie.getTarget().blockPosition().getY() > feet.getY();
        if (targetHigher) {
            BlockPos wallBase = front.relative(facing);
            BlockState wallFeet = level.getBlockState(wallBase);
            BlockState wallHead = level.getBlockState(wallBase.above());
            return wallFeet.blocksMotion() && wallHead.blocksMotion() ? front : null;
        }
        BlockState belowFront = level.getBlockState(front.below());
        BlockState belowFront2 = level.getBlockState(front.below(2));
        return belowFront.isAir() && belowFront2.isAir() ? front : null;
    }

    /**
     * Подходит ли предмет как строительный блок (для подбора с земли).
     */
    public static boolean isBuildableItem(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem;
    }
}
