package com.skadiproject.outbreak;

import com.skadiproject.outbreak.entity.InfectedZombie;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientReloadListenersEvent;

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

    /**
     * S19.5: сброс кеша текстур при перезагрузке ресурсов (F3+T, смена
     * ресурспака). Иначе включённый пак не подменил бы текстуру до
     * перезапуска игры, а починенный файл остался бы «пропавшим».
     */
    @SubscribeEvent
    public static void onRegisterReloadListeners(RegisterClientReloadListenersEvent event) {
        event.registerReloadListener(new net.minecraft.server.packs.resources.SimplePreparableReloadListener<Void>() {
            @Override
            protected Void prepare(net.minecraft.server.packs.resources.ResourceManager manager,
                                   net.minecraft.util.profiling.ProfilerFiller profiler) {
                return null;
            }

            @Override
            protected void apply(Void data,
                                 net.minecraft.server.packs.resources.ResourceManager manager,
                                 net.minecraft.util.profiling.ProfilerFiller profiler) {
                TextureFallback.invalidate();
            }
        });
    }
}
