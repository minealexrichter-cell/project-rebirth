package com.projectrebirth.machinemind;

import com.projectrebirth.core.ModParticles;
import com.projectrebirth.config.WastelandConfig;
import com.projectrebirth.hostile.Gunnery;
import com.projectrebirth.hostile.MechRocketEntity;

import java.util.Arrays;
import java.util.List;

import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.util.Mth;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/** The two heavy factory frames share ordnance and use independent weapon cooldowns. */
public final class MindSiegeEntity extends MindRattlerEntity {
    private static final DustParticleOptions WARNING = new DustParticleOptions(new org.joml.Vector3f(1, 0.06f, 0.035f), 1.1f);
    private static final EntityDataAccessor<Boolean> FLYING =
            SynchedEntityData.defineId(MindSiegeEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Float> CHASSIS_YAW =
            SynchedEntityData.defineId(MindSiegeEntity.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Integer> TURN_DIRECTION =
            SynchedEntityData.defineId(MindSiegeEntity.class, EntityDataSerializers.INT);
    private static final Mount[] MOUNTS = Mount.values();
    private static final List<EntityDataAccessor<Rotations>> MOUNT_AIM = Arrays.stream(MOUNTS)
            .map(mount -> SynchedEntityData.defineId(MindSiegeEntity.class, EntityDataSerializers.ROTATIONS)).toList();
    private static final Mount[] GATLINGS = {Mount.GATLING_LEFT, Mount.GATLING_RIGHT};
    private static final Mount[] PODS = {Mount.POD_LEFT, Mount.POD_RIGHT};
    private final boolean calamity;
    private boolean headingInitialized;
    private boolean facedThisTick;
    private float turnSpeed;
    private float displayedHeading;
    private final Rotations[] previousAim = new Rotations[MOUNTS.length];
    private final Rotations[] displayedAim = new Rotations[MOUNTS.length];
    private int flightUntil;
    private int nextFlight;
    private Hop hop;
    private Vec3 groundDestination;
    private Vec3 groundPosition;
    private int nextGroundCheck;
    private boolean crossing;
    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projectrebirth.mind_calamity"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private int nextRocket;
    private int nextCannon;
    private int nextSecondary;
    private int cannonRelease;
    private Vec3 cannonDirection;
    /** Flamethrower stream (crab): the tick the igniter lit, -1 while cold; the last tick the stream was fed. */
    private int flameStart = -1;
    private int flameFed;
    private int flameCooldown;
    private static final int FLAME_IGNITE = 10;
    private static final int FLAME_BURST = 50;
    private static final int FLAME_REST = 30;

    /** Pivot and muzzle offset in exported model pixels, with -Z forward. */
    public enum Mount {
        CANNON("main_cannon", 0, 102, -35, 103, 35, -58, 45),
        GATLING_LEFT("gatling_left", -58, 78, -22, 70, 52, -64, 50),
        GATLING_RIGHT("gatling_right", 58, 78, -22, 70, 52, -64, 50),
        POD_LEFT("rocket_aim_left", -44, 138, 4, 18, 48, 0, 68),
        POD_RIGHT("rocket_aim_right", 44, 138, 4, 18, 48, 0, 68);

        public final String bone;
        private final double x, y, z, barrel;
        private final float yawLimit, minPitch, maxPitch;

        Mount(String bone, double x, double y, double z, double barrel, float yawLimit, float minPitch, float maxPitch) {
            this.bone = bone;
            this.x = x / 16;
            this.y = y / 16;
            this.z = z / 16;
            this.barrel = barrel / 16;
            this.yawLimit = yawLimit;
            this.minPitch = minPitch;
            this.maxPitch = maxPitch;
        }

        private EntityDataAccessor<Rotations> aim() {
            return MOUNT_AIM.get(ordinal());
        }
    }

    public MindSiegeEntity(EntityType<? extends Monster> type, Level level, boolean calamity) {
        super(type, level);
        this.calamity = calamity;
        xpReward = calamity ? 40 : 18;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(FLYING, false);
        builder.define(CHASSIS_YAW, Float.NaN);
        builder.define(TURN_DIRECTION, 0);
        for (Mount mount : MOUNTS) builder.define(mount.aim(), new Rotations(0, 0, 0));
    }

    @Override
    protected boolean hovering() {
        return entityData.get(FLYING);
    }

    private record Hop(Vec3 exit, double clearanceY) {}

    private boolean tryHop(Vec3 destination) {
        if (hop != null) return true;
        if (!onGround() || tickCount < nextFlight) return false;
        if (groundDestination == null || groundDestination.distanceToSqr(destination) > 36) {
            groundDestination = destination;
            groundPosition = position();
            nextGroundCheck = tickCount + 24;
            return false;
        }
        if (tickCount < nextGroundCheck) return false;
        nextGroundCheck = tickCount + 20;
        // 2026-11-29: stalled is no nearer to its destination (a crab wedged among the modules of its base jitters about)
        boolean stalled = groundPosition.distanceTo(destination) - position().distanceTo(destination) < 0.6;
        groundPosition = position();
        if (!stalled) return false;

        hop = planHop(destination);
        if (hop == null) return false;
        crossing = false;
        flightUntil = tickCount + 100;
        entityData.set(FLYING, true);
        setNoGravity(true);
        getNavigation().stop();
        playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.5f, 0.55f);
        return true;
    }

    private void land() {
        hop = null;
        groundDestination = null;
        entityData.set(FLYING, false);
        setNoGravity(false);
        nextFlight = tickCount + 100;
        setDeltaMovement(getDeltaMovement().multiply(0.25, 0, 0.25));
    }

    private void tickHop() {
        if (hop == null) return;
        Vec3 exit = hop.exit();
        Vec3 horizontal = exit.subtract(position()).multiply(1, 0, 1);
        if (tickCount >= flightUntil || horizontal.lengthSqr() < 0.16) {
            land();
            return;
        }
        if (getY() >= hop.clearanceY() - 0.15) crossing = true;
        Vec3 aim = crossing ? new Vec3(exit.x, hop.clearanceY() + 0.2, exit.z)
                : new Vec3(getX(), hop.clearanceY() + 0.4, getZ());
        face(horizontal);
        fallDistance = 0;
        Vec3 delta = aim.subtract(position());
        double speed = calamity ? 0.48 : 0.58;
        Vec3 velocity = getDeltaMovement().scale(0.78).add(delta.scale(0.09));
        if (velocity.lengthSqr() > speed * speed) velocity = velocity.normalize().scale(speed);
        setDeltaMovement(velocity);
        hasImpulse = true;
    }

    /** Find a clear ascent, a short crossing and somewhere solid to land. Distance and target height alone never trigger a hop. */
    private Hop planHop(Vec3 destination) {
        Vec3 delta = destination.subtract(position()).multiply(1, 0, 1);
        Vec3 forward = delta.normalize();
        int limit = Math.min((int) Math.ceil(getBbWidth()) + 10, (int) (delta.length() - getBbWidth() / 2));
        AABB body = getBoundingBox();
        int obstacle = 1;
        while (obstacle <= Math.min(5, limit) && clear(body.move(forward.scale(obstacle)))) obstacle++;
        if (obstacle > Math.min(5, limit)) return null;

        for (int height = 1; height <= (calamity ? 9 : 7); height++) {
            if (!clear(body.expandTowards(0, height, 0))) return null;
            AABB raised = body.move(0, height, 0);
            for (int distance = 1; distance <= limit; distance++) {
                Vec3 offset = forward.scale(distance);
                AABB over = raised.move(offset);
                if (!clear(over)) break;
                if (distance < obstacle + 2) continue;
                for (int landing = 0; landing <= height + 2; landing++) {
                    AABB at = over.move(0, -landing, 0);
                    if (!clear(at)) break;
                    if (!clear(at.move(0, -0.25, 0))) {
                        return new Hop(position().add(offset).add(0, height - landing, 0), getY() + height);
                    }
                }
            }
        }
        return null;
    }

    private boolean clear(AABB space) {
        return level().hasChunksAt(BlockPos.containing(space.minX, space.minY, space.minZ),
                BlockPos.containing(space.maxX, space.maxY, space.maxZ))
                && !level().getBlockCollisions(this, space).iterator().hasNext();
    }

    @Override
    protected boolean useRaidFlight(BlockPos destination) {
        return tryHop(Vec3.atBottomCenterOf(destination));
    }

    public boolean isCalamity() {
        return calamity;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        AABB bounds = super.getBoundingBoxForCulling();
        // The Crab's legs and weapons still need to render beyond its combat hitbox.
        return calamity ? bounds : bounds.inflate(2.1, 1.4, 2.1);
    }

    @Override
    protected com.projectrebirth.hostile.RemainsEntity.Kind remainsKind() {
        return calamity ? com.projectrebirth.hostile.RemainsEntity.Kind.MIND_CALAMITY
                : com.projectrebirth.hostile.RemainsEntity.Kind.MIND_SIEGE_CRAB;
    }

    @Override
    protected void applyConfig() {
        super.applyConfig();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue((calamity ? WastelandConfig.MIND_CALAMITY_HEALTH : WastelandConfig.MIND_CRAB_HEALTH).get());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(calamity ? 0.19 : 0.23);
        getAttribute(Attributes.ARMOR).setBaseValue(calamity ? 16 : 12);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
    }

    @Override
    protected double range() {
        return calamity ? 46 : 32;
    }

    @Override
    protected double shootingDistance() {
        return calamity ? 22 : 15;
    }

    @Override
    protected LivingEntity findNewTarget() {
        if (calamity) {
            return super.findNewTarget();
        }
        // The mortar can acquire a target behind a low barricade.
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range()),
                target -> target != this && fair(target) && distanceToSqr(target) <= range() * range()).stream()
                .min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private int phase() {
        float health = getHealth() / getMaxHealth();
        return health <= 0.33f ? 3 : health <= 0.66f ? 2 : 1;
    }

