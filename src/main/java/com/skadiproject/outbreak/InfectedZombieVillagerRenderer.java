package com.skadiproject.outbreak;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieVillagerRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.ZombieVillager;

/**
 * Рендерер зомби-жителя с собственной текстурой (S16.5).
 *
 * <p>Сущность остаётся ванильной: мод её не заменяет, потому что антидот
 * лечит именно {@code ZombieVillager}. Меняется только текстура.
 *
 * <p>Слои профессии и уровня наследуются от ванильного рендерера и рисуются
 * поверх — поэтому профессия остаётся различимой. Модель —
 * {@code ZombieVillagerModel} (64×64, крупный нос), она не подменяется.
 */
public class InfectedZombieVillagerRenderer extends ZombieVillagerRenderer {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath(Outbreak.MODID,
                    "textures/entity/infected_zombie/zombie_villager.png");

    public InfectedZombieVillagerRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(ZombieVillager entity) {
        if (!ClientConfig.SPEC.isLoaded() || !ClientConfig.CUSTOM_ZOMBIE_VILLAGER.get()) {
            return super.getTextureLocation(entity);
        }
        return TEXTURE;
    }
}
