package com.projectrebirth.client.particle;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.core.ModParticles;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleProvider;
import net.minecraft.client.particle.ParticleRenderType;
import net.minecraft.client.particle.SpriteSet;
import net.minecraft.client.particle.TextureSheetParticle;
import net.minecraft.core.particles.SimpleParticleType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterParticleProvidersEvent;

/** The client side of {@link ModParticles}: how each of them moves, grows and fades. */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID, value = Dist.CLIENT, bus = EventBusSubscriber.Bus.MOD)
public final class HeavyGunParticles {
    private HeavyGunParticles() {
    }

    @SubscribeEvent
    public static void providers(RegisterParticleProvidersEvent event) {
        event.registerSpriteSet(ModParticles.CHARGE_MOTE.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Gun(level, x, y, z, dx, dy, dz, sprites, Style.MOTE));
        event.registerSpriteSet(ModParticles.CANNON_BLAST.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Gun(level, x, y, z, dx, dy, dz, sprites, Style.BLAST));
        event.registerSpriteSet(ModParticles.HEAVY_SMOKE.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Gun(level, x, y, z, dx, dy, dz, sprites, Style.SMOKE));
        event.registerSpriteSet(ModParticles.LAUNCH_FLAME.get(), sprites -> (type, level, x, y, z, dx, dy, dz) ->
                new Gun(level, x, y, z, dx, dy, dz, sprites, Style.FLAME));
    }

    enum Style {
        // lifetime, start size, end size, glows, friction, rise
        MOTE(12, 0.14f, 0.04f, true, 1.0f, 0.0f),
        BLAST(7, 0.6f, 2.4f, true, 0.6f, 0.0f),
        SMOKE(30, 0.25f, 0.7f, false, 0.9f, 0.008f),
        FLAME(10, 0.35f, 0.7f, true, 0.82f, 0.0f);

        final int life;
        final float from, to, friction, rise;
        final boolean glows;

        Style(int life, float from, float to, boolean glows, float friction, float rise) {
            this.life = life;
            this.from = from;
            this.to = to;
            this.glows = glows;
            this.friction = friction;
            this.rise = rise;
        }
    }

    static final class Gun extends TextureSheetParticle {
        private final SpriteSet sprites;
        private final Style style;

        Gun(ClientLevel level, double x, double y, double z, double dx, double dy, double dz, SpriteSet sprites, Style style) {
            super(level, x, y, z);
            this.sprites = sprites;
            this.style = style;
            // the given values are its motion (the server sends them with a count of 0)
            this.xd = dx;
            this.yd = dy;
            this.zd = dz;
            this.lifetime = style.life + random.nextInt(Math.max(1, style.life / 4));
            this.friction = style.friction;
            this.gravity = 0;
            this.hasPhysics = false;
            this.quadSize = style.from * (0.85f + random.nextFloat() * 0.3f);
            this.roll = random.nextFloat() * (float) Math.PI * 2;
            this.oRoll = roll;
            if (style == Style.SMOKE) {
                float grey = 0.55f + random.nextFloat() * 0.2f;
                setColor(grey, grey, grey);
            }
            setSpriteFromAge(sprites);
        }

        @Override
        public void tick() {
            super.tick();
            if (!removed) {
                setSpriteFromAge(sprites);
                float t = (float) age / lifetime;
                quadSize = style.from + (style.to - style.from) * t;
                alpha = style == Style.MOTE ? 1.0f : (style == Style.SMOKE ? 0.7f : 1.0f) * (1.0f - t * t);
                yd += style.rise;
                oRoll = roll;
                if (style == Style.SMOKE) roll += 0.02f;
            }
        }

        @Override
        public ParticleRenderType getRenderType() {
            return ParticleRenderType.PARTICLE_SHEET_TRANSLUCENT;
        }

        @Override
        protected int getLightColor(float partialTick) {
            return style.glows ? 0xF000F0 : super.getLightColor(partialTick);
        }
    }
}
