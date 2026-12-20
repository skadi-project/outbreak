package com.skadiproject.outbreak;

import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * S5.3: прерывание применения медицинских предметов.
 *
 * <p>PLAN.md S5.3: «Прерывается при движении или уроне (по умолчанию:
 * при уроне)». Урон — отмена входящего урона не нужна: достаточно
 * остановить использование; применяется {@link LivingIncomingDamageEvent}
 * (до расчёта урона, работает и для блокируемого урона).
 * Движение — опция в конфиге (по умолчанию выключена): проверяется
 * горизонтальная скорость в тике использования.
 *
 * <p>Прерывание через {@link LivingEntity#stopUsingItem()} не вызывает
 * {@code finishUsingItem} — эффект не применяется, предмет не тратится.
 */
@EventBusSubscriber(modid = Outbreak.MODID)
public class MedicalInterruptHandler {

    @SubscribeEvent
    public static void onLivingIncomingDamage(LivingIncomingDamageEvent event) {
        if (!Config.USE_INTERRUPT_ON_DAMAGE.get()) {
            return;
        }
        LivingEntity entity = event.getEntity();
        if (entity.level().isClientSide()) {
            return;
        }
        if (entity.isUsingItem() && entity.getUseItem().getItem() instanceof MedicalItem) {
            entity.stopUsingItem();
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.debug("[Outbreak] Medical use interrupted by damage: {}",
                        entity.getName().getString());
            }
        }
    }

    /**
     * F07 (S79.2): прерывание применения медицинского предмета движением,
     * если включён {@code interruptUseOnMovement} (по умолчанию false —
     * поведение как раньше, только урон). Проверяется горизонтальное
     * перемещение/скорость игрока на сервере.
     */
    @SubscribeEvent
    public static void onPlayerTickPost(PlayerTickEvent.Post event) {
        if (!Config.USE_INTERRUPT_ON_MOVEMENT.get()) {
            return;
        }
        Player player = event.getEntity();
        if (player.level().isClientSide()) {
            return;
        }
        if (!player.isUsingItem() || !(player.getUseItem().getItem() instanceof MedicalItem)) {
            return;
        }
        double dx = player.getX() - player.xo;
        double dz = player.getZ() - player.zo;
        boolean moved = dx * dx + dz * dz > 1.0E-4
                || player.getDeltaMovement().horizontalDistanceSqr() > 1.0E-4;
        if (moved) {
            player.stopUsingItem();
            if (Config.DEBUG.get()) {
                Outbreak.LOGGER.debug("[Outbreak] Medical use interrupted by movement: {}",
                        player.getName().getString());
            }
        }
    }
}
