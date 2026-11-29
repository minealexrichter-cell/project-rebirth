package com.projectrebirth.weapons;

import java.util.List;

import com.projectrebirth.powerarmor.PowerArmorEntity;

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
 * block C. Looks like its rounds (the item it carries).
 */
public class WeaponProjectile extends ThrowableItemProjectile {
    private static final EntityDataAccessor<Float> GRAVITY = SynchedEntityData.defineId(WeaponProjectile.class, EntityDataSerializers.FLOAT);

    private float damage;
    private float blastRadius;
    private int life = 100;
    private String weapon = "";
    private AmmoKind kind = AmmoKind.STANDARD;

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

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            level().addParticle(ParticleTypes.SMOKE, getX(), getY(), getZ(), 0.0, 0.0, 0.0);
            return;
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
     * The burst at the end of the flight: full damage at the middle, nothing at the edge, only behind no wall. The target hit
     * directly has already had its share.
     */
    private void burst(Vec3 at, Entity alreadyHit) {
        if (blastRadius > 0.0f && level() instanceof ServerLevel level) {
            DamageSource source = level.damageSources().source(WeaponRegistry.BLAST, this, getOwner());
            List<Entity> around = level.getEntities(this, new AABB(at, at).inflate(blastRadius), target -> target != alreadyHit && canHitEntity(target)
                    && target.isPickable());
            for (Entity target : around) {
                Vec3 middle = target.getBoundingBox().getCenter();
                double distance = Math.max(0.0, middle.distanceTo(at) - target.getBbWidth() / 2.0);
                if (distance > blastRadius || level.clip(new ClipContext(at, middle, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this))
                        .getType() == HitResult.Type.BLOCK) {
                    continue;
                }
                hurt(target, (float) (damage * (1.0 - distance / blastRadius)), source);
            }
            level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y, at.z, 1, 0.0, 0.0, 0.0, 0.0);
        }
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putFloat("Damage", damage);
        tag.putFloat("BlastRadius", blastRadius);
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
        entityData.set(GRAVITY, tag.getFloat("Gravity"));
        life = tag.contains("Life") ? tag.getInt("Life") : 100;
        weapon = tag.getString("Weapon");
        AmmoKind saved = AmmoKind.CODEC.byName(tag.getString("Kind"));
        kind = saved == null ? AmmoKind.STANDARD : saved;
    }
}
