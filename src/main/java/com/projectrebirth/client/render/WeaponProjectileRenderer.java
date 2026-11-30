package com.projectrebirth.client.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.garrison.GarrisonRegistry;
import com.projectrebirth.weapons.WeaponProjectile;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.model.DefaultedEntityGeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * 1.10.0, block C: the projectiles of the weapons. A rocket is the rocket of the mech (its GeckoLib model, nose along the
 * flight); a grenade or anything else is its item, as a thrown item.
 */
public class WeaponProjectileRenderer extends EntityRenderer<WeaponProjectile> {
    private final ThrownItemRenderer<WeaponProjectile> item;
    private final GeoObjectRenderer<RocketLook> rocket = new GeoObjectRenderer<>(new DefaultedEntityGeoModel<>(ProjectRebirth.id("mech_rocket")));

    public WeaponProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.item = new ThrownItemRenderer<>(context, 1.0f, true);
        this.shadowRadius = 0.0f;
    }

    @Override
    public void render(WeaponProjectile projectile, float entityYaw, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int packedLight) {
        if (!projectile.getItem().is(GarrisonRegistry.ROCKET.get())) {
            item.render(projectile, entityYaw, partialTick, poseStack, buffers, packedLight);
            return;
        }
        poseStack.pushPose();
        poseStack.translate(0.0, 0.15, 0.0);
        poseStack.mulPose(Axis.YP.rotationDegrees(180.0f - Mth.rotLerp(partialTick, projectile.yRotO, projectile.getYRot())));
        poseStack.mulPose(Axis.XP.rotationDegrees(Mth.lerp(partialTick, projectile.xRotO, projectile.getXRot())));
        poseStack.translate(0.0, -0.15, 0.0);
        // the object renderer moves a model to the middle of a block; here it stays where the entity is
        poseStack.translate(-0.5f, -0.51f, -0.5f);
        rocket.render(poseStack, RocketLook.INSTANCE, buffers, null, null, packedLight, partialTick);
        poseStack.popPose();
        super.render(projectile, entityYaw, partialTick, poseStack, buffers, packedLight);
    }

    @Override
    public ResourceLocation getTextureLocation(WeaponProjectile projectile) {
        return TextureAtlas.LOCATION_BLOCKS;
    }

    /** The one look of all rockets in flight: it has no animations of its own. */
    private static final class RocketLook implements GeoAnimatable {
        static final RocketLook INSTANCE = new RocketLook();
        private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);

        @Override
        public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        }

        @Override
        public AnimatableInstanceCache getAnimatableInstanceCache() {
            return cache;
        }

        @Override
        public double getTick(Object object) {
            return 0.0;
        }
    }
}