    @Override
    protected boolean closeCombat(LivingEntity target, double distance, boolean sees) {
        if (!(level() instanceof ServerLevel server) || distance > range() && cannonDirection == null) {
            return false;
        }
        if (!hovering() && cannonDirection == null && (distance > shootingDistance() || !sees)) {
            tryHop(target.position());
        }
        if (calamity) {
            return fightCalamity(server, target, distance, sees);
        }
        if (sees && distance <= 7) {
            if (tickCount >= flameCooldown) {
                streamFlame(server, target);
            }
        } else if (tickCount >= nextRocket) {
            nextRocket = tickCount + 85;
            face(target.position().subtract(position()));
            rocket(position().add(0, 3.72, 0), target.position(), 31, WastelandConfig.MIND_CRAB_MORTAR_POWER.get().floatValue());
            triggerAnim("action", "fire");
        } else if (tickCount == nextRocket - 10) {
            triggerAnim("action", "charge");
        }
        return distance <= shootingDistance();
    }

    private boolean fightCalamity(ServerLevel server, LivingEntity target, double distance, boolean sees) {
        if (cannonDirection != null) {
            faceChassis(entityData.get(CHASSIS_YAW));
            if (tickCount % 4 == 0) {
                beam(server, false);
            }
            if (tickCount >= cannonRelease) {
                beam(server, true);
                cannonDirection = null;
                triggerAnim("action", "fire");
            }
            return true;
        }
        face(target.position().subtract(position()));
        Rotations cannonAim = aimAt(Mount.CANNON, sees ? target.getEyePosition() : null);
        boolean gunsReady = true;
        for (Mount gun : GATLINGS) {
            Rotations wanted = aimAt(gun, sees ? target.getEyePosition().add(0, -0.3, 0) : null);
            gunsReady &= aimReady(gun, wanted, 4);
        }
        boolean podsReady = true;
        for (Mount pod : PODS) {
            Rotations wanted = aimAt(pod, sees ? rocketTarget(pod, target) : null);
            podsReady &= aimReady(pod, wanted, 5);
        }
        boolean prepareCannon = !hovering() && sees && distance > 5 && tickCount >= nextCannon
                && pivot(Mount.CANNON).distanceTo(target.getEyePosition()) > Mount.CANNON.barrel + 0.25;
        if (prepareCannon && aimReady(Mount.CANNON, cannonAim, 0.2f)) {
            cannonDirection = mountDirection(Mount.CANNON);
            cannonRelease = tickCount + WastelandConfig.MIND_CALAMITY_CHARGE.get();
            nextCannon = cannonRelease + Math.max(60, WastelandConfig.MIND_CALAMITY_RELOAD.get() - 35 * (phase() - 1));
            triggerAnim("action", "charge");
            playSound(SoundEvents.BEACON_POWER_SELECT, 2, 0.6f);
            return true;
        }
        if (prepareCannon && cannonAim.getX() >= Mount.CANNON.minPitch && cannonAim.getX() <= Mount.CANNON.maxPitch) return true;
        if (sees && gunsReady && tickCount >= nextSecondary) {
            nextSecondary = tickCount + 9 - phase();
            for (Mount gun : GATLINGS) {
                Gunnery.fire(this, muzzle(gun),
                        target, 3, WastelandConfig.MIND_CALAMITY_GATLING_DAMAGE.get().floatValue(), range() + 4, 0.72f,
                        entity -> !(entity instanceof MindUnit), SoundSource.HOSTILE);
            }
            triggerAnim("action", "burst");
        }
        if (sees && podsReady && tickCount >= nextRocket) {
            nextRocket = tickCount + 120 - 18 * phase();
            triggerAnim("pods", "rockets");
            for (Mount pod : PODS) {
                rocket(muzzle(pod), rocketTarget(pod, target), pod == Mount.POD_LEFT ? 26 : 32,
                        WastelandConfig.MIND_CALA_ROCKET_POWER.get().floatValue());
            }
        }
        return sees && distance <= shootingDistance();
    }

