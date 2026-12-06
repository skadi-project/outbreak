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
 * Рендерер InfectedZombie: ванильная модель зомби плюс текстура из
 * {@link TextureRegistry} (S14.2). Геометрия не подменяется, поэтому
 * броня, предметы в руках и ванильные анимации работают как раньше.
 *
 * <p>Выбор текстуры: двойник игрока → босс → вид → origin → база.
 * Клиентский конфиг {@code customModels=false} возвращает вид 1.0.
 *
 * <p>S4.5: зомби-двойник игрока (умер от заражения) рисуется со скином
 * игрока — текстура берётся из SkinManager по сохранённому UUID.
 * Модель зомби использует ту же раскладку UV, что и скин игрока (64x64).
 */
public class InfectedZombieRenderer extends ZombieRenderer {

    /** Текстура версии 1.0: тонированная копия ванильной зомби. */
    private static final ResourceLocation LEGACY_LOCATION =
            ResourceLocation.fromNamespaceAndPath(Outbreak.MODID,
                    "textures/entity/infected_zombie/infected_zombie.png");

    @SuppressWarnings({"unchecked", "rawtypes"})
    public InfectedZombieRenderer(EntityRendererProvider.Context context) {
        super(context);
        // S14.5: слой свечения (глаза и вены) поверх основной текстуры
        this.addLayer((net.minecraft.client.renderer.entity.layers.RenderLayer) new ZombieGlowLayer(this));
        // S16.1: слой «гниль» поверх скина двойника игрока
        this.addLayer((net.minecraft.client.renderer.entity.layers.RenderLayer) new ZombieRotLayer(this));
        // S18.6: багровое усиление босса второго круга
        this.addLayer((net.minecraft.client.renderer.entity.layers.RenderLayer) new ZombieEmpoweredLayer(this));
    }

    /**
     * Масштаб модели босса (S18.2): без него Колосс ростом 5,5 блока
     * рисовался моделью 1,95 и «проваливался» в собственный хитбокс.
     * Хитбокс не затрагивается — он задаётся габаритами вида.
     */
    @Override
    protected void scale(Zombie entity, com.mojang.blaze3d.vertex.PoseStack poseStack,
                         float partialTick) {
        super.scale(entity, poseStack, partialTick);
        if (entity instanceof InfectedZombie zombie) {
            float scale = zombie.getRenderScale();
            if (scale > 1.001F) {
                poseStack.scale(scale, scale, scale);
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(Zombie entity) {
        if (!ClientConfig.SPEC.isLoaded() || !ClientConfig.CUSTOM_MODELS.get()) {
            return LEGACY_LOCATION;
        }
        if (!(entity instanceof InfectedZombie zombie)) {
            return LEGACY_LOCATION;
        }

        boolean playerDouble = zombie.getPlayerUuid() != null;
        if (playerDouble) {
            return playerSkinTexture(zombie.getPlayerUuid(), zombie.getPlayerName());
        }

        TextureRegistry.Entry entry = TextureRegistry.pick(false, zombie.getVariantId(), zombie.getOrigin());
        if (entry == null) {
            return LEGACY_LOCATION;
        }
        // S19.5: если файл текстуры пропал (битый ресурспак, неполная сборка),
        // отдаём вид 1.0 и один раз предупреждаем — вместо фиолетового шаблона.
        return TextureFallback.resolve(
                Minecraft.getInstance().getResourceManager(),
                entry.id(), entry.textureLocation(), LEGACY_LOCATION);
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
