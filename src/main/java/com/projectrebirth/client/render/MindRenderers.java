package com.projectrebirth.client.render;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.machinemind.MindDroneEntity;
import com.projectrebirth.machinemind.MindRattlerEntity;
import com.projectrebirth.machinemind.MindRangedEntity;
import com.projectrebirth.weapons.WeaponRegistry;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;
import software.bernie.geckolib.util.RenderUtil;
import com.projectrebirth.machinemind.MindModuleBlockEntity;

import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.animation.AnimationState;
import software.bernie.geckolib.model.GeoModel;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.GeoEntityRenderer;
import software.bernie.geckolib.renderer.layer.AutoGlowingGeoLayer;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

/** 1.9.0, block F: the modules of a node of the machine mind (the computer by its stage) and its drone, all GeckoLib with glowing lines. */
public final class MindRenderers {
    private MindRenderers() {
    }

    private static final String[] HELD_BOW_MODELS = {"bow", "bow_draw", "crossbow", "crossbow_draw"};

    private static ModelResourceLocation heldBowModel(String variant) {
        return ModelResourceLocation.standalone(ProjectRebirth.id("item/mind_held_" + variant));
    }

    public static void registerModels(ModelEvent.RegisterAdditional event) {
        for (String variant : HELD_BOW_MODELS) {
            event.register(heldBowModel(variant));
        }
    }

    public static class Module<T extends MindModuleBlockEntity> extends GeoBlockRenderer<T> {
        public Module(BlockEntityRendererProvider.Context context) {
            super(new ModuleModel<>());
            addRenderLayer(new AutoGlowingGeoLayer<>(this) {
                /** A dead node does not glow. */
                @Override
                public void render(PoseStack poseStack, T module, BakedGeoModel model, RenderType renderType, MultiBufferSource buffers,
                                   VertexConsumer buffer, float partialTick, int packedLight, int packedOverlay) {
                    if (module.shownActive()) {
                        super.render(poseStack, module, model, renderType, buffers, buffer, partialTick, packedLight, packedOverlay);
                    }
                }
            });
        }

        @Override
        public AABB getRenderBoundingBox(T module) {
            return new AABB(module.getBlockPos()).inflate(3.0, 0.0, 3.0).expandTowards(0.0, 5.0, 0.0);
        }

        @Override
        public int getViewDistance() {
            return 128;
        }
    }

    private static class ModuleModel<T extends MindModuleBlockEntity> extends GeoModel<T> {
        private static String name(MindModuleBlockEntity module) {
            return module.module().model(module.tier());
        }

        @Override
        public ResourceLocation getModelResource(T module) {
            return ProjectRebirth.id("geo/block/" + name(module) + ".geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(T module) {
            return ProjectRebirth.id("textures/block/" + name(module) + ".png");
        }

        @Override
        public ResourceLocation getAnimationResource(T module) {
            return ProjectRebirth.id("animations/block/" + name(module) + ".animation.json");
        }
    }

    public static class Drone extends GeoEntityRenderer<MindDroneEntity> {
        public Drone(EntityRendererProvider.Context context) {
            super(context, new DroneModel());
            this.shadowRadius = 0.35f;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
        }
    }

    public static class Robot<T extends MindRattlerEntity> extends GeoEntityRenderer<T> {
        private final java.util.List<PoseStack.Pose> cannonFlashes = new java.util.ArrayList<>(2);

        @Override
        public void render(T robot, float yaw, float partialTick, PoseStack pose, MultiBufferSource buffers, int light) {
            cannonFlashes.clear();
            super.render(robot, yaw, partialTick, pose, buffers, light);
            for (var flash : cannonFlashes) {
                MuzzleFlash.draw(flash, buffers, MuzzleFlash.age(robot.getId(), partialTick), MuzzleFlash.seed(robot.getId()), 0.55f);
            }
            cannonFlashes.clear();
            if (robot instanceof com.projectrebirth.machinemind.MindCalamityEntity giant && giant.shielded()) {
                drawShield(pose, buffers, giant.tickCount + partialTick, giant.getBbWidth() / 2 + 1.6f, giant.getBbHeight() + 0.8f);
            }
        }

