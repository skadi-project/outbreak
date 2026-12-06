package com.skadiproject.outbreak;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.skadiproject.outbreak.entity.InfectedZombie;

import net.minecraft.client.model.ZombieModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.monster.Zombie;

/**
 * Слой свечения поверх текстуры зомби (S14.5): глаза и вены рисуются
 * в полную яркость через {@code RenderType.eyes}, не реагируя на освещение.
 *
 * <p>Слой включается для видов из {@link TextureRegistry.Entry#hasGlow()}
 * и выключается клиентским конфигом {@code modelGlow}.
 */
public class ZombieGlowLayer<T extends Zombie, M extends ZombieModel<T>>
        extends RenderLayer<T, M> {

    public ZombieGlowLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!ClientConfig.MODEL_GLOW.get()) {
            return;
        }
        if (!(entity instanceof InfectedZombie zombie)) {
            return;
        }
        TextureRegistry.Entry entry = TextureRegistry.pick(false,
                zombie.getVariantId(), zombie.getOrigin());
        if (entry == null || !entry.hasGlow()) {
            return;
        }
        ResourceLocation glow = entry.glowLocation();
        if (glow == null) {
            return;
        }
        // S19.5: пропавший слой свечения не рисуем вовсе, а не фиолетовым.
        if (!TextureFallback.exists(
                net.minecraft.client.Minecraft.getInstance().getResourceManager(), glow)) {
            return;
        }
        VertexConsumer consumer = buffer.getBuffer(RenderType.eyes(glow));
        this.getParentModel().renderToBuffer(poseStack, consumer, 0xF000F0,
                OverlayTexture.NO_OVERLAY);
    }
}
