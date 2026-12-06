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

/**
 * Слой «гниль» двойника игрока (S16.1): полупрозрачные пятна поверх скина
 * игрока. Рисуется той же моделью и той же UV-раскладкой, что скин, поэтому
 * рисунок ложится на лицо, корпус и конечности без искажений.
 *
 * <p>Слой включается только у двойника ({@code playerDouble}), звёзд слой
 * не трогает.
 */
public class ZombieRotLayer<T extends net.minecraft.world.entity.monster.Zombie,
        M extends ZombieModel<T>> extends RenderLayer<T, M> {

    private static final ResourceLocation ROT =
            ResourceLocation.fromNamespaceAndPath(Outbreak.MODID,
                    TextureRegistry.DOUBLE_ROT_TEXTURE + ".png");

    public ZombieRotLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(entity instanceof InfectedZombie zombie)) {
            return;
        }
        if (zombie.getPlayerUuid() == null) {
            return;
        }
        if (!ClientConfig.SPEC.isLoaded() || !ClientConfig.CUSTOM_MODELS.get()) {
            return;
        }
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(ROT));
        this.getParentModel().renderToBuffer(poseStack, consumer, packedLight,
                OverlayTexture.NO_OVERLAY);
    }
}
