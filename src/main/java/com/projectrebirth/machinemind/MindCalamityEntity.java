package com.projectrebirth.machinemind;

import java.util.ArrayList;
import java.util.List;

import com.projectrebirth.config.WastelandConfig;
import com.projectrebirth.hostile.BehemothEntity;
import com.projectrebirth.hostile.Gunnery;
import com.projectrebirth.hostile.MechRocketEntity;
import com.projectrebirth.hostile.RemainsEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Rotations;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/**
 * 2026-11-29, owner's change: the Calamity is a two-legged giant that walks; it no longer flies. It fires the gatlings on
 * its shoulders while it walks, cuts with a great sword up close (a wide sweep, and a blow from above after which the
 * blade sticks in the ground and it is open for a while), charges its main cannon with a red aiming beam, from phase II
 * marks the ground for a rocket salvo and stamps out a shock wave, lets out Rattlers and a random machine when a phase begins, and
 * in phase III raises a red shield for a while. One per node, a boss bar with the phase.
 */
public final class MindCalamityEntity extends MindRattlerEntity {
    private static final DustParticleOptions WARNING = new DustParticleOptions(new org.joml.Vector3f(1, 0.06f, 0.035f), 1.1f);
    private static final DustParticleOptions MARK = new DustParticleOptions(new org.joml.Vector3f(1, 0.12f, 0.05f), 1.6f);
    private static final EntityDataAccessor<Boolean> SHIELD = SynchedEntityData.defineId(MindCalamityEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> FIRING = SynchedEntityData.defineId(MindCalamityEntity.class, EntityDataSerializers.BOOLEAN);
    /** 2026-11-29, owner's change: drawn at this scale (about 6 blocks tall); the distances below follow it. */
    public static final float MODEL_SCALE = 0.7f;
    private static final Mount[] MOUNTS = Mount.values();
    private static final List<EntityDataAccessor<Rotations>> MOUNT_AIM = java.util.Arrays.stream(MOUNTS)
            .map(mount -> SynchedEntityData.defineId(MindCalamityEntity.class, EntityDataSerializers.ROTATIONS)).toList();

    /** Weapons aimed by the code: pivot in model pixels (+X is its left, -Z its front) and the length to the muzzle. */
    public enum Mount {
        CANNON("main_cannon", 29, 100, 0, 79, 40, -40, 40),
        GATLING_LEFT("gatling_left", 28, 118, 2, 38, 55, -45, 35),
        GATLING_RIGHT("gatling_right", -28, 118, 2, 38, 55, -45, 35);

        public final String bone;
        private final double x, y, z, barrel;
        private final float yawLimit, minPitch, maxPitch;

        Mount(String bone, double x, double y, double z, double barrel, float yawLimit, float minPitch, float maxPitch) {
            this.bone = bone;
            this.x = x / 16 * MODEL_SCALE;
            this.y = y / 16 * MODEL_SCALE;
            this.z = z / 16 * MODEL_SCALE;
            this.barrel = barrel / 16 * MODEL_SCALE;
            this.yawLimit = yawLimit;
            this.minPitch = minPitch;
            this.maxPitch = maxPitch;
        }

        private EntityDataAccessor<Rotations> aim() {
            return MOUNT_AIM.get(ordinal());
        }
    }

    /** What it is doing now; the clip of the same name plays. */
    enum Act {
        NONE(0, 0), SWEEP(34, 16), OVERHEAD(22, 16), STUCK(50, 0), PULL(14, 0), CHARGE(0, 0), STOMP(30, 16),
        ROCKETS(44, 10), DEPLOY(36, 12), SHIELD(24, 0);
        final int length, hit;

        Act(int length, int hit) {
            this.length = length;
            this.hit = hit;
        }
    }

    private final ServerBossEvent bar = new ServerBossEvent(Component.translatable("entity.projectrebirth.mind_calamity"),
            BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
    private final Rotations[] previousAim = new Rotations[MOUNTS.length];
    private final Rotations[] displayedAim = new Rotations[MOUNTS.length];
    private Act act = Act.NONE;
    private int actStart;
    private int nextMelee, nextCannon = 60, nextRockets = 100, nextStomp = 120, nextGuns;
    private boolean overheadNext;
    private int shieldUntil;
    private int phaseSeen = 1;
    private int cannonRelease;
    private Vec3 cannonDirection;
    private final List<Vec3> marks = new ArrayList<>();

    public MindCalamityEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 60;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SHIELD, false);
        builder.define(FIRING, false);
        for (Mount mount : MOUNTS) builder.define(mount.aim(), new Rotations(0, 0, 0));
    }

