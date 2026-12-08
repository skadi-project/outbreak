package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.dispenser.BlockSource;
import net.minecraft.core.dispenser.DefaultDispenseItemBehavior;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.minecraft.world.level.gameevent.GameEvent;

/**
 * S23.2: поведение яйца призыва — ПКМ по блоку призывает зомби на соседней
 * клетке, раздатчик выпускает зомби. Логика общая с {@code /outbreak summon}
 * (создание InfectedZombie, {@code setVariantId} + {@code applyVariant});
 * origin носителей — код из {@link MobOrigins}, как при замене мобов.
 *
 * <p>Тип спавна {@code SPAWN_EGG}: лимит зомби не применяется (лимит
 * проверяется только на {@code FinalizeSpawnEvent}, прямой
 * {@code addFreshEntity} его не проходит — как команда). Призыв яйцом не
 * меняет состояние волны (правило 19): только чтение текущей волны для
 * умений босса. В Креативе яйцо не расходуется.
 */
public class InfectedZombieEggItem extends Item {

    /** Поведение раздатчика (регистрируется в commonSetup). */
    public static final DefaultDispenseItemBehavior DISPENSE_BEHAVIOR = new DefaultDispenseItemBehavior() {
        @Override
        public ItemStack execute(BlockSource source, ItemStack stack) {
            Direction facing = source.state().getValue(DispenserBlock.FACING);
            InfectedZombie zombie = spawnZombie(
                    source.level(), source.pos().relative(facing), stack.get(Outbreak.ZOMBIE_SPAWN.get()));
            if (zombie != null) {
                stack.shrink(1);
            }
            return stack;
        }
    };

    public InfectedZombieEggItem(Properties properties) {
        super(properties);
    }

    @Override
    public Component getName(ItemStack stack) {
        ZombieSpawn spawn = stack.get(Outbreak.ZOMBIE_SPAWN.get());
        // Носитель: шаблон уже содержит «Яйцо призыва: Заражённый …» —
        // повторная обёртка давала дубль префикса (исправлено по проверке S23-02)
        if (spawn != null && spawn.origin().isPresent()) {
            String originId = spawn.origin().get();
            // S31.2: «Заражённая корова», «Заражённый кролик» — род по носителю
            return Component.translatable(CarrierGrammar.carrierKey(originId),
                    // S24.4: перевода нет — запасное имя из идентификатора
                    Component.translatableWithFallback("entity.minecraft." + originId, readableId(originId)));
        }
        return Component.translatable("item.outbreak.infected_zombie_egg", subject(spawn));
    }

    /** Часть названия после «Яйцо призыва: » — вид или базовый зомби. */
    private Component subject(ZombieSpawn spawn) {
        if (spawn != null && spawn.variant().isPresent()) {
            String variantId = spawn.variant().get();
            // S24.4: неизвестный вид — запасное имя из идентификатора
            // вместо сырого ключа перевода
            return Component.translatableWithFallback(
                    "entity.outbreak.infected_zombie." + variantId, readableId(variantId));
        }
        return Component.translatable("entity.outbreak.infected_zombie");
    }

    /**
     * S24.4: читаемое имя из идентификатора ({@code unknown_kind} →
     * {@code Unknown kind}) — запасной текст при отсутствии перевода.
     */
    private static String readableId(String id) {
        String spaced = id.replace('_', ' ').trim();
        if (spaced.isEmpty()) {
            return id;
        }
        return Character.toUpperCase(spaced.charAt(0)) + spaced.substring(1);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        // Как ванильные яйца: если кликнули по проходимому блоку — спавн в нём,
        // иначе на соседней клетке по грани клика (PLAN 5: соседняя клетка)
        BlockPos clicked = context.getClickedPos();
        BlockPos target = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty()
                ? clicked
                : clicked.relative(context.getClickedFace());
        ItemStack stack = context.getItemInHand();
        InfectedZombie zombie = spawnZombie(serverLevel, target, stack.get(Outbreak.ZOMBIE_SPAWN.get()));
        if (zombie != null) {
            level.gameEvent(context.getPlayer(), GameEvent.ENTITY_PLACE, clicked);
            // В Креативе яйцо не расходуется (PLAN 5)
            if (consumesAfterSpawn(context.getPlayer())) {
                stack.shrink(1);
            }
            return InteractionResult.sidedSuccess(level.isClientSide());
        }
        return InteractionResult.FAIL;
    }

    /**
     * S23.2: расход яйца после призыва. Без игрока (раздатчик) или в
     * выживании — расходуется; в Креативе (instabuild) — нет.
     */
    public static boolean consumesAfterSpawn(net.minecraft.world.entity.player.Player player) {
        return player == null || !player.getAbilities().instabuild;
    }

    /**
     * Призыв зомби из яйца на сервере: общая логика с {@code /outbreak summon}
     * и заменой мобов. Неизвестный вид или носитель, некорректный путь
     * origin — null и одно предупреждение в лог на идентификатор, ничего
     * не спавнится и не падает (S24.4).
     */
    public static InfectedZombie spawnZombie(ServerLevel level, BlockPos target, ZombieSpawn spawn) {
        InfectedZombie zombie = new InfectedZombie(level);
        zombie.moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, 0.0F, 0.0F);

        if (spawn != null && spawn.origin().isPresent()) {
            // Носитель: origin тем же способом, что при замене мобов (код из MobOrigins)
            String originId = spawn.origin().get();
            // S24.4: некорректный путь (например «minecraft:cow») ронял
            // ResourceLocation.withDefaultNamespace в codeForId
            if (!ResourceLocation.isValidPath(originId)) {
                if (WarnOnce.first("egg-carrier-bad:" + originId)) {
                    Outbreak.LOGGER.warn(
                            "[Outbreak] Яйцо с некорректным идентификатором носителя \"{}\": зомби не создаётся", originId);
                }
                return null;
            }
            int code = MobOrigins.codeForId(originId);
            if (code == 0) {
                if (WarnOnce.first("egg-carrier-unknown:" + originId)) {
                    Outbreak.LOGGER.warn(
                            "[Outbreak] Яйцо с неизвестным носителем: {} — зомби не создаётся", originId);
                }
                return null;
            }
            zombie.setOrigin(code);
        } else {
            zombie.setOrigin(MobOrigins.ZOMBIE);
            String variantId = spawn == null ? null : spawn.variant().orElse(null);
            if (variantId != null) {
                var variant = ZombieVariants.byId(variantId);
                if (variant == null) {
                    if (WarnOnce.first("egg-variant-unknown:" + variantId)) {
                        Outbreak.LOGGER.warn(
                                "[Outbreak] Яйцо с неизвестным видом: {} — зомби не создаётся", variantId);
                    }
                    return null;
                }
                zombie.setVariantId(variantId);
                zombie.applyVariant(variant);
                if (variant.weight() == 0) {
                    // Босс по яйцу — как обычный босс: умения текущей волны и боссбар
                    // (номер волны и состояние событий не меняются, правило 19)
                    int wave = WaveState.get(level).getWave();
                    ZombieSkillManager.applySkills(zombie, wave);
                    BossSpawnHandler.attachBossBar(level, zombie, variantId, 0);
                    level.playSound(null, target, OutbreakSounds.BOSS_APPEAR.value(),
                            SoundSource.HOSTILE, 2.0F, 0.6F);
                }
            }
        }

        level.addFreshEntity(zombie);
        return zombie;
    }
}
