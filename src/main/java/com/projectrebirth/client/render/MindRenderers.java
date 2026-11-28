package com.projectrebirth.client.render;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.machinemind.MindDroneEntity;
import com.projectrebirth.machinemind.MindRattlerEntity;
import com.projectrebirth.machinemind.MindRangedEntity;
import com.projectrebirth.machinemind.MindSiegeEntity;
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
                private final MindSiegeEntity.Mount[] mounts = MindSiegeEntity.Mount.values();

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
                    if (!(robot instanceof MindSiegeEntity siege) || !siege.isCalamity()) return;
                    for (MindSiegeEntity.Mount mount : mounts) {
                        GeoBone bone = getAnimationProcessor().getBone(mount.bone);
                        if (bone == null) continue;
                        var aim = siege.displayedAim(mount, state.getPartialTick());
                        bone.setRotX(aim.getX() * Mth.DEG_TO_RAD);
                        bone.setRotY(-aim.getY() * Mth.DEG_TO_RAD);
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
