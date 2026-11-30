package com.projectrebirth.weapons;

import java.util.Optional;
import java.util.UUID;

import org.jetbrains.annotations.Nullable;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.factions.Faction;
import com.projectrebirth.factions.FactionData;
import com.projectrebirth.factions.FactionService;

import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 1.10.0, block E: the wall of a field shield projector. A thin translucent plane standing across one of the four
 * directions, so wide and so high (3 × 2, from an armor 5 × 3, config), for a while (10 s). Bullets, arrows, projectiles and
 * spit of anyone but its owner, faction mates and allies hit it and wear it down; the wall goes out early when its strength is
 * spent. Creatures and players that are not friends are pushed back out of it; friends pass. Saved with the world, so it does
 * not vanish on a reload before its time.
 */
public class ShieldWallEntity extends Entity {
    private static final EntityDataAccessor<Float> WIDTH = SynchedEntityData.defineId(ShieldWallEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> HEIGHT = SynchedEntityData.defineId(ShieldWallEntity.class, EntityDataSerializers.FLOAT);
    /** Whether the wall runs along X (it faces north or south) rather than along Z. */
    private static final EntityDataAccessor<Boolean> ALONG_X = SynchedEntityData.defineId(ShieldWallEntity.class, EntityDataSerializers.BOOLEAN);
    /** Strength left, 0..1, for the cracks. */
    private static final EntityDataAccessor<Float> STRENGTH = SynchedEntityData.defineId(ShieldWallEntity.class, EntityDataSerializers.FLOAT);
    /** Game time of the last hit, for the flicker. */
    private static final EntityDataAccessor<Long> LAST_HIT = SynchedEntityData.defineId(ShieldWallEntity.class, EntityDataSerializers.LONG);
    private static final float THICKNESS = 0.25f;

    @Nullable
    private UUID owner;
    private int life;
    private float durability;
    private float maxDurability = 1.0f;

    public ShieldWallEntity(EntityType<? extends ShieldWallEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
    }

    /** A new wall in front of the one who set it up, facing the way they look (to the nearest of the four directions). */
    public static ShieldWallEntity raise(Entity owner, float width, float height, int life, float durability) {
        ShieldWallEntity wall = new ShieldWallEntity(WeaponRegistry.SHIELD_WALL.get(), owner.level());
        Direction facing = owner.getDirection();
        Vec3 at = owner.position().add(facing.getStepX() * 2.0, 0.0, facing.getStepZ() * 2.0);
        wall.owner = owner.getUUID();
        wall.life = life;
        wall.durability = durability;
        wall.maxDurability = durability;
        wall.entityData.set(WIDTH, width);
        wall.entityData.set(HEIGHT, height);
        wall.entityData.set(ALONG_X, facing.getAxis() == Direction.Axis.Z);
        wall.entityData.set(STRENGTH, 1.0f);
        wall.setPos(at.x, Math.floor(owner.getY() + 0.01), at.z);
        return wall;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(WIDTH, 3.0f);
        builder.define(HEIGHT, 2.0f);
        builder.define(ALONG_X, true);
        builder.define(STRENGTH, 1.0f);
        builder.define(LAST_HIT, -100L);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (key == WIDTH || key == HEIGHT || key == ALONG_X) {
            setBoundingBox(makeBoundingBox());
        }
    }

    @Override
    protected AABB makeBoundingBox() {
        // the first box is made by the constructor of Entity, before the data of this wall exists
        if (entityData == null) {
            return super.makeBoundingBox();
        }
        double half = entityData.get(WIDTH) / 2.0;
        double thick = THICKNESS / 2.0;
        double h = entityData.get(HEIGHT);
        return alongX() ? new AABB(getX() - half, getY(), getZ() - thick, getX() + half, getY() + h, getZ() + thick)
                : new AABB(getX() - thick, getY(), getZ() - half, getX() + thick, getY() + h, getZ() + half);
    }

    public float wallWidth() {
        return entityData.get(WIDTH);
    }

    public float wallHeight() {
        return entityData.get(HEIGHT);
    }

    public boolean alongX() {
        return entityData.get(ALONG_X);
    }

    public float strength() {
        return entityData.get(STRENGTH);
    }

    public long lastHit() {
        return entityData.get(LAST_HIT);
    }

    @Nullable
    public UUID owner() {
        return owner;
    }

    /** Whether this entity (or what fired it) belongs to the owner, a faction mate or an ally: friends pass the wall. */
    public boolean isFriend(@Nullable Entity entity) {
        if (entity == null || owner == null || getServer() == null) {
            return false;
        }
        if (entity instanceof Projectile projectile) {
            return isFriend(projectile.getOwner());
        }
        UUID other = FactionService.ownerOf(entity);
        if (other == null) {
            return false;
        }
        if (other.equals(owner)) {
            return true;
        }
        FactionData data = FactionData.get(getServer());
        Optional<Faction> own = data.of(owner);
        Optional<Faction> theirs = data.of(other);
        return own.isPresent() && theirs.isPresent() && (own.get() == theirs.get() || own.get().allies().contains(theirs.get().id()));
    }

    /** Whether a shot of this shooter stops at the wall. */
    public boolean stops(@Nullable Entity shooter) {
        return isAlive() && !isFriend(shooter);
    }

    @Override
    public boolean isPickable() {
        return isAlive();
    }

    @Override
    public boolean canBeHitByProjectile() {
        return isAlive();
    }

    @Override
    public boolean isAttackable() {
        return true;
    }

    /** Whatever is not a friend's wears the wall down: the damage of a shot, an arrow, a blow. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || isRemoved()) {
            return false;
        }
        Entity cause = source.getEntity() != null ? source.getEntity() : source.getDirectEntity();
        if (isFriend(cause) || isFriend(source.getDirectEntity())) {
            return false;
        }
        absorb(Math.max(1.0f, amount));
        return true;
    }

    /** Takes so much of the wall's strength; it goes out when none is left. */
    public void absorb(float amount) {
        durability -= amount;
        entityData.set(STRENGTH, Math.max(0.0f, durability / maxDurability));
        entityData.set(LAST_HIT, level().getGameTime());
        level().playSound(null, getX(), getY() + 1.0, getZ(), WeaponRegistry.SHIELD_HIT.get(), SoundSource.PLAYERS, 0.8f,
                0.9f + random.nextFloat() * 0.2f);
        if (durability <= 0.0f) {
            goOut();
        }
    }

    private void goOut() {
        if (level() instanceof ServerLevel server) {
            AABB box = getBoundingBox();
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK, box.getCenter().x, box.getCenter().y, box.getCenter().z, 30,
                    box.getXsize() / 3.0, box.getYsize() / 3.0, box.getZsize() / 3.0, 0.05);
            level().playSound(null, getX(), getY() + 1.0, getZ(), WeaponRegistry.SHIELD_DOWN.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        }
        discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            return;
        }
        if (--life <= 0) {
            goOut();
            return;
        }
        // an EMI storm makes the field flicker and weakens it
        if (tickCount % 20 == 0 && level() instanceof ServerLevel server
                && com.projectrebirth.environment.Emi.stationFactor(server, blockPosition()) < 1.0f) {
            absorb(maxDurability * 0.05f);
            if (isRemoved()) {
                return;
            }
        }
        if (tickCount % 40 == 1) {
            level().playSound(null, getX(), getY() + 1.0, getZ(), WeaponRegistry.SHIELD_HUM.get(), SoundSource.PLAYERS, 0.4f, 1.0f);
        }
        pushBackStrangers();
    }

