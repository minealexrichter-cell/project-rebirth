package com.projectrebirth.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.weapons.ShieldWallEntity;

import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;

/**
 * 1.10.0, block E: the wall of a shield projector: a translucent field with a grid, glowing by itself, seen from both sides.
 * Blue while strong, turning amber as its strength goes; it flares up for a moment when hit and shimmers a little; cracks
 * show when less than two thirds of its strength is left.
 */
public class ShieldWallRenderer extends EntityRenderer<ShieldWallEntity> {
    private static final ResourceLocation FIELD = ProjectRebirth.id("textures/entity/shield_wall.png");
    private static final ResourceLocation CRACKS = ProjectRebirth.id("textures/entity/shield_wall_cracks.png");

    public ShieldWallRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(ShieldWallEntity wall, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        float strength = wall.strength();
        float time = wall.tickCount + partialTick;
        float sinceHit = wall.level().getGameTime() + partialTick - wall.lastHit();
        float flare = sinceHit >= 0.0f && sinceHit < 5.0f ? 1.0f - sinceHit / 5.0f : 0.0f;
        // blue (0.45, 0.85, 1.0) to amber (1.0, 0.7, 0.25)
        float amber = 1.0f - strength;
        float r = Mth.lerp(amber, 0.45f, 1.0f);
        float g = Mth.lerp(amber, 0.85f, 0.7f);
        float b = Mth.lerp(amber, 1.0f, 0.25f);
        float alpha = Mth.clamp(0.32f + 0.06f * Mth.sin(time * 0.6f) + 0.45f * flare, 0.0f, 1.0f);
        quad(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(FIELD)), wall, r, g, b, alpha, time * 0.02f);
        if (strength < 0.66f) {
            quad(poseStack, buffers.getBuffer(RenderType.entityTranslucentEmissive(CRACKS)), wall, 1.0f, 1.0f, 1.0f,
                    Mth.clamp((0.66f - strength) * 1.8f, 0.0f, 0.9f), 0.0f);
        }
        super.render(wall, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    /** The plane of the wall, both faces; the texture repeats once per block and drifts slowly upwards. */
    private static void quad(PoseStack poseStack, VertexConsumer buffer, ShieldWallEntity wall, float r, float g, float b, float a, float drift) {
        float half = wall.wallWidth() / 2.0f;
        float h = wall.wallHeight();
        Matrix4f pose = poseStack.last().pose();
        float u = wall.wallWidth();
        float[][] corners = wall.alongX()
                ? new float[][] {{-half, 0, 0}, {half, 0, 0}, {half, h, 0}, {-half, h, 0}}
                : new float[][] {{0, 0, -half}, {0, 0, half}, {0, h, half}, {0, h, -half}};
        float[][] uv = {{0, h + drift}, {u, h + drift}, {u, drift}, {0, drift}};
        int light = LightTexture.FULL_BRIGHT;
        for (int side = 0; side < 2; side++) {
            for (int i = 0; i < 4; i++) {
                int k = side == 0 ? i : 3 - i;
                buffer.addVertex(pose, corners[k][0], corners[k][1], corners[k][2]).setColor(r, g, b, a).setUv(uv[k][0], uv[k][1])
                        .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(0.0f, 1.0f, 0.0f);
            }
        }
    }

    @Override
    public ResourceLocation getTextureLocation(ShieldWallEntity wall) {
        return FIELD;
    }
}
