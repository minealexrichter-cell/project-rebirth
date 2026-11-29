package com.projectrebirth.hostile;

import com.projectrebirth.core.ModParticles;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/**
 * 2026-11-29, owner's change: what a heavy gun looks like when it charges, fires or launches a rocket, so it is plain
 * where the shot comes from. Server side; the particles are the mod's own (core/ModParticles).
 */
public final class GunEffects {
    private GunEffects() {
    }

    /** Sparks drawn into the muzzle from round it; more of them, from closer, as the charge nears its end (0..1). */
    public static void charge(ServerLevel level, Vec3 muzzle, float progress) {
        RandomSource random = level.random;
        int count = 2 + Math.round(progress * 4);
        for (int i = 0; i < count; i++) {
            Vec3 offset = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize()
                    .scale(1.0 + random.nextDouble() * (2.2 - progress));
            Vec3 from = muzzle.add(offset);
            Vec3 speed = offset.scale(-1.0 / 11);
            level.sendParticles(ModParticles.CHARGE_MOTE.get(), from.x, from.y, from.z, 0, speed.x, speed.y, speed.z, 1.0);
        }
    }

    /** A heavy shot: a blast at the muzzle, fire thrown forward along the barrel, a ring of smoke. */
    public static void heavyShot(ServerLevel level, Vec3 muzzle, Vec3 direction) {
        RandomSource random = level.random;
        Vec3 ahead = direction.normalize();
        level.sendParticles(ModParticles.CANNON_BLAST.get(), muzzle.x, muzzle.y, muzzle.z, 0, 0, 0, 0, 1.0);
        Vec3 front = muzzle.add(ahead.scale(0.7));
        level.sendParticles(ModParticles.CANNON_BLAST.get(), front.x, front.y, front.z, 0, ahead.x * 0.05, ahead.y * 0.05, ahead.z * 0.05, 1.0);
        for (int i = 0; i < 10; i++) {
            Vec3 jet = ahead.scale(0.35 + random.nextDouble() * 0.45).add(spread(random, 0.08));
            level.sendParticles(ModParticles.LAUNCH_FLAME.get(), muzzle.x, muzzle.y, muzzle.z, 0, jet.x, jet.y, jet.z, 1.0);
        }
        for (int i = 0; i < 7; i++) {
            Vec3 puff = spread(random, 0.12).add(ahead.scale(0.08 + random.nextDouble() * 0.1));
            level.sendParticles(ModParticles.HEAVY_SMOKE.get(), muzzle.x, muzzle.y, muzzle.z, 0, puff.x, puff.y, puff.z, 1.0);
        }
    }

    /** A rocket leaves its pod: flame bursts out behind it, smoke rolls round the launcher. */
    public static void launch(ServerLevel level, Vec3 at, Vec3 direction) {
        RandomSource random = level.random;
        Vec3 back = direction.lengthSqr() < 1.0e-6 ? new Vec3(0, -1, 0) : direction.normalize().scale(-1);
        level.sendParticles(ModParticles.CANNON_BLAST.get(), at.x, at.y, at.z, 0, 0, 0, 0, 1.0);
        for (int i = 0; i < 8; i++) {
            Vec3 jet = back.scale(0.25 + random.nextDouble() * 0.3).add(spread(random, 0.07));
            level.sendParticles(ModParticles.LAUNCH_FLAME.get(), at.x, at.y, at.z, 0, jet.x, jet.y, jet.z, 1.0);
        }
        for (int i = 0; i < 4; i++) {
            Vec3 puff = back.scale(0.06 + random.nextDouble() * 0.08).add(spread(random, 0.08));
            level.sendParticles(ModParticles.HEAVY_SMOKE.get(), at.x, at.y, at.z, 0, puff.x, puff.y, puff.z, 1.0);
        }
    }

    private static Vec3 spread(RandomSource random, double size) {
        return new Vec3(random.nextGaussian() * size, random.nextGaussian() * size, random.nextGaussian() * size);
    }
}