        private static final ResourceLocation SHIELD = ProjectRebirth.id("textures/entity/mind_calamity_shield.png");

        /** The Calamity's shield: a translucent red field round it, the pattern drifting upwards. */
        private static void drawShield(PoseStack pose, MultiBufferSource buffers, float time, float half, float height) {
            VertexConsumer out = buffers.getBuffer(RenderType.entityTranslucentEmissive(SHIELD));
            var matrix = pose.last();
            float pulse = 0.85f + 0.15f * Mth.sin(time * 0.25f), v0 = time * 0.01f, v1 = v0 + height / 2;
            int alpha = (int) (255 * pulse);
            float[][] sides = {{-half, -half, half, -half}, {half, -half, half, half}, {half, half, -half, half}, {-half, half, -half, -half}};
            for (float[] side : sides) {
                float u1 = Math.abs(side[2] - side[0] + side[3] - side[1]) / 2;
                for (boolean outward : new boolean[] {true, false}) {
                    float ax = outward ? side[0] : side[2], az = outward ? side[1] : side[3];
                    float bx = outward ? side[2] : side[0], bz = outward ? side[3] : side[1];
                    vertex(out, matrix, ax, -0.2f, az, 0, v1, alpha);
                    vertex(out, matrix, bx, -0.2f, bz, u1, v1, alpha);
                    vertex(out, matrix, bx, height, bz, u1, v0, alpha);
                    vertex(out, matrix, ax, height, az, 0, v0, alpha);
                }
            }
            for (boolean outward : new boolean[] {true, false}) {
                float a = outward ? -half : half;
                vertex(out, matrix, a, height, -half, 0, 0, alpha);
                vertex(out, matrix, -a, height, -half, half, 0, alpha);
                vertex(out, matrix, -a, height, half, half, half, alpha);
                vertex(out, matrix, a, height, half, 0, half, alpha);
            }
        }

        private static void vertex(VertexConsumer out, PoseStack.Pose matrix, float x, float y, float z, float u, float v, int alpha) {
            out.addVertex(matrix, x, y, z).setColor(255, 255, 255, alpha).setUv(u, v)
                    .setOverlay(net.minecraft.client.renderer.texture.OverlayTexture.NO_OVERLAY).setLight(0xF000F0).setNormal(matrix, 0, 1, 0);
        }

        @Override
        public void renderRecursively(PoseStack pose, T robot, GeoBone bone, RenderType type, MultiBufferSource buffers,
                                      VertexConsumer vertices, boolean reRender, float partialTick, int light, int overlay, int color) {
            if (!reRender && bone.getName().startsWith("cannon_muzzle_") && MuzzleFlash.age(robot.getId(), partialTick) < 1.0f) {
                cannonFlashes.add(MuzzleFlash.capture(pose, bone));
            }
            super.renderRecursively(pose, robot, bone, type, buffers, vertices, reRender, partialTick, light, overlay, color);
        }

