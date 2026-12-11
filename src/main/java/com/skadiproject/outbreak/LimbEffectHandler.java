package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * 1.4.0 (S45.1): пересчёт дебаффов частей тела на сервере.
 *
 * <p>Тик-обработчик раз в {@code limb.tickInterval} (default 10 тиков)
 * пересчитывает эффекты <b>только для игроков с повреждёнными частями</b>
 * (пустой {@code LimbData} = ранний выход без работы, правило 7
 * AGENT_PLAN). Эффекты частей — отдельный слой: не пишутся в
 * {@code InfectionData}, не занимают {@code maxDebuffs}, снимаются
 * лечением части, а не бинтом (правило 13).
 *
 * <p>Замедление ног — постоянные атрибут-модификаторы
 * {@code outbreak:limb_leg_left} / {@code ..._leg_right} на
 * {@code movement_speed} (ранена −15 %, сломана −45 %, MULTIPLY_TOTAL):
 * модификатор не стакается с эффектами, не отображается в инвентаре
 * как зелье и гарантированно снимается при восстановлении части
 * (правило 14: «залипание» — критический дефект).
 *
 * <p>Фазы эффектов (тошнота, слепота, кровотечение) и обработки рук,
 * головы и торса подключаются в S45.3/S45.4; естественная регенерация —
 * S46.4.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class LimbEffectHandler {

    /** Замедление раненой ноги, доля (−15 %). */
    static final double INJURED_LEG_SLOWDOWN = -0.15;
    /** Замедление сломанной ноги, доля (−45 %). */
    static final double BROKEN_LEG_SLOWDOWN = -0.45;

    @SubscribeEvent
    public static void onEntityTickPost(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)
                || player.level().isClientSide()) {
            return;
        }
        long gameTime = player.level().getGameTime();
        int interval = Config.LIMB_TICK_INTERVAL.get();
        if (gameTime % interval != player.getId() % interval) {
            return;
        }
        if (!Config.LIMB_ENABLED.get() || player.isDeadOrDying()) {
            clearModifiers(player);
            return;
        }
        LimbData data = LimbData.get(player);
        if (!data.hasAnyDamage()) {
            clearModifiers(player);
            LimbSyncPacket.sendIfChanged(player);
            return;
        }
        recalc(player, data);
        naturalRegen(player, data);
        LimbSyncPacket.sendIfChanged(player);
    }

    /**
     * Естественное восстановление (S46.4, PLAN 4.4): раненые (не
     * сломанные) части +{@code limb.naturalRegenPerMinute} в минуту
     * при полном HP и сытости ≥ 18 (условия ванильной регенерации);
     * сломанные — никогда (только шина/аптечка). Дробные HP
     * копятся в {@code LimbData.regenCarry} и применяются целыми.
     */
    static void naturalRegen(Player player, LimbData data) {
        double perMinute = Config.LIMB_NATURAL_REGEN_PER_MINUTE.get();
        if (perMinute <= 0.0 || !data.hasAnyDamage()) {
            return;
        }
        if (player.getHealth() < player.getMaxHealth()
                || player.getFoodData().getFoodLevel() < 18) {
            return;
        }
        double amount = perMinute / 60.0 * Config.LIMB_TICK_INTERVAL.get() / 20.0;
        if (amount <= 0.0) {
            return;
        }
        for (Limb limb : Limb.values()) {
            if (!data.isBroken(limb) && data.hp(limb) < limb.maxHp()) {
                data.addRegen(limb, amount);
            }
        }
    }

    /**
     * Пересчёт всех эффектов частей для игрока. Публично для тестов
     * (мок-игрок не ServerPlayer — событие его не видит, но атрибуты и
     * эффекты работают на любом {@link Player}). Естественная
     * регенерация — отдельно в тик-обработчике ({@link #naturalRegen}).
     */
    public static void recalc(Player player, LimbData data) {
        applyLegSpeedModifiers(player, data);
        applyJumpAndSprintRestrictions(player, data);
        applyArmEffects(player, data);
        applyHeadEffects(player, data);
        applyTorsoEffects(player, data);
    }

    /**
     * Руки (SPEC 2.1): раненая — Слабость I; сломанная — Слабость II +
     * Усталость I. Ванильные {@code MobEffectInstance} с таймером на
     * 2 пересчёта + запас: пока состояние держится — обновление освежает
     * (не стакается); состояние ушло — эффект истекает сам (SPEC 2.3:
     * форс-снятие убило бы чужую Слабость, наложенную ведьмой).
     * Худшая рука задаёт уровень (обе руки не складываются в III).
     */
    private static void applyArmEffects(Player player, LimbData data) {
        int weaknessAmplifier = -1;
        boolean fatigue = false;
        for (Limb arm : new Limb[] { Limb.ARM_LEFT, Limb.ARM_RIGHT }) {
            if (data.isBroken(arm)) {
                weaknessAmplifier = Math.max(weaknessAmplifier, 1);
                fatigue = true;
            } else if (data.isInjured(arm)) {
                weaknessAmplifier = Math.max(weaknessAmplifier, 0);
            }
        }
        if (weaknessAmplifier >= 0) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.WEAKNESS, effectDurationTicks(), weaknessAmplifier));
        }
        if (fatigue) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.DIG_SLOWDOWN, effectDurationTicks(), 0));
        }
    }

    /** Длительность эффектов частей: 2 пересчёта + 20 тиков запаса. */
    private static int effectDurationTicks() {
        return Config.LIMB_TICK_INTERVAL.get() * 2 + 20;
    }

    /**
     * Голова (SPEC 2.1): раненая — эпизоды Тошноты (раз в 30 с по
     * фазе игрока); сломанная — Тошнота постоянно + вспышки Слепоты
     * (раз в 10 с). Эпизоды по модулю игрового времени с фазой
     * {@code player.getId()} — размазка нагрузки.
     */
    private static void applyHeadEffects(Player player, LimbData data) {
        long gameTime = player.level().getGameTime();
        int phase = Math.floorMod(player.getId(), 600);
        if (data.isBroken(Limb.HEAD)) {
            // Постоянная Тошнота: обновляется каждым пересчётом
            player.addEffect(new MobEffectInstance(
                    MobEffects.CONFUSION, effectDurationTicks(), 0));
            // Вспышки Слепоты: раз в 200 тиков (10 с)
            if (Math.floorMod(gameTime, 200) == Math.floorMod(player.getId(), 200)) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.BLINDNESS,
                        Config.LIMB_BLIND_FLASH_SECONDS.get() * 20, 0));
            }
        } else if (data.isInjured(Limb.HEAD)) {
            // Эпизоды Тошноты: раз в 600 тиков (30 с)
            if (Math.floorMod(gameTime, 600) == phase) {
                player.addEffect(new MobEffectInstance(
                        MobEffects.CONFUSION,
                        Config.LIMB_HEAD_NAUSEA_SECONDS.get() * 20, 0));
            }
        }
    }

    /**
     * Торс (SPEC 2.1/2.2): раненый — Усталость I; кровотечение —
     * устойчивое состояние (включается переломом торса в
     * {@code LimbData.damage}, останавливается бинтом/аптечкой/лечением),
     * тик только наносит урон по таймеру.
     */
    private static void applyTorsoEffects(Player player, LimbData data) {
        if (data.isInjured(Limb.TORSO)) {
            player.addEffect(new MobEffectInstance(
                    MobEffects.DIG_SLOWDOWN, effectDurationTicks(), 0));
        }
        if (data.isBleeding() && data.isBroken(Limb.TORSO)) {
            tickBleeding(player);
        }
    }

    /**
     * Тик кровотечения: раз в {@code limb.bleedIntervalSeconds} урон
     * {@code limb.bleedDamage} HP собственным источником
     * {@code outbreak:bleeding} (LimbDamageHandler.BLEEDING — защита
     * от рекурсии и отдельное сообщение о смерти). Выделено для
     * тестов с заданным временем.
     */
    static void tickBleeding(Player player) {
        long gameTime = player.level().getGameTime();
        int intervalTicks = Config.LIMB_BLEED_INTERVAL_SECONDS.get() * 20;
        if (Math.floorMod(gameTime, intervalTicks) != Math.floorMod(player.getId(), intervalTicks)) {
            return;
        }
        if (!(player instanceof ServerPlayer) || !PlayerProtection.canModHurt(player)) {
            return;
        }
        float damage = Config.LIMB_BLEED_DAMAGE.get().floatValue();
        if (damage > 0.0F) {
            player.hurt(player.level().damageSources()
                    .source(LimbDamageHandler.BLEEDING), damage);
        }
    }

    /**
     * Ноги: модификатор скорости на каждую ногу по её состоянию.
     * Пересчёт идентентичен каждый раз: снять все свои модификаторы,
     * добавить актуальные — просто и без рассинхрона состояний.
     */
    private static void applyLegSpeedModifiers(Player player, LimbData data) {
        applyLegModifier(player, Limb.LEG_LEFT, data);
        applyLegModifier(player, Limb.LEG_RIGHT, data);
    }

    /**
     * Сломанная нога: запрет прыжка (модификатор {@code JUMP_STRENGTH}
     * {@code outbreak:limb_jump} = −1.0 — {@code LivingJumpEvent} в 1.21.1
     * не отменяемый, FACTS 3; base 0.42 → прыжок невозможен, Jump Boost
     * до II всё ещё даёт ~0.02 — недопрыгивает на блок) и запрет спринта
     * (серверный сброс флага, тик ловит его раньше клиента).
     */
    private static void applyJumpAndSprintRestrictions(Player player, LimbData data) {
        boolean brokenLeg = data.isBroken(Limb.LEG_LEFT) || data.isBroken(Limb.LEG_RIGHT);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(Limb.jumpModifierId());
            if (brokenLeg) {
                jump.addTransientModifier(new AttributeModifier(
                        Limb.jumpModifierId(), -1.0, AttributeModifier.Operation.ADD_VALUE));
            }
        }
        if (brokenLeg && player.isSprinting()) {
            player.setSprinting(false);
        }
    }

    /** Один модификатор ноги: снятие всегда, добавление при повреждении. */
    private static void applyLegModifier(Player player, Limb leg, LimbData data) {
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED);
        if (speed == null) {
            return;
        }
        speed.removeModifier(leg.id());
        double amount = 0.0;
        if (data.isBroken(leg)) {
            amount = BROKEN_LEG_SLOWDOWN;
        } else if (data.isInjured(leg)) {
            amount = INJURED_LEG_SLOWDOWN;
        }
        if (amount != 0.0) {
            speed.addTransientModifier(new AttributeModifier(
                    leg.id(), amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
    }

    /**
     * Снять все модификаторы частей (смерть, сброс, {@code limb.enabled=false},
     * здоровые части). Вызывается также из команды {@code limbs clear}
     * и обработчика смерти.
     */
    public static void clearModifiers(Player player) {
        remove(player, Attributes.MOVEMENT_SPEED, Limb.LEG_LEFT);
        remove(player, Attributes.MOVEMENT_SPEED, Limb.LEG_RIGHT);
        AttributeInstance jump = player.getAttribute(Attributes.JUMP_STRENGTH);
        if (jump != null) {
            jump.removeModifier(Limb.jumpModifierId());
        }
    }

    private static void remove(Player player, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, Limb limb) {
        AttributeInstance instance = player.getAttribute(attribute);
        if (instance != null) {
            instance.removeModifier(limb.id());
        }
    }
}
