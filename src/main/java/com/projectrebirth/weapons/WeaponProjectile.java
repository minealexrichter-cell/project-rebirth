package com.projectrebirth.weapons;

import java.util.List;

import com.projectrebirth.powerarmor.PowerArmorEntity;

import org.jetbrains.annotations.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A grenade, rocket or energy ball (1.10.0, block A): the shared projectile of the weapons that fire with the PROJECTILE
 * method. It flies and falls by the numbers of its weapon, hits what it meets and, with a blast radius, hurts everything
 * around less and less up to the edge. It never hits its shooter or the shooter's armor. Blocks are not broken here; that is
 * block C. Looks like its rounds (the item it carries); a rocket is drawn as the rocket of the mech.
 */
public class WeaponProjectile extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Float> GRAVITY = SynchedEntityData.defineId(WeaponProjectile.class, EntityDataSerializers.FLOAT);

    /** For the load measurement (ArsenalBenchGameTests): how many bursts there were and how long they took, server thread only. */
    public static long bursts;
    public static long burstNanos;

    private float damage;
    private float blastRadius;
    private int life = 100;
    private String weapon = "";
    private AmmoKind kind = AmmoKind.STANDARD;
    /** 1.10.0, block C: power of the burst against blocks (as TNT's 4); 0 breaks nothing. */
    private float blockPower;
    /** 1.10.0, block C: the target a locked-on rocket follows, and how many degrees a tick it turns; not saved. */
    private Entity homingTarget;
    private float homingDegrees;

    public WeaponProjectile(EntityType<? extends WeaponProjectile> type, Level level) {
        super(type, level);
    }

    /** A projectile leaving the muzzle; {@link #shootFromRotation} or {@link #shoot} gives it its speed. */
    public static WeaponProjectile fired(Entity shooter, Vec3 from, String weapon, AmmoKind kind, Item looks, float damage, float blastRadius,
                                         float gravity, int life) {
        WeaponProjectile projectile = new WeaponProjectile(WeaponRegistry.PROJECTILE.get(), shooter.level());
        projectile.setOwner(shooter);
        projectile.setPos(from);
        projectile.setItem(new net.minecraft.world.item.ItemStack(looks));
        projectile.weapon = weapon;
        projectile.kind = kind;
        projectile.damage = damage;
        projectile.blastRadius = blastRadius;
        projectile.life = Math.max(1, life);
        projectile.entityData.set(GRAVITY, gravity);
        return projectile;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(GRAVITY, 0.05f);
    }

    @Override
    protected double getDefaultGravity() {
        return entityData.get(GRAVITY);
    }

    @Override
    protected Item getDefaultItem() {
        return Items.FIRE_CHARGE;
    }

    public float damage() {
        return damage;
    }

    public float blastRadius() {
        return blastRadius;
    }

    public void setBlockPower(float blockPower) {
        this.blockPower = blockPower;
    }

    /** A locked-on projectile follows this target, turning at most this many degrees a tick. */
    public void setHomingTarget(Entity target, float degreesPerTick) {
        this.homingTarget = target;
        this.homingDegrees = degreesPerTick;
    }

    @Nullable
    public Entity homingTarget() {
        return homingTarget;
    }

    /** Turns the flight towards the target, keeping the speed. */
    private void steer() {
        if (homingTarget == null || !homingTarget.isAlive() || homingTarget.level() != level()) {
            homingTarget = null;
            return;
        }
        Vec3 velocity = getDeltaMovement();
        double speed = velocity.length();
        Vec3 wanted = homingTarget.getBoundingBox().getCenter().subtract(position());
        if (speed < 1.0E-4 || wanted.lengthSqr() < 1.0E-4) {
            return;
        }
        Vec3 from = velocity.scale(1.0 / speed);
        Vec3 to = wanted.normalize();
        double angle = Math.toDegrees(Math.acos(net.minecraft.util.Mth.clamp(from.dot(to), -1.0, 1.0)));
        double part = angle <= homingDegrees ? 1.0 : homingDegrees / angle;
        Vec3 turned = from.add(to.subtract(from).scale(part)).normalize();
        setDeltaMovement(turned.scale(speed));
        hasImpulse = true;
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
            return;
        }
        if (!isRemoved()) {
            steer();
        }
        if (!isRemoved() && --life <= 0) {
            burst(position(), null);
        }
    }

    /** Not the shooter, not their armor and not a pilot (a pilot is reached through their armor). */
    @Override
    protected boolean canHitEntity(Entity target) {
        Entity owner = getOwner();
        if (owner != null && (target == owner || target == owner.getVehicle())) {
            return false;
        }
        return !(target.getVehicle() instanceof PowerArmorEntity) && super.canHitEntity(target);
    }

    @Override
    protected void onHit(HitResult result) {
        super.onHit(result);
        if (level().isClientSide || isRemoved()) {
            return;
        }
        Entity direct = result instanceof EntityHitResult hit ? hit.getEntity() : null;
        if (direct != null) {
            hurt(direct, damage, level().damageSources().source(WeaponRegistry.BULLET, this, getOwner()));
        } else if (result.getType() == HitResult.Type.BLOCK) {
            com.projectrebirth.machinemind.MindDamage.hit(level(), ((net.minecraft.world.phys.BlockHitResult) result).getBlockPos(), damage);
        }
        burst(result.getLocation(), direct);
    }

    private void hurt(Entity target, float amount, DamageSource source) {
        float dealt = amount * Weapons.versus(weapon, kind, target);
        if (dealt <= 0.0f) {
            return;
        }
        target.invulnerableTime = 0;
        if (target.hurt(source, dealt)) {
            Weapons.applyKind(target, kind);
        }
        target.invulnerableTime = 0;
    }

    /**
     * What a burst reaches: not the shooter himself (he is inside his armor), but his armor does take its share (1.10.0,
     * block C: a burst too close hurts the pilot's own armor), and no other pilot directly (they are reached through theirs).
     */
    private boolean reachedByBurst(Entity target) {
        return target != getOwner() && !(target.getVehicle() instanceof PowerArmorEntity) && target.isPickable() && !target.isSpectator()
                && target.isAlive();
    }

    /**
     * The burst at the end of the flight: full damage at the middle, nothing at the edge, only behind no wall. The target hit
     * directly has already had its share. Then what its kind does to the place: a fragmentation grenade or a rocket breaks
     * blocks, an incendiary one sets fires, an EMP one only sparks (WeaponWreck has the rules for blocks).
     */
    private void burst(Vec3 at, Entity alreadyHit) {
        long started = System.nanoTime();
        bursts++;
        if (blastRadius > 0.0f && level() instanceof ServerLevel level) {
            DamageSource source = level.damageSources().source(WeaponRegistry.BLAST, this, getOwner());
            List<Entity> around = level.getEntities(this, new AABB(at, at).inflate(blastRadius), target -> target != alreadyHit && reachedByBurst(target));
            for (Entity target : around) {
                Vec3 middle = target.getBoundingBox().getCenter();
                double distance = Math.max(0.0, middle.distanceTo(at) - target.getBbWidth() / 2.0);
                if (distance > blastRadius || level.clip(new ClipContext(at, middle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                        .getType() == HitResult.Type.BLOCK) {
                    continue;
                }
                hurt(target, (float) (damage * (1.0 - distance / blastRadius)), source);
            }
            java.util.UUID shooter = getOwner() == null ? null : getOwner().getUUID();
            switch (kind) {
                case INCENDIARY -> {
                    WeaponWreck.burst(this, shooter, at, 0.0f);
                    WeaponWreck.ignite(level, shooter, net.minecraft.core.BlockPos.containing(at), Math.max(1, Math.round(blastRadius * 0.6f)), 0.35f, random);
                    level.sendParticles(ParticleTypes.FLAME, at.x, at.y, at.z, 40, blastRadius * 0.4, 0.4, blastRadius * 0.4, 0.05);
                }
                case EMP -> {
                    level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y, at.z, 60, blastRadius * 0.4, 0.6, blastRadius * 0.4, 0.2);
                    level.playSound(null, at.x, at.y, at.z, net.minecraft.sounds.SoundEvents.LIGHTNING_BOLT_IMPACT, net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 1.6f);
                }
                default -> WeaponWreck.burst(this, shooter, at, blockPower);
            }
        }
        burstNanos += System.nanoTime() - started;
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", damage);
        tag.putFloat("BlastRadius", blastRadius);
        tag.putFloat("BlockPower", blockPower);
        tag.putFloat("Gravity", entityData.get(GRAVITY));
        tag.putInt("Life", life);
        tag.putString("Weapon", weapon);
        tag.putString("Kind", kind.getSerializedName());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        damage = tag.getFloat("Damage");
        blastRadius = tag.getFloat("BlastRadius");
        blockPower = tag.getFloat("BlockPower");
        entityData.set(GRAVITY, tag.getFloat("Gravity"));
        life = tag.contains("Life") ? tag.getInt("Life") : 100;
        weapon = tag.getString("Weapon");
        AmmoKind saved = AmmoKind.CODEC.byName(tag.getString("Kind"));
        kind = saved == null ? AmmoKind.STANDARD : saved;
    }
}