    @Override
    protected void onWindupInterrupted() {
        cannonDirection = null;
    }

    private void face(Vec3 direction) {
        if (direction.horizontalDistanceSqr() < 1.0e-6) return;
        float yaw = yawOf(direction);
        if (calamity) {
            faceChassis(yaw);
            return;
        }
        applyHeading(yaw);
    }

    private void applyHeading(float yaw) {
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
    }

    private void faceChassis(float wanted) {
        float heading = entityData.get(CHASSIS_YAW);
        float remaining = Mth.wrapDegrees(wanted - heading);
        float maxSpeed = hovering() ? 4.5f : 3.0f;
        float wantedSpeed = Mth.clamp(remaining * 0.45f, -maxSpeed, maxSpeed);
        turnSpeed = Mth.approach(turnSpeed, wantedSpeed, 0.55f);
        float step = Math.signum(turnSpeed) == Math.signum(remaining)
                ? Math.copySign(Math.min(Math.abs(remaining), Math.abs(turnSpeed)), remaining) : 0;
        if (Math.abs(remaining) < 0.15f) {
            step = remaining;
            turnSpeed = 0;
        }
        float next = Mth.wrapDegrees(heading + step);
        entityData.set(CHASSIS_YAW, next);
        entityData.set(TURN_DIRECTION, Math.abs(step) > 0.35f ? (int) Math.signum(step) : 0);
        applyHeading(next);
        facedThisTick = true;
    }