        public Robot(EntityRendererProvider.Context context) {
            super(context, new GeoModel<T>() {
                private final com.projectrebirth.machinemind.MindCalamityEntity.Mount[] mounts = com.projectrebirth.machinemind.MindCalamityEntity.Mount.values();

                private String id(T robot) {
                    return net.minecraft.world.entity.EntityType.getKey(robot.getType()).getPath();
                }

                @Override
                public ResourceLocation getModelResource(T robot) {
                    return ProjectRebirth.id("geo/entity/" + id(robot) + ".geo.json");
                }

                @Override
                public ResourceLocation getTextureResource(T robot) {
                    return ProjectRebirth.id("textures/entity/" + id(robot) + ".png");
                }

                @Override
                public ResourceLocation getAnimationResource(T robot) {
                    return ProjectRebirth.id("animations/entity/" + id(robot) + ".animation.json");
                }

                @Override
                public void setCustomAnimations(T robot, long instanceId, AnimationState<T> state) {
                    if (!(robot instanceof com.projectrebirth.machinemind.MindCalamityEntity giant)) return;
                    for (var mount : mounts) {
                        GeoBone bone = getAnimationProcessor().getBone(mount.bone);
                        if (bone == null) continue;
                        var aim = giant.displayedAim(mount, state.getPartialTick());
                        // the gatlings are turned by the code alone; the cannon arm adds the aim to its clip
                        float base = mount == com.projectrebirth.machinemind.MindCalamityEntity.Mount.CANNON ? bone.getRotX() : 0;
                        float baseY = mount == com.projectrebirth.machinemind.MindCalamityEntity.Mount.CANNON ? bone.getRotY() : 0;
                        bone.setRotX(base + aim.getX() * Mth.DEG_TO_RAD);
                        bone.setRotY(baseY - aim.getY() * Mth.DEG_TO_RAD);
                    }
                }
            });
            shadowRadius = 0.4f;
            addRenderLayer(new AutoGlowingGeoLayer<>(this));
            addRenderLayer(new RobotWeaponLayer<>(this));
        }
    }

    private static final class RobotWeaponLayer<T extends MindRattlerEntity> extends BlockAndItemGeoLayer<T> {
        RobotWeaponLayer(Robot<T> renderer) {
            super(renderer);
        }

        @Override
        public void renderForBone(PoseStack pose, T entity, GeoBone bone, RenderType type, MultiBufferSource buffers,
                                  VertexConsumer vertices, float partialTick, int light, int overlay) {
            if (!(entity instanceof MindRangedEntity robot) || !bone.getName().equals("held_weapon")) {
                return;
            }
            pose.pushPose();
            RenderUtil.translateToPivotPoint(pose, bone);
            switch (robot.kind()) {
                case RIFLE, AUTOMATIC -> {
                    var item = robot.kind() == com.projectrebirth.machinemind.MindRangedKind.RIFLE
                            ? WeaponRegistry.BATTLE_RIFLE.get() : WeaponRegistry.ASSAULT_RIFLE.get();
                    pose.scale(0.36f, 0.36f, 0.36f);
                    WeaponRenderer.INSTANCE.draw(pose, WeaponView.mindWeapon(robot, item, partialTick), buffers, light, partialTick, WeaponRenderer.Space.NONE);
                }
                case ARCHER, CROSSBOW -> {
                    boolean left = robot.kind() == com.projectrebirth.machinemind.MindRangedKind.ARCHER;
                    ItemStack held = robot.getItemInHand(robot.weaponHand());
                    ItemStack stack = held.isEmpty() ? new ItemStack(left ? Items.BOW : Items.CROSSBOW) : held;
                    String variant = (left ? "bow" : "crossbow") + (robot.isUsingItem() ? "_draw" : "");
                    Minecraft mc = Minecraft.getInstance();
                    var model = mc.getModelManager().getModel(heldBowModel(variant));
                    mc.getItemRenderer().render(stack, ItemDisplayContext.NONE, false, pose, buffers, light, overlay, model);
                }
                case GATLING, STRIDER -> { }
            }
            pose.popPose();
        }
    }

    private static class DroneModel extends GeoModel<MindDroneEntity> {
        @Override
        public ResourceLocation getModelResource(MindDroneEntity drone) {
            return ProjectRebirth.id("geo/entity/mind_drone.geo.json");
        }

        @Override
        public ResourceLocation getTextureResource(MindDroneEntity drone) {
            return ProjectRebirth.id("textures/entity/mind_drone.png");
        }

        @Override
        public ResourceLocation getAnimationResource(MindDroneEntity drone) {
            return ProjectRebirth.id("animations/entity/mind_drone.animation.json");
        }
    }
}
