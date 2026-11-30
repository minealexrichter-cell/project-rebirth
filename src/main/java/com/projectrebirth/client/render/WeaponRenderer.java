package com.projectrebirth.client.render;

import org.joml.Matrix4f;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projectrebirth.ProjectRebirth;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoObjectRenderer;
import software.bernie.geckolib.util.RenderUtil;

/** Draws a weapon model with its grip at the current point of the pose. Rendering only. */
public final class WeaponRenderer extends GeoObjectRenderer<WeaponView> {
    public static final WeaponRenderer INSTANCE = new WeaponRenderer();
    private static final String MUZZLE = "muzzle";
    private static final String FLASH = "muzzle_flash";
    private static final String EJECTION = "ejection_port";
    /** 1.10.0, block G: a sight fitted takes the place of the weapon's own. */
    private static final String SIGHT = "sight";
    /**
     * 1.10.0, block G: how big the parts of modifications are on each weapon (their models are made for the rifles of power
     * armor); a weapon not listed takes 1.
     */
    private static final java.util.Map<String, Float> MOD_SCALE = java.util.Map.of(
            "pistol", 0.5f, "submachine_gun", 0.6f, "carbine", 0.7f, "heavy_machine_gun", 1.2f, "heavy_rifle", 1.1f,
            "rail_rifle", 1.1f, "rocket_launcher", 1.1f, "flamethrower", 1.1f, "grenade_launcher", 1.1f);
    private static final java.util.Map<com.projectrebirth.weapons.WeaponModType, net.minecraft.world.item.ItemStack> MOD_STACKS =
            new java.util.EnumMap<>(com.projectrebirth.weapons.WeaponModType.class);
    /** The places of the fitted parts, taken while the model is drawn; they are drawn after it (another kind of drawing). */
    private final java.util.List<java.util.Map.Entry<PoseStack.Pose, com.projectrebirth.weapons.WeaponModType>> modPoses = new java.util.ArrayList<>();

    /** How a drawing relates to the world, to learn where the muzzle is. */
    public enum Space {
        /** Relative to the camera, in world directions. */
        WORLD,
        /** Relative to the camera, in its own directions: a first-person hand. */
        VIEW,
        /** In a window, nothing to learn. */
        NONE
    }

    /** A weapon in a hand (an armor's fist, a body's hand, first person) is drawn this much smaller than its model (1.8.0). */
    public static final float HELD_SCALE = 0.85f;

    private Space space = Space.NONE;
    private final Matrix4f viewBase = new Matrix4f();

    private WeaponRenderer() {
        super(new GeoModel<>() {
            @Override
            public ResourceLocation getModelResource(WeaponView view) {
                return ProjectRebirth.id("geo/item/" + view.id() + ".geo.json");
            }

            @Override
            public ResourceLocation getTextureResource(WeaponView view) {
                return ProjectRebirth.id("textures/item/weapon/" + view.textureId() + ".png");
            }

            @Override
            public ResourceLocation getAnimationResource(WeaponView view) {
                return ProjectRebirth.id("animations/item/" + view.id() + ".animation.json");
            }
        });
    }

    /** Call with the pose of the hand event, before anything is added to it. */
    public void beginHand(PoseStack poseStack) {
        viewBase.set(poseStack.last().pose());
    }

    public void draw(PoseStack poseStack, WeaponView view, MultiBufferSource buffers, int light, float partialTick, Space space) {
        this.space = space;
        poseStack.pushPose();
        if (space != Space.NONE) {
            // around the grip, so that it stays in the hand
            poseStack.scale(HELD_SCALE, HELD_SCALE, HELD_SCALE);
        }
        // The renderer moves a model to the middle of a block; here the grip stays at the point given.
        poseStack.translate(-0.5f, -0.51f, -0.5f);
        modPoses.clear();
        render(poseStack, view, buffers, null, null, light, partialTick);
        drawMods(view, buffers, light);
        poseStack.popPose();
    }