    private static float yawOf(Vec3 direction) {
        return (float) (Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG);
    }

    private Vec3 pivot(Mount mount) {
        return position().add(0, mount.y, 0).add(right().scale(-mount.x)).add(forward().scale(-mount.z));
    }

    private Rotations aimAt(Mount mount, Vec3 target) {
        float yaw = 0;
        float pitch = 0;
        if (target != null) {
            Vec3 delta = target.subtract(pivot(mount));
            if (mount.minPitch == 0) {
                // The rocket follows an arc. Point the pod along the rising part of that path.
                double lift = Math.max(4, delta.length() * 0.45);
                delta = delta.add(0, Math.PI * lift, 0);
            }
            yaw = Mth.wrapDegrees(yawOf(delta) - entityData.get(CHASSIS_YAW));
            pitch = (float) (Mth.atan2(delta.y, delta.horizontalDistance()) * Mth.RAD_TO_DEG);
        }
        Rotations current = entityData.get(mount.aim());
        float speed = mount == Mount.CANNON ? 4 : 6;
        entityData.set(mount.aim(), new Rotations(
                Mth.approach(current.getX(), Mth.clamp(pitch, mount.minPitch, mount.maxPitch), speed),
                Mth.approach(current.getY(), Mth.clamp(yaw, -mount.yawLimit, mount.yawLimit), speed), 0));
        return new Rotations(pitch, yaw, 0);
    }

    private boolean aimReady(Mount mount, Rotations wanted, float tolerance) {
        Rotations current = entityData.get(mount.aim());
        return Math.abs(current.getX() - wanted.getX()) <= tolerance
                && Math.abs(current.getY() - wanted.getY()) <= tolerance;
    }

