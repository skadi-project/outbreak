package com.skadiproject.outbreak;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * S23.3: клиентская тонировка яйца призыва — слой 0 цветом основы,
 * слой 1 цветом пятен (EggColors; модель предмета egg_base + egg_spots).
 */
@EventBusSubscriber(modid = Outbreak.MODID, value = Dist.CLIENT)
public class EggClient {

    @SubscribeEvent
    public static void onRegisterItemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> switch (tintIndex) {
            case 0 -> EggColors.primary(stack);
            case 1 -> EggColors.secondary(stack);
            default -> -1; // нетонируемый слой
        }, Outbreak.INFECTED_ZOMBIE_EGG.get());
    }
}