    /** 1.10.0, block G: the parts of the fitted modifications, each an item model at its bone of the weapon. */
    private void drawMods(WeaponView view, MultiBufferSource buffers, int light) {
        if (modPoses.isEmpty()) {
            return;
        }
        float scale = MOD_SCALE.getOrDefault(view.id(), 1.0f);
        var itemRenderer = Minecraft.getInstance().getItemRenderer();
        for (var entry : modPoses) {
            net.minecraft.world.item.ItemStack stack = MOD_STACKS.computeIfAbsent(entry.getValue(), com.projectrebirth.weapons.WeaponModding::item);
            if (stack.isEmpty()) {
                continue;
            }
            PoseStack at = new PoseStack();
            at.last().pose().set(entry.getKey().pose());
            at.last().normal().set(entry.getKey().normal());
            at.scale(scale, scale, scale);
            itemRenderer.renderStatic(stack, net.minecraft.world.item.ItemDisplayContext.NONE, light, net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY,
                    at, buffers, Minecraft.getInstance().level, 0);
        }
        modPoses.clear();
    }

    @Override
    public void preRender(PoseStack poseStack, WeaponView view, BakedGeoModel model, MultiBufferSource bufferSource, VertexConsumer buffer,
                          boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        // the flash bone only marks the place; the flash itself is drawn as glowing planes (see drawFlash)
        getGeoModel().getBone(FLASH).ifPresent(bone -> bone.setHidden(true));
        // the bones are shared by every drawing of this model: set each time
        boolean sight = view.mods().in(com.projectrebirth.weapons.WeaponModSlot.SCOPE) != null;
        getGeoModel().getBone(SIGHT).ifPresent(bone -> bone.setHidden(sight));
        super.preRender(poseStack, view, model, bufferSource, buffer, isReRender, partialTick, packedLight, packedOverlay, colour);
    }

    @Override
    public void renderRecursively(PoseStack poseStack, WeaponView view, GeoBone bone, RenderType renderType, MultiBufferSource bufferSource,
                                  VertexConsumer buffer, boolean isReRender, float partialTick, int packedLight, int packedOverlay, int colour) {
        String name = bone.getName();
        if (space != Space.NONE && (name.equals(MUZZLE) || name.equals(EJECTION))) {
            track(poseStack, view, bone, name.equals(MUZZLE));
        }
        if (name.startsWith("mod_")) {
            for (com.projectrebirth.weapons.WeaponModSlot slot : com.projectrebirth.weapons.WeaponModSlot.values()) {
                com.projectrebirth.weapons.WeaponModType fitted = view.mods().in(slot);
                if (fitted != null && name.equals(slot.bone())) {
                    modPoses.add(java.util.Map.entry(MuzzleFlash.capture(poseStack, bone), fitted));
                }
            }
        }
        // 1.10.0, block G: a suppressor hides the flash
        if (name.equals(FLASH) && view.flashAge() < 1.0f && view.mods().in(com.projectrebirth.weapons.WeaponModSlot.BARREL) != com.projectrebirth.weapons.WeaponModType.SUPPRESSOR) {
            drawFlash(poseStack, view, bone, bufferSource);
        }
        int light = packedLight;
        super.renderRecursively(poseStack, view, bone, renderType, bufferSource, buffer, isReRender, partialTick, light, packedOverlay, colour);
    }

    /** The flash of the shot, at the flash bone (see MuzzleFlash). */
    private void drawFlash(PoseStack poseStack, WeaponView view, GeoBone bone, MultiBufferSource buffers) {
        poseStack.pushPose();
        software.bernie.geckolib.util.RenderUtil.prepMatrixForBone(poseStack, bone);
        software.bernie.geckolib.util.RenderUtil.translateToPivotPoint(poseStack, bone);
        MuzzleFlash.draw(poseStack, buffers, view.flashAge(), view.flashSeed(), 1.0f);
        poseStack.popPose();
    }

    private void track(PoseStack poseStack, WeaponView view, GeoBone bone, boolean muzzle) {
        poseStack.pushPose();
        RenderUtil.translateToPivotPoint(poseStack, bone);
        Vector3f point = poseStack.last().pose().transformPosition(new Vector3f());
        poseStack.popPose();
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 world = camera.getPosition();
        if (space == Space.VIEW) {
            // The game's own transform of a hand drawing is taken out, leaving the camera's own directions: right, up, and backwards along Z.
            point = new Matrix4f(viewBase).invert().transformPosition(point);
            Vector3f look = camera.getLookVector();
            Vector3f up = camera.getUpVector();
            Vector3f right = new Vector3f(look).cross(up);
            world = world.add(right.x * point.x + up.x * point.y - look.x * point.z,
                    right.y * point.x + up.y * point.y - look.y * point.z,
                    right.z * point.x + up.z * point.y - look.z * point.z);
        } else {
            world = world.add(point.x, point.y, point.z);
        }
        view.setTrackedPoints(muzzle ? world : null, muzzle ? null : world, view.now());
    }
}
