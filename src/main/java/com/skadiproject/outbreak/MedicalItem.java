package com.skadiproject.outbreak;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.entity.monster.ZombieVillager;

/**
 * S5.1/S5.3: предметы лечения (PLAN.md раздел 8).
 *
 * <p>Применение с анимацией (S5.3): удержание ПКМ играет ванильную анимацию
 * использования (поза руки + звук), эффект применяется только по завершении
 * ({@link #finishUsingItem}). Прерывание при уроне/движении —
 * {@link MedicalInterruptHandler} (конфиг: по умолчанию только урон).
 *
 * <p>Антисептик — многоразовый (4 применения по PLAN.md), поэтому durability
 * вместо стака; остальным предметам расход задан в S5.4.
 */
public class MedicalItem extends Item {

    /** Ключ описания: "item.outbreak.<name>.desc" (две строки в lang). */
    private final String descriptionKey;

    /** Анимация использования и длительность (конфиг, таблица 0.3). */
    private final UseKind useKind;

    public MedicalItem(Properties properties, String descriptionKey, UseKind useKind) {
        super(properties);
        this.descriptionKey = descriptionKey;
        this.useKind = useKind;
    }

    /** S22.2: вид применения — для классификации предметов в группах вкладки. */
    public UseKind useKind() {
        return useKind;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        // Описание — серым, как у ванильных особых предметов
        tooltip.add(Component.translatable(descriptionKey).withStyle(ChatFormatting.GRAY));
        if (useKind.detailsKey != null) {
            tooltip.add(Component.translatable(useKind.detailsKey).withStyle(ChatFormatting.GRAY));
        }
        super.appendHoverText(stack, context, tooltip, flag);
    }

    /** Длительность применения в тиках из конфига (таблица 0.3: items.useTime). */
    @Override
    public int getUseDuration(ItemStack stack, LivingEntity entity) {
        return useKind.useDurationSeconds(stack) * 20;
    }