    private Vec3 mountDirection(Mount mount) {
        Rotations aim = entityData.get(mount.aim());
        return Vec3.directionFromRotation(-aim.getX(), entityData.get(CHASSIS_YAW) + aim.getY());
    }

    private Vec3 muzzle(Mount mount) {
        return pivot(mount).add(mountDirection(mount).scale(mount.barrel));
    }

    private Vec3 rocketTarget(Mount pod, LivingEntity target) {
        return target.position().add(right().scale(pod == Mount.POD_LEFT ? 1 : -1));
    }

    /**
     * The flamethrower as one burst (owner's change 2026-11-29): the igniter lights ({@code flame_start}), then a steady
     * stream ({@code flame}, looped) for up to {@link #FLAME_BURST} ticks, then a purge ({@code flame_end}) and a short rest.
     * Damage stays one hit every 8 ticks while the stream runs.
     */
    private void streamFlame(ServerLevel server, LivingEntity target) {
        face(target.position().subtract(position()));
        if (flameStart < 0) {
            flameStart = tickCount;
            triggerAnim("action", "flame_start");
            playSound(SoundEvents.FLINTANDSTEEL_USE, 1.5f, 0.6f);
        }
        flameFed = tickCount;
        int lit = tickCount - flameStart - FLAME_IGNITE;
        Vec3 nozzle = flameNozzle();
        if (lit < 0) {
            if (lit > -6) server.sendParticles(ParticleTypes.SMALL_FLAME, nozzle.x, nozzle.y, nozzle.z, 1, 0.03, 0.03, 0.03, 0.002);
            return;
        }
        if (lit == 0) {
            triggerAnim("action", "flame");
        }
        jet(server, nozzle, target.getEyePosition());
        if (lit % 10 == 0) {
            playSound(SoundEvents.BLAZE_SHOOT, 1.6f, 0.55f);
        }
        if (tickCount >= nextSecondary) {
            nextSecondary = tickCount + 8;
            flame(server, target);
        }
        if (lit >= FLAME_BURST) {
            endFlame();
        }
    }

    /** True while the flamethrower is lighting or streaming. */
    public boolean flaming() {
        return flameStart >= 0;
    }

    private void endFlame() {
        if (flameStart < 0) return;
        flameStart = -1;
        flameCooldown = tickCount + FLAME_REST;
        triggerAnim("action", "flame_end");
        playSound(SoundEvents.FIRE_EXTINGUISH, 1.2f, 0.7f);
        if (level() instanceof ServerLevel server) {
            Vec3 nozzle = flameNozzle();
            server.sendParticles(ModParticles.HEAVY_SMOKE.get(), nozzle.x, nozzle.y, nozzle.z, 6, 0.15, 0.1, 0.15, 0.02);
        }
    }

    private Vec3 flameNozzle() {
        return position().add(0, 30.4 / 16, 0).add(forward().scale(56.5 / 16));
    }

    /** One tick of the stream: a widening cone of flame from the nozzle to the target, a little smoke over it. */
    private void jet(ServerLevel server, Vec3 from, Vec3 to) {
        Vec3 direction = to.subtract(from).normalize();
        double reach = Math.min(7.5, to.distanceTo(from) + 0.5);
        for (int i = 0; i < 6; i++) {
            Vec3 spread = direction.add((random.nextDouble() - 0.5) * 0.16, (random.nextDouble() - 0.5) * 0.12,
                    (random.nextDouble() - 0.5) * 0.16).normalize();
            double speed = 0.35 + random.nextDouble() * 0.25 * reach / 7.5;
            server.sendParticles(i < 2 ? ModParticles.LAUNCH_FLAME.get() : ParticleTypes.FLAME, from.x, from.y, from.z, 0,
                    spread.x, spread.y, spread.z, speed);
        }
        if (random.nextInt(3) == 0) {
            Vec3 point = from.add(direction.scale(reach * (0.5 + random.nextDouble() * 0.5)));
            server.sendParticles(ParticleTypes.SMOKE, point.x, point.y + 0.3, point.z, 1, 0.2, 0.1, 0.2, 0.01);
        }
    }

