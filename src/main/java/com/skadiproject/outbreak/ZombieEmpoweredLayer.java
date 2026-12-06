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
 * Слой усиленного облика босса второго круга (S18.6): багровые шипы и вены
 * поверх текстуры. Включается для боссов с {@code bossRound >= 1}.
 *
 * <p>Так усиление видно в игре, а не только в характеристиках: после 50-й
 * волны босс приходит с тем же силуэтом, но в багровом усилении.
 */
public class ZombieEmpoweredLayer<T extends net.minecraft.world.entity.monster.Zombie,
        M extends ZombieModel<T>> extends RenderLayer<T, M> {

    public ZombieEmpoweredLayer(RenderLayerParent<T, M> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack poseStack, MultiBufferSource buffer, int packedLight,
                       T entity, float limbSwing, float limbSwingAmount,
                       float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (!(entity instanceof InfectedZombie zombie) || !zombie.isEmpowered()) {
            return;
        }
        if (!ClientConfig.SPEC.isLoaded() || !ClientConfig.CUSTOM_MODELS.get()) {
            return;
        }
        TextureRegistry.Entry entry = TextureRegistry.pick(false,
                zombie.getVariantId(), zombie.getOrigin());
        if (entry == null || !entry.hasEmpoweredLayer()) {
            return;
        }
        ResourceLocation layer = entry.empoweredLocation();
        if (layer == null) {
            return;
        }
        // S19.5: пропавший слой усиления не рисуем, а не фиолетовым.
        if (!TextureFallback.exists(
                net.minecraft.client.Minecraft.getInstance().getResourceManager(), layer)) {
            return;
        }
        VertexConsumer consumer = buffer.getBuffer(RenderType.entityTranslucent(layer));
        this.getParentModel().renderToBuffer(poseStack, consumer, packedLight,
                OverlayTexture.NO_OVERLAY);
    }
}