    /** Ванильная анимация использования (поза руки, звуки, частицы). */
    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return useKind.anim;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand usedHand) {
        if (useKind == UseKind.CRAFT_ONLY) {
            return InteractionResultHolder.pass(player.getItemInHand(usedHand));
        }
        // 1.4.0 (fix splint-consumed-without-broken, S46.6): без сломанной
        // руки/ноги шина не применяется вовсе — ни анимация, ни расход;
        // сообщение игроку, чтобы использование не выглядело «сломанным»
        if (useKind == UseKind.SPLINT && !LimbsMedicalEffects.hasBrokenLimb(player)) {
            if (!level.isClientSide) {
                player.displayClientMessage(
                        net.minecraft.network.chat.Component.translatable("outbreak.limb.splint_not_needed"),
                        true);
            }
            return InteractionResultHolder.fail(player.getItemInHand(usedHand));
        }
        player.startUsingItem(usedHand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(),
                useKind.startSound, SoundSource.PLAYERS, 0.8F,
                1.0F + (level.random.nextFloat() - level.random.nextFloat()) * 0.2F);
        return InteractionResultHolder.consume(player.getItemInHand(usedHand));
    }

    /**
     * S5.5: применение шприца на другого игрока или зомби-жителя.
     * На игрока — как на себя: цель начинает анимацию применения,
     * эффект и расход — по её завершении (finishUsingItem цели получает
     * стак применяющего через sharedUsing). На зомби-жителя — мгновенная
     * конвертация в жителя с расходом шприца.
     */
    @Override
    public InteractionResult interactLivingEntity(ItemStack stack, Player player, LivingEntity target,
            InteractionHand usedHand) {
        if (useKind == UseKind.CRAFT_ONLY || !(player instanceof ServerPlayer)
                || player.level().isClientSide) {
            return InteractionResult.PASS;
        }
        if (target instanceof Player targetPlayer && targetPlayer != player) {
            // 1.4.0 (fix splint-consumed-without-broken): шина на игрока без
            // сломанных руки/ноги не применяется вовсе (как и на себя)
            if (useKind == UseKind.SPLINT && !LimbsMedicalEffects.hasBrokenLimb(targetPlayer)) {
                if (stack.is(Outbreak.SPLINT.get())) {
                    player.displayClientMessage(
                            net.minecraft.network.chat.Component.translatable("outbreak.limb.splint_not_needed"),
                            true);
                }
                return InteractionResult.PASS;
            }
            // Цель сама проигрывает анимацию (у неё в руке тот же стак шприца
            // через startUsingItem(hand)); расход и лечение — в её finishUsingItem
            targetPlayer.setItemInHand(usedHand, stack.copy());
            targetPlayer.startUsingItem(usedHand);
            // У применяющего предмет забирается сразу, чтобы не дублировать расход
            player.setItemInHand(usedHand, ItemStack.EMPTY);
            return InteractionResult.SUCCESS;
        }
        // 1.3.1 (S40.2): лечение заражённого моба антидотом — до ветки
        // зомби-жителя (SPEC 3.1); при отказе предмет не расходуется (PASS)
        if (useKind != UseKind.SYRINGE) {
            return InteractionResult.PASS;
        }
        if (AntidoteHandler.tryCureMob(player, stack, target)) {
            return InteractionResult.SUCCESS;
        }
        if (target instanceof ZombieVillager zombieVillager) {
            // 1.3.1 (решение 26/27): лечение зомби-жителя тоже с таймером
            // (2-5 минут, случайно); шприц расходуется при запуске,
            // повторное применение по лечимому — без расхода
            if (ZombieVillagerCure.start(zombieVillager)) {
                stack.consume(1, player);
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.PASS;
    }

    /**
     * Эффект применяется только по завершении анимации (критерий S5.3).
     * Эффекты лечения — S5.4: бинт/таблетки/аптечка снимают свои дебаффы
     * ({@link MedicalItemEffects}); расход: антисептик — durability,
     * остальные — по 1 штуке.
     * {@code finishUsingItem} вызывается ванилью также при применении
     * шприца на другого игрока (S5.5) через {@code MobInteract}.
     */
    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity livingEntity) {
        if (useKind == UseKind.CRAFT_ONLY) {
            return stack;
        }
        level.playSound(null, livingEntity.getX(), livingEntity.getY(), livingEntity.getZ(),
                useKind.finishSound, SoundSource.PLAYERS, 0.9F, 1.0F);
        // Эффекты применяются на сервере (finishUsingItem вызывается ванилью
        // только на серверной стороне); уровень-клиент в GameTest-сервере тоже серверный
        boolean applied = true;
        if (!level.isClientSide) {
            // 1.4.0 (S46.1): шина не тратится без сломанной руки/ноги (PLAN 4.1)
            if (useKind == UseKind.SPLINT) {
                applied = LimbsMedicalEffects.hasBrokenLimb(livingEntity);
            }
            if (applied) {
                useKind.applyEffect(livingEntity);
            }
        }
        if (applied && !livingEntity.hasInfiniteMaterials()
                && !(livingEntity instanceof Player player && player.isCreative())) {
            // расход: антисептик — durability, остальные — по 1 штуке
            if (stack.getMaxDamage() > 0) {
                if (livingEntity.level() instanceof net.minecraft.server.level.ServerLevel serverLevel) {
                    stack.hurtAndBreak(1, serverLevel, livingEntity,
                            item -> livingEntity.onEquippedItemBroken(item,
                                    LivingEntity.getSlotForHand(InteractionHand.MAIN_HAND)));
                }
            } else {
                stack.consume(1, livingEntity);
            }
        }
        return stack;
    }

    /** Вид применения: анимация, длительность (конфиг), звуки, эффект S5.4. */
    public enum UseKind {
        CRAFT_ONLY(UseAnim.NONE, null, null, null, null, entity -> {}),
        /** Бинт: 2 с, наматывается — анимация еды, звук бумаги. */
        BANDAGE(UseAnim.EAT, Config.USE_TIME_BANDAGE_SECONDS,
                SoundEvents.ARMOR_EQUIP_ELYTRA.value(), SoundEvents.WOOL_PLACE,
                "item.outbreak.bandage.details", MedicalItemEffects::applyBandage),
        /** Таблетки: 1 с, глотаются — анимация еды. */
        PILLS(UseAnim.EAT, Config.USE_TIME_PILLS_SECONDS,
                SoundEvents.ARMOR_EQUIP_GENERIC.value(), SoundEvents.HONEY_DRINK,
                "item.outbreak.pills.details", MedicalItemEffects::applyPills),
        /** Аптечка: 5 с — анимация еды, звук открытия. */
        MEDKIT(UseAnim.EAT, Config.USE_TIME_MEDKIT_SECONDS,
                SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundEvents.ARMOR_EQUIP_LEATHER.value(),
                "item.outbreak.medkit.details", MedicalItemEffects::applyMedkit),
        /** 1.4.0 (S46.1): шина — фиксирует сломанную руку/ногу, 5 с, анимация еды, звук дерева. */
        SPLINT(UseAnim.EAT, Config.LIMB_SPLINT_USE_SECONDS,
                SoundEvents.WOOD_PLACE, SoundEvents.WOOD_FALL,
                "item.outbreak.splint.details", LimbsMedicalEffects::applySplint),
        /** Шприц: 3 с — анимация питья, звук стекла. Антидот — {@link AntidoteHandler}. */
        SYRINGE(UseAnim.DRINK, Config.USE_TIME_ANTIDOTE_SECONDS,
                SoundEvents.GLASS_PLACE, SoundEvents.BOTTLE_FILL, "item.outbreak.antidote_syringe.details",
                entity -> {
                    if (entity instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                        AntidoteHandler.tryCurePlayer(serverPlayer);
                    }
                }),
        /** S8.4: редкая сыворотка (трофей босса) — гарантированное лечение любой стадии. */
        SERUM(UseAnim.DRINK, Config.USE_TIME_ANTIDOTE_SECONDS,
                SoundEvents.GLASS_PLACE, SoundEvents.BOTTLE_FILL, "item.outbreak.boss_serum.details",
                entity -> {
                    if (entity instanceof Player player && InfectionData.get(player).isInfected()) {
                        MedicalItemEffects.clearInfection(player);
                        if (player instanceof net.minecraft.server.level.ServerPlayer serverPlayer) {
                            InfectionSyncPacket.sendStage(serverPlayer, 0);
                        }
                    }
                });

        final UseAnim anim;
        final net.neoforged.neoforge.common.ModConfigSpec.IntValue durationSeconds;
        final net.minecraft.sounds.SoundEvent startSound;
        final net.minecraft.sounds.SoundEvent finishSound;
        final String detailsKey;
        final java.util.function.Consumer<LivingEntity> effect;

        UseKind(UseAnim anim, net.neoforged.neoforge.common.ModConfigSpec.IntValue durationSeconds,
                net.minecraft.sounds.SoundEvent startSound, net.minecraft.sounds.SoundEvent finishSound, String detailsKey,
                java.util.function.Consumer<LivingEntity> effect) {
            this.anim = anim;
            this.durationSeconds = durationSeconds;
            this.startSound = startSound;
            this.finishSound = finishSound;
            this.detailsKey = detailsKey;
            this.effect = effect;
        }

        int useDurationSeconds(ItemStack stack) {
            return durationSeconds == null ? 0 : Math.max(1, durationSeconds.get());
        }

        void applyEffect(LivingEntity entity) {
            effect.accept(entity);
        }
    }
}
