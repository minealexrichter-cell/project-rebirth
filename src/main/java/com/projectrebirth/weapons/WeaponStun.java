package com.projectrebirth.weapons;

import java.util.function.Supplier;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.powerarmor.PowerArmorEntity;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * 1.10.0, block B: a short stun of a creature or machine hit by EMP rounds or a heavy blow. A stunned mob stands still and
 * does nothing (its tick is skipped: no aiming, no shots, no steps) and sparks. Machines are immune to potions, so this is
 * not an effect but a mark of its own, not saved: after a restart nobody is stunned. After a stun a mob cannot be stunned again
 * for a while (config), so that a machine gun with EMP rounds does not hold it forever. Power armor is never stunned (its
 * pilot is a player); a player is slowed instead.
 */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID)
public final class WeaponStun {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS = DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProjectRebirth.MOD_ID);

    /** Game time up to which the mob is stunned, and up to which it cannot be stunned again. */
    private static final Supplier<AttachmentType<long[]>> STUN = ATTACHMENTS.register("weapon_stun", () -> AttachmentType.builder(() -> new long[2]).build());

    private WeaponStun() {
    }

    static void register(IEventBus modEventBus) {
        ATTACHMENTS.register(modEventBus);
    }

    /** @return whether the target is stunned now */
    public static boolean stun(Entity target, int ticks, boolean sparks) {
        if (ticks <= 0 || target.level().isClientSide || target instanceof PowerArmorEntity || !target.isAlive()) {
            return false;
        }
        if (target instanceof Player player) {
            player.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, ticks, 3, false, true));
            return true;
        }
        if (!(target instanceof Mob)) {
            return false;
        }
        long now = target.level().getGameTime();
        long[] stun = target.getData(STUN);
        if (now < stun[1]) {
            return false;
        }
        stun[0] = now + ticks;
        stun[1] = stun[0] + RebirthConfig.WEAPON_STUN_IMMUNITY_TICKS.get();
        target.setData(STUN, stun);
        if (sparks && target.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, target.getX(), target.getY(0.6), target.getZ(), 12, 0.3, 0.4, 0.3, 0.05);
        }
        return true;
    }

    public static boolean isStunned(Entity target) {
        return target.hasData(STUN) && target.level().getGameTime() < target.getData(STUN)[0];
    }

    @SubscribeEvent
    static void onTick(EntityTickEvent.Pre event) {
        Entity entity = event.getEntity();
        if (entity.level().isClientSide || !(entity instanceof Mob mob) || !isStunned(mob)) {
            return;
        }
        mob.setTarget(null);
        mob.getNavigation().stop();
        if (mob.tickCount % 5 == 0 && mob.level() instanceof ServerLevel level) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, mob.getX(), mob.getY(0.6), mob.getZ(), 2, 0.25, 0.3, 0.25, 0.02);
        }
        // the whole tick is skipped: no aim, no shot, no step; the invulnerability after a hit still runs out
        if (mob.invulnerableTime > 0) {
            mob.invulnerableTime--;
        }
        if (mob instanceof LivingEntity living && living.hurtTime > 0) {
            living.hurtTime--;
        }
        event.setCanceled(true);
    }
}