    private void flame(ServerLevel server, LivingEntity target) {
        Vec3 from = flameNozzle();
        Vec3 delta = target.getEyePosition().subtract(from);
        if (canIgnite()) {
            for (int step = 1; step <= 4; step++) {
                Vec3 point = from.add(delta.scale(step / 4.0));
                BlockPos ground = BlockPos.containing(point.x, Math.min(point.y, target.getY()), point.z);
                if (!ignite(ground)) ignite(ground.below());
            }
        }
        if (target.hurt(damageSources().mobAttack(this), WastelandConfig.MIND_CRAB_FLAME_DAMAGE.get().floatValue())) {
            target.igniteForSeconds(3);
        }
    }

    private boolean canIgnite() {
        return WastelandConfig.MIND_SIEGE_IGNITES.get() && mayGrief();
    }

    private boolean mayGrief() {
        return level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    private boolean ignite(BlockPos pos) {
        var fire = Blocks.FIRE.defaultBlockState();
        return level().isLoaded(pos) && level().isEmptyBlock(pos) && fire.canSurvive(level(), pos)
                && level().setBlockAndUpdate(pos, fire);
    }

    private void rocket(Vec3 from, Vec3 target, int flight, float power) {
        level().addFreshEntity(new MechRocketEntity(level(), this, from, target, flight, power, WastelandConfig.MIND_SIEGE_BREAKS.get() && mayGrief(), canIgnite()));
        playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 2, 0.65f);
    }

