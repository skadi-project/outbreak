package com.skadiproject.outbreak;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ZombieRenderer;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

/**
 * Рендерер InfectedZombie: модель ванильного зомби,
 * текстура — перекрашенная копия ванильной (признак заражения).
 * В S6 сюда добавится выбор текстуры по variant и origin.
 *
 * <p>S4.5: зомби-двойник игрока (умер от заражения) рисуется со скином
 * игрока — текстура берётся из SkinManager по сохранённому UUID.
 * Модель зомби использует ту же раскладку UV, что и скин игрока (64x64),
 * поэтому скин ложится на модель зомби.
 */
public class InfectedZombieRenderer extends ZombieRenderer {

    private static final ResourceLocation INFECTED_ZOMBIE_LOCATION =
            ResourceLocation.fromNamespaceAndPath(Outbreak.MODID, "textures/entity/infected_zombie/infected_zombie.png");

    public InfectedZombieRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override
    public ResourceLocation getTextureLocation(Zombie entity) {
        if (entity instanceof InfectedZombie zombie && zombie.getPlayerUuid() != null) {
            return playerSkinTexture(zombie.getPlayerUuid(), zombie.getPlayerName());
        }
        // S6.1: текстура вида из реестра; без своей текстуры — стандартная
        if (entity instanceof InfectedZombie zombie) {
            var variant = com.skadiproject.outbreak.ZombieVariants.byId(zombie.getVariantId());
            if (variant != null) {
                ResourceLocation texture = variant.textureLocation();
                if (texture != null) {
                    return texture;
                }
            }
        }
        return INFECTED_ZOMBIE_LOCATION;
    }

    /**
     * Скин игрока по UUID; пока скин не скачан — стандартный (Steve).
     */
    private static ResourceLocation playerSkinTexture(UUID uuid, String name) {
        GameProfile profile = new GameProfile(uuid, name == null || name.isEmpty() ? "unknown" : name);
        PlayerSkin skin = Minecraft.getInstance().getSkinManager().getInsecureSkin(profile);
        return skin.texture();
    }
}
