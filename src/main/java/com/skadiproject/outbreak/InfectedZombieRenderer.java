package com.skadiproject.outbreak;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

/**
 * Рендерер InfectedZombie: модель ванильного зомби,
 * текстура — перекрашенная копия ванильной (признак заражения).
 * В S6 сюда добавится выбор текстуры по variant и origin.
 */
public class InfectedZombieRenderer extends ZombieRenderer {

    private static final ResourceLocation INFECTED_ZOMBIE_LOCATION =
            ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "textures/entity/infected_zombie/infected_zombie.png");

    public InfectedZombieRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Zombie entity) {
        return INFECTED_ZOMBIE_LOCATION;
    }
}
