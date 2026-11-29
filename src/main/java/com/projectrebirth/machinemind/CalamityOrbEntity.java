package com.projectrebirth.machinemind;

import com.projectrebirth.core.ModParticles;
import com.projectrebirth.hostile.Gunnery;
import com.projectrebirth.hostile.RemainsEntity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * 2026-11-29, owner's change: the shot of the Calamity's main cannon is a ball of red energy you can see fly. It goes straight
 * from the muzzle along the aimed line and bursts on the first block or living thing in its way (not on the node's machines),
 * hurting what it hit and blowing up round it. It is not saved: a ball in flight when the world closes is simply gone.
 */
public class CalamityOrbEntity extends Entity {
    private UUID owner;
    private Vec3 direction = new Vec3(0, 0, 1);
    private double speed = 1.4;
    private double reach = 48;
    private float damage;
    private boolean breaks;
    private boolean ignites;
    private double travelled;

    public CalamityOrbEntity(EntityType<? extends CalamityOrbEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    public CalamityOrbEntity(Level level, LivingEntity owner, Vec3 start, Vec3 direction, double speed, double reach,
                             float damage, boolean breaks, boolean ignites) {
        this(MindRegistry.CALAMITY_ORB.get(), level);
        this.owner = owner.getUUID();
        this.direction = direction.normalize();
        this.speed = speed;
        this.reach = reach;
        this.damage = damage;
        this.breaks = breaks;
        this.ignites = ignites;
        setPos(start);
        setDeltaMovement(this.direction.scale(speed));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            // a trail of red sparks that falls behind it
            Vec3 motion = new Vec3(getX() - xo, getY() - yo, getZ() - zo);
            for (int i = 0; i < 3; i++) {
                double back = random.nextDouble();
                level().addParticle(ModParticles.CHARGE_MOTE.get(), getX() - motion.x * back, getY() + 0.3 - motion.y * back, getZ() - motion.z * back,
                        random.nextGaussian() * 0.03, random.nextGaussian() * 0.03, random.nextGaussian() * 0.03);
            }
            return;
        }
        Vec3 from = position();
        Vec3 to = from.add(direction.scale(speed));
        setDeltaMovement(to.subtract(from));
        HitResult block = level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (block.getType() != HitResult.Type.MISS) to = block.getLocation();
        var hit = ProjectileUtil.getEntityHitResult(level(), this, from, to, getBoundingBox().expandTowards(to.subtract(from)).inflate(1.0),
                this::mayHit, 0.3f);
        if (hit != null) {
            if (hit.getEntity() instanceof LivingEntity victim) victim.hurt(damageSources().mobProjectile(this, shooter()), damage);
            burst(hit.getLocation());
            return;
        }
        if (block.getType() != HitResult.Type.MISS) {
            burst(to);
            return;
        }
        setPos(to);
        travelled += speed;
        if (travelled >= reach) burst(to);
    }

    private boolean mayHit(Entity entity) {
        return entity instanceof LivingEntity living && living.isAlive() && !living.isSpectator() && !(living instanceof MindUnit)
                && !RemainsEntity.isWreck(living) && !living.getUUID().equals(owner)
                && (!(living instanceof net.minecraft.world.entity.player.Player) || Gunnery.fair(living));
    }

    @javax.annotation.Nullable
    private LivingEntity shooter() {
        return owner != null && level() instanceof ServerLevel server && server.getEntity(owner) instanceof LivingEntity living ? living : null;
    }

    private void burst(Vec3 at) {
        discard();
        if (!(level() instanceof ServerLevel server)) return;
        server.sendParticles(ModParticles.CANNON_BLAST.get(), at.x, at.y, at.z, 0, 0, 0, 0, 1.0);
        server.sendParticles(ModParticles.CHARGE_MOTE.get(), at.x, at.y, at.z, 28, 0.3, 0.3, 0.3, 0.35);
        server.explode(shooter(), at.x, at.y, at.z, 3.5f, ignites, breaks ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
    }

    /** Where it flies (for the game tests). */
    public Vec3 direction() {
        return direction;
    }

    @Override
    public boolean isOnFire() {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return distance < 128 * 128;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
