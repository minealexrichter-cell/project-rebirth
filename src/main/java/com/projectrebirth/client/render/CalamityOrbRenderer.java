package com.projectrebirth.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.machinemind.CalamityOrbEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * The ball of red energy of the Calamity's main cannon: a glowing disc that always faces the camera, turning and throbbing, so
 * it reads as a live charge in flight. It is lit by itself, whatever the light round it. (One layer only: two in one plane
 * fight over depth and the outer one hides the white core; added light washes out to beige against a day sky.)
 */
public class CalamityOrbRenderer extends EntityRenderer<CalamityOrbEntity> {
    private static final ResourceLocation TEXTURE = ProjectRebirth.id("textures/entity/mind_calamity_orb.png");
    private static final RenderType TYPE = RenderType.entityTranslucentEmissive(TEXTURE);

    public CalamityOrbRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(CalamityOrbEntity orb, float yaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light) {
        float time = orb.tickCount + partialTick;
        VertexConsumer consumer = buffers.getBuffer(TYPE);
        poseStack.pushPose();
        poseStack.translate(0.0, 0.3, 0.0);
        poseStack.mulPose(entityRenderDispatcher.cameraOrientation());
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f));
        quad(poseStack, consumer, 1.5f + 0.15f * Mth.sin(time * 1.1f), time * 12.0f, 255);
        poseStack.popPose();
        super.render(orb, yaw, partialTick, poseStack, buffers, light);
    }

    private static void quad(PoseStack poseStack, VertexConsumer consumer, float size, float roll, int bright) {
        poseStack.pushPose();
        poseStack.mulPose(Axis.ZP.rotationDegrees(roll));
        poseStack.scale(size, size, size);
        PoseStack.Pose pose = poseStack.last();
        vertex(consumer, pose, -0.5f, -0.5f, 0, 1, bright);
        vertex(consumer, pose, 0.5f, -0.5f, 1, 1, bright);
        vertex(consumer, pose, 0.5f, 0.5f, 1, 0, bright);
        vertex(consumer, pose, -0.5f, 0.5f, 0, 0, bright);
        poseStack.popPose();
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float u, float v, int bright) {
        consumer.addVertex(pose, x, y, 0.0f).setColor(bright, bright, bright, 255).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(0xF000F0).setNormal(0.0f, 1.0f, 0.0f); // world up, not turned with it: entity shading then leaves it at full brightness from every side
    }

    @Override
    protected int getBlockLightLevel(CalamityOrbEntity orb, BlockPos pos) {
        return 15;
    }

    @Override
    public ResourceLocation getTextureLocation(CalamityOrbEntity orb) {
        return TEXTURE;
    }
}
