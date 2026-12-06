package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * Клиентская регистрация рендерера InfectedZombie.
 * Подписчик только для клиента (Dist.CLIENT); IModBusEvent-события
 * автоматически попадают на шину мода.
 */
@EventBusSubscriber(modid = Outbreak.MODID, value = Dist.CLIENT)
public class InfectedZombieClient {

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(Outbreak.INFECTED_ZOMBIE.get(), InfectedZombieRenderer::new);
        // S16.5: зомби-житель остаётся ванильной сущностью (нужен антидоту),
        // меняется только текстура; слои профессии и уровня сохраняются.
        event.registerEntityRenderer(net.minecraft.world.entity.EntityType.ZOMBIE_VILLAGER,
                InfectedZombieVillagerRenderer::new);
    }
}
