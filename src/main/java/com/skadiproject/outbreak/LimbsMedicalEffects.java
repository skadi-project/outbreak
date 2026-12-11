package com.skadiproject.outbreak;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;

/**
 * 1.4.0 (S46): эффекты медицинских предметов на части тела.
 *
 * <p>Расширения существующих предметов (подтверждено человеком,
 * PLAN.md 1.4.0 раздел 4, существующее поведение не меняется):
 * <ul>
 *   <li>бинт — дополнительно останавливает кровотечение торса (4.2);</li>
 *   <li>аптечка — дополнительно восстанавливает каждую часть на
 *       {@code limb.medkitHeal} её максимума (4.3).</li>
 * </ul>
 *
 * <p>Шина (новый предмет) — фиксирует сломанную руку или ногу до
 * {@code limb.splintRestore} (4.1): на голову и торс не действует.
 */
public final class LimbsMedicalEffects {

    private LimbsMedicalEffects() {
    }

    /**
     * Есть ли сломанная рука или нога (для расхода шины — PLAN 4.1:
     * «если сломанных руки/ноги нет — не тратится»).
     */
    public static boolean hasBrokenLimb(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        LimbData data = LimbData.get(player);
        return data.isBroken(Limb.ARM_LEFT) || data.isBroken(Limb.ARM_RIGHT)
                || data.isBroken(Limb.LEG_LEFT) || data.isBroken(Limb.LEG_RIGHT);
    }

    private static void syncHud(Player player) {
        // S47.1: мгновенное обновление HUD после лечения (мок-игрок в тестах — не ServerPlayer)
        if (player instanceof ServerPlayer serverPlayer) {
            LimbSyncPacket.sendIfChanged(serverPlayer);
        }
    }

    /**
     * Шина: сломанная рука или нога восстанавливается до
     * {@code limb.splintRestore} от максимума. Если сломанных
 * руки/ноги нет — предмет не действует (расход в MedicalItem
     * зависит от результата).
     *
     * @return true, если лечение применено
     */
    public static boolean applySplint(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        LimbData data = LimbData.get(player);
        Limb worst = null;
        for (Limb limb : new Limb[] { Limb.ARM_LEFT, Limb.ARM_RIGHT, Limb.LEG_LEFT, Limb.LEG_RIGHT }) {
            if (data.isBroken(limb)) {
                worst = limb;
                break; // первая по порядку сломанная конечность
            }
        }
        if (worst == null) {
            return false;
        }
        double fraction = Config.LIMB_SPLINT_RESTORE.get();
        int target = (int) Math.round(worst.maxHp() * fraction);
        int restored = data.heal(worst, Math.max(1, target - data.hp(worst)));
        if (restored > 0) {
            // Пересчёт эффектов сразу (снятие замедления/запретов без тика)
            LimbEffectHandler.recalc(player, data);
            syncHud(player);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Splint applied: {} -> {} = {}/{}",
                        player.getName().getString(), worst.serialName(),
                        data.hp(worst), worst.maxHp());
            }
        }
        return restored > 0;
    }

    /**
     * Бинт: остановить кровотечение торса (расширение 4.2).
     *
     * @return true, если кровотечение было и остановлено
     */
    public static boolean bandageStopBleeding(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return false;
        }
        LimbData data = LimbData.get(player);
        if (data.isBleeding()) {
            data.stopBleeding();
            syncHud(player);
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.info("[Outbreak] Bandage stopped bleeding for {}",
                        player.getName().getString());
            }
            return true;
        }
        return false;
    }

    /**
     * Аптечка: восстановить каждую часть на {@code limb.medkitHeal}
     * её максимума, включая сломанные (расширение 4.3), и остановить
     * кровотечение.
     */
    public static void medkitHealLimbs(LivingEntity entity) {
        if (!(entity instanceof Player player)) {
            return;
        }
        LimbData data = LimbData.get(player);
        double fraction = Config.LIMB_MEDKIT_HEAL.get();
        if (fraction <= 0.0) {
            return;
        }
        for (Limb limb : Limb.values()) {
            int amount = (int) Math.round(limb.maxHp() * fraction);
            if (amount > 0) {
                data.heal(limb, amount);
            }
        }
        data.stopBleeding();
        // Пересчёт эффектов сразу
        LimbEffectHandler.recalc(player, data);
        syncHud(player);
        if (Config.DEBUG.get()) {
            Outbreak.LOGGER.info("[Outbreak] Medkit healed limbs of {}",
                    player.getName().getString());
        }
    }
}
