package com.projectrebirth.client;

import org.joml.Matrix4f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.client.render.WeaponView;
import com.projectrebirth.powerarmor.PowerArmorEntity;
import com.projectrebirth.weapons.ProtectionClass;
import com.projectrebirth.weapons.WeaponModType;
import com.projectrebirth.weapons.WeaponModding;
import com.projectrebirth.weapons.Weapons;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/**
 * What the weapon modifications show (1.10.0, block G), client only, deciding nothing: the thermal sight outlines the living
 * through walls while its owner aims, and the laser sight draws a red beam from the muzzle to where it points, for every
 * player holding one in sight. The flashlight's light is a block of the server ({@code Weapons.updateFlashlight}).
 */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID, value = Dist.CLIENT)
public final class WeaponModClient {
    private static final double LASER_VIEWERS = 64.0;
    private static final int MAX_LASERS = 16;

    private WeaponModClient() {
    }

    /** Whether the local player aims a weapon now: as a pilot, or as a survivor holding the right button. */
    private static boolean aiming(Player player) {
        return player.getVehicle() instanceof PowerArmorEntity armor ? armor.isAimingWeapon()
                : player.isUsingItem() && player.getUsedItemHand() == InteractionHand.MAIN_HAND;
    }

    /** Called by the glow mixin: a living creature the local player's thermal sight shows. */
    public static boolean thermalLit(Entity entity) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || entity == player || entity == player.getVehicle() || !(entity instanceof LivingEntity) || !entity.isAlive()
                || !WeaponModding.has(player.getMainHandItem(), WeaponModType.THERMAL_SIGHT) || !aiming(player) || !Weapons.mayUseHeld(player)) {
            return false;
        }
        ProtectionClass protection = ProtectionClass.of(entity);
        if (protection != ProtectionClass.LIVING && protection != ProtectionClass.ARMORED_LIVING) {
            return false;
        }
        double range = WeaponModding.value(WeaponModType.THERMAL_SIGHT, WeaponModType.Effect.HIGHLIGHT_RANGE);
        return entity.distanceToSqr(player) <= range * range;
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            return;
        }
        Vec3 camera = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        VertexConsumer lines = null;
        PoseStack pose = event.getPoseStack();
        int drawn = 0;
        float partialTick = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        for (Player holder : minecraft.level.players()) {
            if (drawn >= MAX_LASERS || holder.distanceToSqr(camera) > LASER_VIEWERS * LASER_VIEWERS || holder.isSpectator()
                    || !WeaponModding.has(holder.getMainHandItem(), WeaponModType.LASER_SIGHT)) {
                continue;
            }
            if (lines == null) {
                lines = buffers.getBuffer(RenderType.lines());
            }
            laser(pose, lines, camera, holder, partialTick);
            drawn++;
        }
        if (lines != null) {
            buffers.endBatch(RenderType.lines());
        }
    }

    /** The beam of one holder: from the muzzle along the look up to the first block or creature, and a cross where it ends. */
    private static void laser(PoseStack pose, VertexConsumer lines, Vec3 camera, Player holder, float partialTick) {
        Vec3 eye = holder.getEyePosition(partialTick);
        Vec3 look = holder.getViewVector(partialTick);
        double reach = WeaponModding.value(WeaponModType.LASER_SIGHT, WeaponModType.Effect.REACH);
        Vec3 far = eye.add(look.scale(reach));
        BlockHitResult block = holder.level().clip(new ClipContext(eye, far, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, holder));
        Vec3 end = block.getType() == HitResult.Type.MISS ? far : block.getLocation();
        EntityHitResult hit = ProjectileUtil.getEntityHitResult(holder.level(), holder, eye, end, new AABB(eye, end).inflate(1.0),
                target -> target.isPickable() && !target.isSpectator() && target != holder.getVehicle(), 0.0f);
        boolean onSomething = block.getType() != HitResult.Type.MISS;
        if (hit != null) {
            end = Weapons.entryPoint(hit.getEntity(), eye, end);
            onSomething = true;
        }
        // from the muzzle the weapon's drawing found this frame or just before; else from below the eyes
        Vec3 muzzle = WeaponView.of(holder, holder.getMainHandItem().getItem()).muzzle();
        Vec3 start = muzzle != null && muzzle.distanceToSqr(eye) < 9.0 ? muzzle : eye.add(look.scale(0.5)).subtract(0.0, 0.25, 0.0);
        line(pose, lines, camera, start, end);
        if (onSomething) {
            double s = 0.06;
            line(pose, lines, camera, end.add(-s, 0, 0), end.add(s, 0, 0));
            line(pose, lines, camera, end.add(0, -s, 0), end.add(0, s, 0));
            line(pose, lines, camera, end.add(0, 0, -s), end.add(0, 0, s));
        }
    }

    private static void line(PoseStack pose, VertexConsumer lines, Vec3 camera, Vec3 from, Vec3 to) {
        Matrix4f matrix = pose.last().pose();
        Vec3 direction = to.subtract(from);
        double length = direction.length();
        if (length < 1.0E-4) {
            return;
        }
        float nx = (float) (direction.x / length), ny = (float) (direction.y / length), nz = (float) (direction.z / length);
        lines.addVertex(matrix, (float) (from.x - camera.x), (float) (from.y - camera.y), (float) (from.z - camera.z))
                .setColor(1.0f, 0.12f, 0.08f, 0.9f).setNormal(pose.last(), nx, ny, nz);
        lines.addVertex(matrix, (float) (to.x - camera.x), (float) (to.y - camera.y), (float) (to.z - camera.z))
                .setColor(1.0f, 0.12f, 0.08f, 0.9f).setNormal(pose.last(), nx, ny, nz);
    }
}
