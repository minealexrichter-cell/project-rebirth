package com.projectrebirth.client;

import com.projectrebirth.client.render.TracerParticle;
import com.projectrebirth.hostile.TurretShotPayload;
import com.projectrebirth.machinemind.MindRangedEntity;
import com.projectrebirth.machinemind.MindSiegeEntity;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.NeoForge;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** The client side of the hostile mechanisms (1.6.0, part B3): the flash, tracer and sparks of a turret's shot. */
public final class HostileClient {
    private static final int TRACER_COLOR = 0xFFC48A;
    private static final float TRACER_WIDTH = 0.04f;

    private static float groundShake;

    private HostileClient() {
    }

    public static void init() {
        TurretShotPayload.clientHandler = payload -> Minecraft.getInstance().execute(() -> onShot(payload));
        NeoForge.EVENT_BUS.addListener(HostileClient::updateGroundShake);
        NeoForge.EVENT_BUS.addListener(HostileClient::shakeCamera);
    }

    private static void updateGroundShake(ClientTickEvent.Post event) {
        var minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.player == null) {
            groundShake = 0;
            return;
        }
        groundShake *= 0.69f;
        if (minecraft.level.getGameTime() % 5 != 0) {
            return;
        }
        var player = minecraft.player;
        for (MindSiegeEntity mech : minecraft.level.getEntitiesOfClass(MindSiegeEntity.class, player.getBoundingBox().inflate(18),
                entity -> entity.isCalamity() && entity.isAlive() && entity.tickCount % 10 < 5)) {
            double dx = mech.getX() - mech.xo;
            double dz = mech.getZ() - mech.zo;
            if (dx * dx + dz * dz > 0.0005) {
                groundShake = Math.max(groundShake, 0.85f * (1 - (float) Math.min(18, player.distanceTo(mech)) / 18));
            }
        }
        for (var giant : minecraft.level.getEntitiesOfClass(com.projectrebirth.hostile.BehemothEntity.class,
                player.getBoundingBox().inflate(22), entity -> entity.isAlive() && entity.tickCount % 12 < 5)) {
            if (giant.getDeltaMovement().horizontalDistanceSqr() > 0.002
                    || Math.hypot(giant.getX() - giant.xo, giant.getZ() - giant.zo) > 0.03) {
                groundShake = Math.max(groundShake, 1.05f * (1 - Math.min(22, player.distanceTo(giant)) / 22));
            }
        }
    }

    private static void shakeCamera(ViewportEvent.ComputeCameraAngles event) {
        if (groundShake > 0.005f) {
            event.setPitch(event.getPitch() + groundShake);
            event.setRoll(event.getRoll() + groundShake * 0.4f);
        }
    }

    private static void onShot(TurretShotPayload shot) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientLevel level = minecraft.level;
        if (level == null) {
            return;
        }
        com.projectrebirth.client.render.MuzzleFlash.onShot(shot.shooter(), level.getGameTime());
        Vec3 from = new Vec3(shot.sx(), shot.sy(), shot.sz());
        // 1.9.0, block E: an armored wanderer shoots its weapon: the flash, kick and muzzle of the weapon in its fist
        if (level.getEntity(shot.shooter()) instanceof com.projectrebirth.wanderers.WandererEntity wanderer
                && wanderer.getMainHandItem().getItem() instanceof com.projectrebirth.weapons.WeaponItem weapon) {
            com.projectrebirth.client.render.WeaponView view = com.projectrebirth.client.render.WeaponView.of(wanderer, weapon);
            view.onShot(level.getGameTime());
            if (view.muzzle() != null) {
                from = view.muzzle();
            }
        }
        // a wandering robot: from the end of its carbine
        if (level.getEntity(shot.shooter()) instanceof com.projectrebirth.wanderers.WandererEntity robot
                && robot.kind() == com.projectrebirth.wanderers.WandererEntity.Kind.ROBOT) {
            from = robot.position().add(new Vec3(-0.41, 0.72, 0.56).yRot(-robot.yBodyRot * net.minecraft.util.Mth.DEG_TO_RAD));
        }
        Vec3 to = new Vec3(shot.ex(), shot.ey(), shot.ez());
        Vec3 dir = to.subtract(from).normalize();
        if (!(level.getEntity(shot.shooter()) instanceof MindRangedEntity)) {
            level.addParticle(ParticleTypes.SMALL_FLAME, from.x, from.y, from.z, dir.x * 0.08, dir.y * 0.08, dir.z * 0.08);
        }
        level.addParticle(ParticleTypes.SMOKE, from.x, from.y, from.z, dir.x * 0.05, dir.y * 0.05 + 0.02, dir.z * 0.05);
        minecraft.particleEngine.add(new TracerParticle(level, from, to, TRACER_WIDTH, 3, TRACER_COLOR));
        if (shot.ending() == 1) {
            for (int i = 0; i < 3; i++) {
                level.addParticle(ParticleTypes.ELECTRIC_SPARK, to.x, to.y, to.z, (level.random.nextDouble() - 0.5) * 0.3, level.random.nextDouble() * 0.2,
                        (level.random.nextDouble() - 0.5) * 0.3);
            }
            BlockPos hit = BlockPos.containing(to);
            if (!level.getBlockState(hit).isAir()) {
                level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, level.getBlockState(hit)), to.x, to.y, to.z, 0.0, 0.05, 0.0);
            }
        } else if (shot.ending() == 2) {
            level.addParticle(ParticleTypes.CRIT, to.x, to.y, to.z, 0.0, 0.1, 0.0);
        }
    }
}
