package com.projectrebirth.core;

import com.projectrebirth.ProjectRebirth;

import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.core.registries.Registries;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * 2026-11-29, owner's change: the mod's own particles for heavy guns (textures in textures/particle, made by
 * assets_src/particles/build_particles.js; drawn by client/particle/HeavyGunParticles).
 * charge_mote: red sparks drawn into a gun while it charges (spawned with count 0, the speed is their motion);
 * cannon_blast: the flash of a heavy shot; heavy_smoke: dark smoke after a shot or a launch;
 * launch_flame: the flame that bursts out behind a rocket as it leaves its pod.
 */
public final class ModParticles {
    private static final DeferredRegister<ParticleType<?>> PARTICLES = DeferredRegister.create(Registries.PARTICLE_TYPE, ProjectRebirth.MOD_ID);

    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CHARGE_MOTE = PARTICLES.register("charge_mote", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> CANNON_BLAST = PARTICLES.register("cannon_blast", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> HEAVY_SMOKE = PARTICLES.register("heavy_smoke", () -> new SimpleParticleType(true));
    public static final DeferredHolder<ParticleType<?>, SimpleParticleType> LAUNCH_FLAME = PARTICLES.register("launch_flame", () -> new SimpleParticleType(true));

    private ModParticles() {
    }

    public static void register(IEventBus modEventBus) {
        PARTICLES.register(modEventBus);
    }
}