    public boolean shielded() {
        return entityData.get(SHIELD);
    }

    public int phase() {
        float health = getHealth() / getMaxHealth();
        return health <= 0.33f ? 3 : health <= 0.66f ? 2 : 1;
    }

    /** Whether the blade is stuck in the ground (the open moment). Public for tests. */
    public boolean stuck() {
        return act == Act.STUCK;
    }

    @Override
    protected void applyConfig() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(WastelandConfig.MIND_CALAMITY_HEALTH.get());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(0.2);
        getAttribute(Attributes.ARMOR).setBaseValue(18);
        getAttribute(Attributes.ARMOR_TOUGHNESS).setBaseValue(8);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        // it steps over walls and low obstacles instead of flying over them
        getAttribute(Attributes.STEP_HEIGHT).setBaseValue(2.0);
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(WastelandConfig.MIND_CALAMITY_SWORD_DAMAGE.get());
    }

    @Override protected double range() { return 46; }
    @Override protected double shootingDistance() { return 3.2; }
    @Override protected RemainsEntity.Kind remainsKind() { return RemainsEntity.Kind.MIND_CALAMITY; }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    /** 2026-11-29: a giant of six blocks steps down from the roof of a module of its base (it takes no fall damage). */
    @Override
    public int getMaxFallDistance() {
        return 8;
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        // the sword and the cannon reach well beyond its box
        return super.getBoundingBoxForCulling().inflate(4.0, 1.0, 4.0);
    }

    // ------------------------------------------------------------------ the fight

    @Override
    protected boolean closeCombat(LivingEntity target, double distance, boolean sees) {
        if (!(level() instanceof ServerLevel server)) return false;
        aimGuns(sees ? target : null);
        if (act != Act.NONE) {
            continueAct(server, target);
            return true;
        }
        int phase = phase();
        if (sees && distance <= 4.6 && tickCount >= nextMelee) {
            if (phase >= 2 && distance <= 3.2 && tickCount >= nextStomp) {
                nextStomp = tickCount + 160;
                start(Act.STOMP, target);
            } else {
                start(overheadNext ? Act.OVERHEAD : Act.SWEEP, target);
                overheadNext = !overheadNext;
            }
            nextMelee = tickCount + 46 - 8 * phase;
            return true;
        }
        if (sees && distance > 5 && tickCount >= nextCannon && aimCannon(target)) {
            startCannon(target);
            return true;
        }
        if (sees && phase >= 2 && distance > 4.5 && tickCount >= nextRockets) {
            nextRockets = tickCount + 220 - 40 * phase;
            start(Act.ROCKETS, target);
            return true;
        }
        // standing, it turns its body to the target slowly (the guns turn only so far on the shoulders)
        if (sees && getNavigation().isDone()) face(target.position());
        fireGuns(target, distance, sees);
        return distance <= shootingDistance() && sees;
    }

    private void start(Act next, LivingEntity target) {
        act = next;
        actStart = tickCount;
        getNavigation().stop();
        if (target != null) face(target.position());
        String clip = next.name().toLowerCase(java.util.Locale.ROOT);
        triggerAnim("action", clip);
        if (next == Act.ROCKETS && target != null) {
            marks.clear();
            marks.add(target.position());
            for (int i = 0; i < 2 + phase(); i++) {
                double angle = random.nextDouble() * Math.PI * 2, reach = 2 + random.nextDouble() * 3;
                marks.add(target.position().add(Math.cos(angle) * reach, 0, Math.sin(angle) * reach));
            }
            playSound(SoundEvents.BEACON_ACTIVATE, 2.5f, 1.6f);
        }
    }

    private void continueAct(ServerLevel server, LivingEntity target) {
        int t = tickCount - actStart;
        switch (act) {
            case CHARGE -> {
                if (tickCount % 4 == 0) beam(server, false);
                int length = Math.max(1, cannonRelease - actStart);
                com.projectrebirth.hostile.GunEffects.charge(server, muzzle(Mount.CANNON), Mth.clamp((float) t / length, 0, 1));
                if (tickCount >= cannonRelease) {
                    beam(server, true);
                    triggerAnim("action", "fire");
                    cannonDirection = null;
                    end();
                }
                return;
            }
            case SWEEP -> { if (t == act.hit) sweep(server); }
            case OVERHEAD -> {
                if (t == act.hit) overhead(server);
                if (t >= act.length) {
                    act = Act.STUCK;
                    actStart = tickCount;
                    triggerAnim("action", "stuck");
                    return;
                }
            }
            case STUCK -> {
                if (tickCount % 6 == 0) server.sendParticles(ParticleTypes.ELECTRIC_SPARK, getX() + forward().x * 3.5, getY() + 0.3,
                        getZ() + forward().z * 3.5, 6, 0.4, 0.2, 0.4, 0.15);
                if (t >= act.length) {
                    act = Act.PULL;
                    actStart = tickCount;
                    triggerAnim("action", "pull");
                    playSound(SoundEvents.ANVIL_LAND, 1.5f, 0.6f);
                    return;
                }
            }
            case STOMP -> { if (t == act.hit) stomp(server); }
            case ROCKETS -> rockets(server, t);
            case DEPLOY -> { if (t == act.hit) deploy(server); }
            case SHIELD -> {
                if (t >= act.length) {
                    // behind its shield it lets its machines out
                    start(Act.DEPLOY, target);
                    return;
                }
            }
            default -> { }
        }
        if (target != null && (act == Act.SWEEP || act == Act.STOMP) && t < act.hit - 4) face(target.position());
        if (t >= act.length) end();
    }

    private void end() {
        act = Act.NONE;
    }

    /** The wide sweep: everything in a broad arc before it, out to the tip of the sword. */
    private void sweep(ServerLevel server) {
        Vec3 ahead = forward();
        float damage = WastelandConfig.MIND_CALAMITY_SWORD_DAMAGE.get().floatValue();
        for (LivingEntity victim : victims(5.0)) {
            Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
            if (to.lengthSqr() < 1.0e-4 || to.normalize().dot(ahead) > -0.2) {
                if (victim.hurt(damageSources().mobAttack(this), damage)) {
                    victim.knockback(0.7, getX() - victim.getX(), getZ() - victim.getZ());
                }
            }
        }
        playSound(SoundEvents.PLAYER_ATTACK_SWEEP, 3, 0.5f);
        Vec3 tip = position().add(0, 1.8, 0).add(ahead.scale(2.8));
        server.sendParticles(ParticleTypes.SWEEP_ATTACK, tip.x, tip.y, tip.z, 4, 1.5, 0.3, 1.5, 0);
    }

    /** The blow from above: a line before it; the blade sticks in the ground. */
    private void overhead(ServerLevel server) {
        Vec3 ahead = forward();
        float damage = WastelandConfig.MIND_CALAMITY_SWORD_DAMAGE.get().floatValue() * 1.3f;
        for (LivingEntity victim : victims(5.6)) {
            Vec3 to = victim.position().subtract(position()).multiply(1, 0, 1);
            double along = to.dot(ahead), side = Math.abs(to.x * ahead.z - to.z * ahead.x);
            if (along > 0.4 && along < 5.6 && side < 1.3 && victim.hurt(damageSources().mobAttack(this), damage)) {
                victim.knockback(0.5, getX() - victim.getX(), getZ() - victim.getZ());
            }
        }
        Vec3 point = position().add(ahead.scale(3.5));
        server.sendParticles(ParticleTypes.EXPLOSION, point.x, getY() + 0.2, point.z, 2, 0.4, 0.1, 0.4, 0);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, point.x, getY() + 0.3, point.z, 18, 0.8, 0.2, 0.8, 0.03);
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 2.5f, 0.8f);
    }

    /** The stomp: a shock wave round it, harder near it, that throws everything out. */
    private void stomp(ServerLevel server) {
        double radius = 5.0;
        float damage = WastelandConfig.MIND_CALAMITY_STOMP_DAMAGE.get().floatValue();
        for (LivingEntity victim : victims(radius)) {
            if (!victim.onGround() && victim.getY() > getY() + 1.2) continue;
            double distance = victim.distanceTo(this);
            float share = (float) Math.max(0.35, 1 - distance / radius);
            if (victim.hurt(damageSources().mobAttack(this), damage * share)) {
                Vec3 away = victim.position().subtract(position()).multiply(1, 0, 1).normalize();
                victim.push(away.x * 0.75 * share, 0.3, away.z * 0.75 * share);
                victim.hurtMarked = true;
            }
        }
        for (int i = 0; i < 36; i++) {
            double angle = i * Math.PI * 2 / 36;
            for (double r = 1.5; r <= radius; r += 1.75) {
                server.sendParticles(ParticleTypes.POOF, getX() + Math.cos(angle) * r, getY() + 0.2, getZ() + Math.sin(angle) * r, 1, 0, 0.05, 0, 0.02);
            }
        }
        playSound(SoundEvents.WARDEN_SONIC_BOOM, 2.5f, 0.6f);
    }

    /** The salvo: red rings mark where it will fall, then the rockets come down on them. */
    private void rockets(ServerLevel server, int t) {
        if (t % 4 == 0) {
            for (Vec3 mark : marks) {
                for (int i = 0; i < 16; i++) {
                    double angle = i * Math.PI / 8;
                    server.sendParticles(MARK, mark.x + Math.cos(angle) * 2.5, mark.y + 0.15, mark.z + Math.sin(angle) * 2.5, 1, 0, 0, 0, 0);
                }
            }
        }
        if (t == act.hit) {
            int flight = 30;
            for (int i = 0; i < marks.size(); i++) {
                Vec3 from = position().add(0, 4.9, 0).add(right().scale(i % 2 == 0 ? 0.8 : -0.8)).add(forward().scale(-0.85));
                level().addFreshEntity(new MechRocketEntity(level(), this, from, marks.get(i), flight + i * 2,
                        WastelandConfig.MIND_CALA_ROCKET_POWER.get().floatValue(), breaks(), ignites()));
            }
            playSound(SoundEvents.FIREWORK_ROCKET_LAUNCH, 2.5f, 0.6f);
        }
    }

    /**
     * Machines out of the back hatch: Rattlers to hold the ground and one random machine of the Mind.
     * 2026-11-29, owner's change: the random machine replaces the mending drone; never a crab, a drone or a Calamity.
     */
    private void deploy(ServerLevel server) {
        Vec3 back = position().add(forward().scale(-1.8)).add(0, 0.5, 0);
        int rattlers = WastelandConfig.MIND_CALAMITY_DEPLOY.get();
        for (int i = 0; i <= rattlers; i++) {
            EntityType<? extends net.minecraft.world.entity.Mob> type = i < rattlers ? MindRegistry.RATTLER.get() : randomMachine();
            var unit = type.create(server, null, BlockPos.containing(back.add(right().scale(i - rattlers / 2.0))), MobSpawnType.MOB_SUMMONED, false, false);
            if (unit == null) continue;
            if (unit instanceof MindUnit member) member.setNode(node());
            if (getTarget() != null) unit.setTarget(getTarget());
            server.addFreshEntity(unit);
            server.sendParticles(ParticleTypes.LARGE_SMOKE, unit.getX(), unit.getY() + 0.6, unit.getZ(), 8, 0.3, 0.3, 0.3, 0.02);
        }
        playSound(SoundEvents.IRON_DOOR_OPEN, 2, 0.5f);
    }

    /** The machines the hatch can let out besides the Rattlers: a Rattler, a Reaper or any ranged robot. */
    public static List<EntityType<? extends net.minecraft.world.entity.Mob>> deployPool() {
        List<EntityType<? extends net.minecraft.world.entity.Mob>> pool = new java.util.ArrayList<>();
        pool.add(MindRegistry.RATTLER.get());
        pool.add(MindRegistry.REAPER.get());
        MindRegistry.RANGED.forEach(ranged -> pool.add(ranged.entity().get()));
        return pool;
    }

    private EntityType<? extends net.minecraft.world.entity.Mob> randomMachine() {
        var pool = deployPool();
        return pool.get(getRandom().nextInt(pool.size()));
    }

    private List<LivingEntity> victims(double radius) {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius, 2, radius),
                entity -> entity != this && entity.isAlive() && !(entity instanceof MindUnit) && !RemainsEntity.isWreck(entity)
                        && (!(entity instanceof net.minecraft.world.entity.player.Player) || Gunnery.fair(entity))
                        && entity.distanceTo(this) <= radius + getBbWidth() / 2);
    }

    // ------------------------------------------------------------------ the guns


    private void fireGuns(LivingEntity target, double distance, boolean sees) {
        boolean firing = sees && distance <= range() && distance > 3;
        entityData.set(FIRING, firing);
        if (!firing || tickCount < nextGuns) return;
        boolean ready = true;
        for (Mount gun : new Mount[] {Mount.GATLING_LEFT, Mount.GATLING_RIGHT}) ready &= aimReady(gun, aimAt(gun, target.getEyePosition().add(0, -0.3, 0)), 5);
        if (!ready) return;
        nextGuns = tickCount + 8 - phase();
        for (Mount gun : new Mount[] {Mount.GATLING_LEFT, Mount.GATLING_RIGHT}) {
            Gunnery.fire(this, muzzle(gun), target, 3, WastelandConfig.MIND_CALAMITY_GATLING_DAMAGE.get().floatValue(), range() + 4, 0.72f,
                    entity -> !(entity instanceof MindUnit), SoundSource.HOSTILE);
        }
    }

    private void aimGuns(LivingEntity target) {
        for (Mount gun : new Mount[] {Mount.GATLING_LEFT, Mount.GATLING_RIGHT}) aimAt(gun, target == null ? null : target.getEyePosition());
        if (act != Act.CHARGE) aimAt(Mount.CANNON, null);
    }

    private boolean aimCannon(LivingEntity target) {
        face(target.position());
        return aimReady(Mount.CANNON, aimAt(Mount.CANNON, target.getEyePosition()), 1.0f);
    }

    private void startCannon(LivingEntity target) {
        act = Act.CHARGE;
        actStart = tickCount;
        getNavigation().stop();
        cannonDirection = mountDirection(Mount.CANNON);
        cannonRelease = tickCount + WastelandConfig.MIND_CALAMITY_CHARGE.get();
        nextCannon = cannonRelease + Math.max(60, WastelandConfig.MIND_CALAMITY_RELOAD.get() - 35 * (phase() - 1));
        triggerAnim("action", "charge");
        playSound(SoundEvents.BEACON_POWER_SELECT, 2, 0.6f);
    }

    private void beam(ServerLevel server, boolean release) {
        Vec3 start = muzzle(Mount.CANNON);
        Vec3 end = start.add(cannonDirection.scale(range()));
        var block = server.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this));
        if (block.getType() != HitResult.Type.MISS) end = block.getLocation();
        Vec3 delta = end.subtract(start);
        if (!release) {
            // the red aiming line while it charges
            for (int i = 0, steps = Math.max(1, (int) (delta.length() * 0.55)); i <= steps; i++) {
                Vec3 point = start.add(delta.scale((double) i / steps));
                server.sendParticles(WARNING, point.x, point.y, point.z, 1, 0, 0, 0, 0);
            }
            return;
        }
        // owner's change, 2026-11-29: the shot is a ball of red energy that flies down the marked line
        com.projectrebirth.hostile.GunEffects.heavyShot(server, start, cannonDirection);
        server.addFreshEntity(new CalamityOrbEntity(server, this, start.subtract(0, 0.3, 0), cannonDirection,
                WastelandConfig.MIND_CALAMITY_ORB_SPEED.get(), range() + 4, WastelandConfig.MIND_CALAMITY_CANNON_DAMAGE.get().floatValue(),
                breaks(), ignites()));
        playSound(SoundEvents.GENERIC_EXPLODE.value(), 3, 0.65f);
    }

    private boolean mayGrief() {
        return level().getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING);
    }

    private boolean breaks() {
        return WastelandConfig.MIND_SIEGE_BREAKS.get() && mayGrief();
    }

    private boolean ignites() {
        return WastelandConfig.MIND_SIEGE_IGNITES.get() && mayGrief();
    }

    // ------------------------------------------------------------------ aiming

    private void face(Vec3 at) {
        Vec3 direction = at.subtract(position());
        if (direction.horizontalDistanceSqr() < 1.0e-6) return;
        float yaw = (float) (Mth.atan2(-direction.x, direction.z) * Mth.RAD_TO_DEG);
        float next = Mth.approachDegrees(getYRot(), yaw, 4.0f);
        setYRot(next);
        yBodyRot = next;
        yHeadRot = next;
    }

    private Vec3 pivot(Mount mount) {
        return position().add(0, mount.y, 0).add(right().scale(-mount.x)).add(forward().scale(-mount.z));
    }

    private Rotations aimAt(Mount mount, Vec3 target) {
        float yaw = 0, pitch = 0;
        if (target != null) {
            Vec3 delta = target.subtract(pivot(mount));
            yaw = Mth.wrapDegrees((float) (Mth.atan2(-delta.x, delta.z) * Mth.RAD_TO_DEG) - yBodyRot);
            pitch = (float) (Mth.atan2(delta.y, delta.horizontalDistance()) * Mth.RAD_TO_DEG);
        }
        Rotations current = entityData.get(mount.aim());
        float speed = mount == Mount.CANNON ? 4 : 7;
        entityData.set(mount.aim(), new Rotations(
                Mth.approach(current.getX(), Mth.clamp(pitch, mount.minPitch, mount.maxPitch), speed),
                Mth.approach(current.getY(), Mth.clamp(yaw, -mount.yawLimit, mount.yawLimit), speed), 0));
        return new Rotations(Mth.clamp(pitch, mount.minPitch, mount.maxPitch), Mth.clamp(yaw, -mount.yawLimit, mount.yawLimit), 0);
    }

    private boolean aimReady(Mount mount, Rotations wanted, float tolerance) {
        Rotations current = entityData.get(mount.aim());
        return Math.abs(current.getX() - wanted.getX()) <= tolerance && Math.abs(current.getY() - wanted.getY()) <= tolerance;
    }

    private Vec3 mountDirection(Mount mount) {
        Rotations aim = entityData.get(mount.aim());
        return Vec3.directionFromRotation(-aim.getX(), yBodyRot + aim.getY());
    }

    /** Where a weapon's shots start. Public for tests. */
    public Vec3 muzzle(Mount mount) {
        return pivot(mount).add(mountDirection(mount).scale(mount.barrel));
    }

    public Rotations displayedAim(Mount mount, float partialTick) {
        int index = mount.ordinal();
        if (displayedAim[index] == null) return entityData.get(mount.aim());
        return new Rotations(Mth.lerp(partialTick, previousAim[index].getX(), displayedAim[index].getX()),
                Mth.lerp(partialTick, previousAim[index].getY(), displayedAim[index].getY()), 0);
    }

    // ------------------------------------------------------------------ the second

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            for (Mount mount : MOUNTS) {
                int index = mount.ordinal();
                Rotations target = entityData.get(mount.aim());
                Rotations last = displayedAim[index] == null ? target : displayedAim[index];
                previousAim[index] = last;
                displayedAim[index] = new Rotations(Mth.approach(last.getX(), target.getX(), 8), Mth.approach(last.getY(), target.getY(), 8), 0);
            }
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel server)) return;
        if (getTarget() == null) {
            entityData.set(FIRING, false);
            // with nobody to fight, attacks stop; its own moves (stuck blade, hatch, shield) play out
            if (act == Act.SWEEP || act == Act.OVERHEAD || act == Act.STOMP || act == Act.ROCKETS || act == Act.CHARGE) end();
            else if (act != Act.NONE) continueAct(server, null);
        }
        int phase = phase();
        if (phase > phaseSeen) {
            phaseSeen = phase;
            if (phase == 3) {
                shieldUntil = tickCount + WastelandConfig.MIND_CALAMITY_SHIELD_SECONDS.get() * 20;
                entityData.set(SHIELD, true);
                start(Act.SHIELD, getTarget());
                playSound(SoundEvents.BEACON_ACTIVATE, 3, 0.5f);
            } else {
                start(Act.DEPLOY, getTarget());
            }
        }
        if (shielded() && tickCount >= shieldUntil) {
            entityData.set(SHIELD, false);
            playSound(SoundEvents.BEACON_DEACTIVATE, 3, 0.6f);
        }
        bar.setProgress(getHealth() / getMaxHealth());
        bar.setName(Component.translatable("boss.projectrebirth.mind_calamity", phase));
        if (tickCount % 10 == 0 && onGround() && getDeltaMovement().horizontalDistanceSqr() > 0.004) {
            server.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.15, getZ(), 12, 1.5, 0.05, 1.5, 0.02);
            playSound(SoundEvents.WARDEN_STEP, 2, 0.6f);
            clearWay(server);
        }
    }

    /** It walks through the forest: natural trees and leaves before it go down (not the logs of a house). */
    private void clearWay(ServerLevel server) {
        if (!mayGrief() || !(horizontalCollision || !getNavigation().isDone())) return;
        BlockPos front = BlockPos.containing(position().add(forward().scale(getBbWidth() / 2 + 1)));
        for (BlockPos pos : BlockPos.betweenClosed(front.offset(-1, 0, -1), front.offset(1, 7, 1))) {
            var state = server.getBlockState(pos);
            if (state.is(BlockTags.LOGS)) {
                BehemothEntity.fellTree(server, pos.immutable());
            } else if (state.is(BlockTags.LEAVES) && state.hasProperty(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT)
                    && !state.getValue(net.minecraft.world.level.block.state.properties.BlockStateProperties.PERSISTENT)) {
                server.destroyBlock(pos, false, this);
            }
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (shielded()) {
            amount *= (float) (1 - WastelandConfig.MIND_CALAMITY_SHIELD_BLOCK.get());
            if (level() instanceof ServerLevel server) {
                server.sendParticles(WARNING, getX(), getY() + 3, getZ(), 12, 1.2, 1.8, 1.2, 0);
            }
        } else if (act == Act.STUCK) {
            amount *= 1.5f;
        }
        return super.hurt(source, amount);
    }

    @Override
    protected void onWindupInterrupted() {
        if (act == Act.CHARGE) {
            cannonDirection = null;
            end();
        }
    }

    // ------------------------------------------------------------------ boss slot, save, animations

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bar.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bar.removePlayer(player);
    }

    @Override
    public void die(DamageSource source) {
        releaseBossSlot();
        super.die(source);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) releaseBossSlot();
        super.remove(reason);
    }

    private void releaseBossSlot() {
        bar.removeAllPlayers();
        if (node() != null && level() instanceof ServerLevel server) {
            MindNodes.get(server.getServer()).clearCalamity(node(), getUUID());
        }
    }

    @Override
    public void shutDown() {
        bar.removeAllPlayers();
        super.shutDown();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("CalamityPhase", phaseSeen);
        tag.putInt("ShieldTicks", shielded() ? Math.max(0, shieldUntil - tickCount) : 0);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        // a Calamity saved before 2026-11-29 may have been flying
        setNoGravity(false);
        phaseSeen = Math.max(1, tag.getInt("CalamityPhase"));
        int shield = tag.getInt("ShieldTicks");
        if (shield > 0) {
            shieldUntil = tickCount + shield;
            entityData.set(SHIELD, true);
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String prefix = "animation.mind_calamity.";
        RawAnimation idle = RawAnimation.begin().thenLoop(prefix + "idle");
        RawAnimation walk = RawAnimation.begin().thenLoop(prefix + "walk");
        RawAnimation spin = RawAnimation.begin().thenLoop(prefix + "gatling_spin");
        controllers.add(new AnimationController<>(this, "main", 5, state -> state.setAndContinue(walking(state) ? walk : idle)));
        controllers.add(new AnimationController<>(this, "guns", 2,
                state -> entityData.get(FIRING) ? state.setAndContinue(spin) : PlayState.STOP));
        var action = new AnimationController<>(this, "action", 3, state -> PlayState.STOP);
        for (String clip : new String[] {"sweep", "overhead", "stuck", "pull", "charge", "fire", "rockets", "stomp", "deploy", "shield"}) {
            action.triggerableAnim(clip, clip.equals("stuck") ? RawAnimation.begin().thenLoop(prefix + clip) : RawAnimation.begin().thenPlay(prefix + clip));
        }
        controllers.add(action);
    }

    /** Tests: begin a move at once. */
    public void beginForTest(String move, LivingEntity target) {
        Act next = Act.valueOf(move.toUpperCase(java.util.Locale.ROOT));
        setTarget(target);
        if (next == Act.CHARGE) {
            // at once: turned and aimed, as the fight would have it after a few ticks
            Vec3 to = target.position().subtract(position());
            float yaw = (float) (Mth.atan2(-to.x, to.z) * Mth.RAD_TO_DEG);
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
            entityData.set(Mount.CANNON.aim(), aimAt(Mount.CANNON, target.getEyePosition()));
            startCannon(target);
        } else {
            start(next, target);
        }
    }

    /** Tests: the move it is doing now. */
    public String move() {
        return act.name().toLowerCase(java.util.Locale.ROOT);
    }

    /** Tests: let it run its current move by one step (as the fight would). */
    public void stepForTest() {
        if (level() instanceof ServerLevel server && act != Act.NONE) {
            actStart--;
            continueAct(server, getTarget());
        }
    }
}