    /** Creatures and players that are not friends cannot walk through: they are put back on the side they came from. */
    private void pushBackStrangers() {
        AABB box = getBoundingBox();
        for (Entity entity : level().getEntities(this, box.inflate(0.3), e -> e instanceof LivingEntity && e.isAlive() && !e.isSpectator())) {
            if (isFriend(entity) || entity.getVehicle() != null) {
                continue;
            }
            double side = alongX() ? entity.getZ() - getZ() : entity.getX() - getX();
            double sign = side >= 0.0 ? 1.0 : -1.0;
            double reach = THICKNESS / 2.0 + entity.getBbWidth() / 2.0 + 0.05;
            Vec3 motion = entity.getDeltaMovement();
            if (alongX()) {
                entity.setPos(entity.getX(), entity.getY(), getZ() + sign * reach);
                entity.setDeltaMovement(motion.x, motion.y, sign * Math.max(0.15, Math.abs(motion.z)));
            } else {
                entity.setPos(getX() + sign * reach, entity.getY(), entity.getZ());
                entity.setDeltaMovement(sign * Math.max(0.15, Math.abs(motion.x)), motion.y, motion.z);
            }
            entity.hurtMarked = true;
        }
    }

    @Override
    public boolean shouldBeSaved() {
        return true;
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        life = tag.getInt("Life");
        durability = tag.getFloat("Durability");
        maxDurability = Math.max(1.0f, tag.getFloat("MaxDurability"));
        entityData.set(WIDTH, tag.getFloat("Width"));
        entityData.set(HEIGHT, tag.getFloat("Height"));
        entityData.set(ALONG_X, tag.getBoolean("AlongX"));
        entityData.set(STRENGTH, Math.max(0.0f, durability / maxDurability));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putInt("Life", life);
        tag.putFloat("Durability", durability);
        tag.putFloat("MaxDurability", maxDurability);
        tag.putFloat("Width", wallWidth());
        tag.putFloat("Height", wallHeight());
        tag.putBoolean("AlongX", alongX());
    }

    /** For tests: the strength left in points. */
    public float durability() {
        return durability;
    }

    /** The config numbers of a wall raised by this entity: wider and higher from power armor. */
    public static float[] size(Entity owner) {
        boolean armor = owner.getVehicle() instanceof com.projectrebirth.powerarmor.PowerArmorEntity;
        return new float[] {
                (armor ? RebirthConfig.SHIELD_ARMOR_WIDTH : RebirthConfig.SHIELD_WIDTH).get().floatValue(),
                (armor ? RebirthConfig.SHIELD_ARMOR_HEIGHT : RebirthConfig.SHIELD_HEIGHT).get().floatValue()};
    }
}