    private void beam(ServerLevel server, boolean release) {
        Vec3 start = muzzle(Mount.CANNON);
        Vec3 end = start.add(cannonDirection.scale(range()));
        var block = server.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        Vec3 delta = end.subtract(start);
        for (int i = 0, steps = Math.max(1, (int) (delta.length() * 0.55)); i <= steps; i++) {
            Vec3 point = start.add(delta.scale((double) i / steps));
            server.sendParticles(release ? ParticleTypes.FLAME : WARNING, point.x, point.y, point.z, 1, 0, 0, 0, 0);
        }
        server.sendParticles(ParticleTypes.FLAME, start.x, start.y, start.z, release ? 16 : 4, 0.14, 0.14, 0.14, 0.015);
        if (!release) {
            return;
        }
        var hit = ProjectileUtil.getEntityHitResult(server, this, start, end, getBoundingBox().expandTowards(end.subtract(position())).inflate(1),
                entity -> entity instanceof LivingEntity living && !(living instanceof MindUnit) && living != this && fair(living), 0.32f);
        if (hit != null) {
            hit.getEntity().hurt(damageSources().mobAttack(this), WastelandConfig.MIND_CALAMITY_CANNON_DAMAGE.get().floatValue());
        }
        if (hit != null || block.getType() != HitResult.Type.MISS) {
            Vec3 impact = hit == null ? block.getLocation() : hit.getLocation();
            server.explode(this, impact.x, impact.y, impact.z, 3.5f, canIgnite(),
                    WastelandConfig.MIND_SIEGE_BREAKS.get() && mayGrief() ? Level.ExplosionInteraction.MOB : Level.ExplosionInteraction.NONE);
        }
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.65f);
    }

    @Override
    public void tick() {
        if (!calamity) {
            super.tick();
            return;
        }
        if (level().isClientSide) {
            super.tick();
            tickDisplayedPose();
            return;
        }
        if (!headingInitialized) {
            headingInitialized = true;
            entityData.set(CHASSIS_YAW, getYRot());
        }
        facedThisTick = false;
        super.tick();
        if (!facedThisTick && isAlive() && !isNoAi()) {
            float heading = entityData.get(CHASSIS_YAW);
            faceChassis(getNavigation().isDone() ? heading : getYRot());
            for (Mount mount : MOUNTS) aimAt(mount, null);
        }
        applyHeading(entityData.get(CHASSIS_YAW));
    }

    private void tickDisplayedPose() {
        float heading = entityData.get(CHASSIS_YAW);
        if (Float.isNaN(heading)) return;
        float previous = headingInitialized ? displayedHeading : heading;
        displayedHeading = Mth.approachDegrees(previous, heading, hovering() ? 6 : 4);
        applyHeading(displayedHeading);
        yBodyRotO = previous;
        yHeadRotO = previous;
        for (Mount mount : MOUNTS) {
            int index = mount.ordinal();
            Rotations target = entityData.get(mount.aim());
            Rotations last = headingInitialized ? displayedAim[index] : target;
            previousAim[index] = last;
            displayedAim[index] = new Rotations(Mth.approach(last.getX(), target.getX(), 8),
                    Mth.approach(last.getY(), target.getY(), 8), 0);
        }
        headingInitialized = true;
    }

    public Rotations displayedAim(Mount mount, float partialTick) {
        int index = mount.ordinal();
        if (displayedAim[index] == null) return entityData.get(mount.aim());
        return new Rotations(Mth.lerp(partialTick, previousAim[index].getX(), displayedAim[index].getX()),
                Mth.lerp(partialTick, previousAim[index].getY(), displayedAim[index].getY()), 0);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        tickHop();
        // the stream stops as soon as the crab is no longer feeding it (target gone, out of reach, dead)
        if (flameStart >= 0 && tickCount - flameFed > 3) {
            endFlame();
        }
        if (hovering() && tickCount % 3 == 0 && level() instanceof ServerLevel server) {
            double offset = calamity ? 29.0 / 16 : 1.25;
            for (int side : new int[] {-1, 1}) {
                Vec3 nozzle = position().add(0, calamity ? 46.0 / 16 : 1.23, 0)
                        .add(right().scale(side * offset)).add(forward().scale(calamity ? -32.0 / 16 : -1.20));
                server.sendParticles(ParticleTypes.FLAME, nozzle.x, nozzle.y, nozzle.z, 3, 0.22, 0.08, 0.22, 0.04);
                server.sendParticles(ParticleTypes.LARGE_SMOKE, nozzle.x, nozzle.y - 0.32, nozzle.z, 2, 0.16, 0.05, 0.16, 0.02);
            }
        }
        if (calamity && level() instanceof ServerLevel server) {
            bar.setProgress(getHealth() / getMaxHealth());
            bar.setName(Component.translatable("boss.projectrebirth.mind_calamity", phase()));
            if ((tickCount % 10 == 0) && onGround()
                    && (getDeltaMovement().horizontalDistanceSqr() > 0.006 || entityData.get(TURN_DIRECTION) != 0)) {
                server.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.15, getZ(), 12, 1.5, 0.05, 1.5, 0.02);
                playSound(SoundEvents.WARDEN_STEP, 2, 0.65f);
            }
        }
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        if (calamity) bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void die(DamageSource source) {
        endFlame();
        releaseBossSlot();
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) {
            releaseBossSlot();
        }
        super.remove(reason);
    }

    private void releaseBossSlot() {
        bar.removeAllPlayers();
        if (calamity && node() != null && level() instanceof ServerLevel server) {
            MindNodes.get(server.getServer()).clearCalamity(node(), getUUID());
        }
    }

    @Override
    public void shutDown() {
        bar.removeAllPlayers();
        super.shutDown();
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setNoGravity(false);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String prefix = "animation.mind_" + (calamity ? "calamity." : "siege_crab.");
        RawAnimation idle = RawAnimation.begin().thenLoop(prefix + "idle");
        RawAnimation walk = RawAnimation.begin().thenLoop(prefix + "walk");
        RawAnimation fly = RawAnimation.begin().thenLoop(prefix + "fly");
        RawAnimation turnLeft = RawAnimation.begin().thenLoop(prefix + "turn_left");
        RawAnimation turnRight = RawAnimation.begin().thenLoop(prefix + "turn_right");
        controllers.add(new AnimationController<>(this, "main", 4, state -> {
            int turn = entityData.get(TURN_DIRECTION);
            if (hovering()) return state.setAndContinue(fly);
            if (calamity && onGround() && turn != 0) return state.setAndContinue(turn > 0 ? turnRight : turnLeft);
            return state.setAndContinue(walking(state) ? walk : idle);
        }));
        if (calamity) {
            controllers.add(new AnimationController<>(this, "pods", 0, state -> PlayState.STOP)
                    .triggerableAnim("rockets", RawAnimation.begin().thenPlay(prefix + "rockets")));
        }
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("fire", RawAnimation.begin().thenPlay(prefix + "fire"))
                .triggerableAnim("burst", RawAnimation.begin().thenPlay(prefix + "burst"))
                .triggerableAnim("charge", RawAnimation.begin().thenPlay(prefix + "charge"))
                .triggerableAnim("flame_start", RawAnimation.begin().thenPlay(prefix + "flame_start"))
                .triggerableAnim("flame", RawAnimation.begin().thenLoop(prefix + "flame"))
                .triggerableAnim("flame_end", RawAnimation.begin().thenPlay(prefix + "flame_end")));
    }
}
