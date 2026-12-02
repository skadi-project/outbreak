package com.skadiproject.outbreak;

import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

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
}
