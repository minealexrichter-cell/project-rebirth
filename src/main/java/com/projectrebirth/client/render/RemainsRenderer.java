package com.projectrebirth.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.hostile.RemainsEntity;

import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoEntityRenderer;

/**
 * The remains of a machine or a brute: the creature's own model in its "dead" animation, turned the way it fell. A machine's wreck
 * wears the battered texture &lt;kind&gt;_wreck.png; a brute's body its own skin.
 */
public class RemainsRenderer extends GeoEntityRenderer<RemainsEntity> {
    public RemainsRenderer(EntityRendererProvider.Context context) {
        super(context, new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(RemainsEntity remains) {
                return ProjectRebirth.id("geo/entity/" + remains.kind().id + ".geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(RemainsEntity remains) {
                RemainsEntity.Kind kind = remains.kind();
                return ProjectRebirth.id("textures/entity/" + kind.id + (kind.machine ? "_wreck" : "") + ".png");
            }

            @Override
            public ResourceLocation getAnimationResource(RemainsEntity remains) {
                return ProjectRebirth.id("animations/entity/" + remains.kind().id + ".animation.json");
            }

            /**
             * A mech is always destroyed in its second phase: no chest plate, no rocket pod. A body's wreck shows none of the
             * upgrades and android parts its model carries (they went into the loot or were never there).
             */
            @Override
            public void setCustomAnimations(RemainsEntity remains, long instanceId, software.bernie.geckolib.animation.AnimationState<RemainsEntity> state) {
                if (remains.kind().body()) {
                    for (software.bernie.geckolib.cache.object.GeoBone bone : getAnimationProcessor().getRegisteredBones()) {
                        String name = bone.getName();
                        bone.setHidden(name.startsWith("upgrade_") || name.startsWith("android_") || name.startsWith("jetpack_"));
                    }
                    return;
                }
                boolean mech = remains.kind() == RemainsEntity.Kind.MECH;
                for (String part : new String[] {"plate_front", "left_pod"}) {
                    software.bernie.geckolib.cache.object.GeoBone piece = getAnimationProcessor().getBone(part);
                    if (piece != null) {
                        piece.setHidden(mech);
                    }
                }
            }
        });
        this.shadowRadius = 0.8f;
    }

    @Override
    protected void applyRotations(RemainsEntity remains, PoseStack poseStack, float ageInTicks, float rotationYaw, float partialTick, float nativeScale) {
        // a body or a wreck sinks into the ground in the last fifth of its time, as deep as it is high
        float sink = Math.max(0.0f, (remains.decay() - 0.8f) / 0.2f);
        if (sink > 0.0f) {
            poseStack.translate(0.0f, -sink * Math.max(1.1f, remains.getBbHeight() + 0.3f), 0.0f);
        }
        if (remains.kind() == RemainsEntity.Kind.BEHEMOTH) {
            float scale = com.projectrebirth.hostile.BehemothEntity.MODEL_SCALE;
            poseStack.scale(scale, scale, scale);
        } else if (remains.kind() == RemainsEntity.Kind.MIND_CALAMITY) {
            float scale = com.projectrebirth.machinemind.MindCalamityEntity.MODEL_SCALE;
            poseStack.scale(scale, scale, scale);
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - remains.getYRot()));
    }
}
