package com.projectrebirth.machinemind;

import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;

import com.projectrebirth.config.WastelandConfig;
import com.projectrebirth.hostile.BlockBreaker;
import com.projectrebirth.hostile.RemainsEntity;
import com.projectrebirth.hostile.WalkingGunner;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/** A melee frame built by the node's assembly line. */
public class MindRattlerEntity extends WalkingGunner implements MindUnit {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.mind_rattler.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.mind_rattler.walk");
    private static final RawAnimation STRIKE = RawAnimation.begin().thenPlay("animation.mind_rattler.strike");

    private UUID node;
    private int meleeCooldown;
    private BlockPos raidTarget;
    private long raidUntil;
    // 2026-11-29, owner's change: a Rattler makes its way to a player who hides and to the target of a raid
    private static final net.minecraft.tags.TagKey<EntityType<?>> BUILDERS = net.minecraft.tags.TagKey.create(
            net.minecraft.core.registries.Registries.ENTITY_TYPE, com.projectrebirth.ProjectRebirth.id("builds_ways"));
    @javax.annotation.Nullable
    private BlockBreaker breaker;
    @javax.annotation.Nullable
    private LivingEntity quarry;
    private int wayBlocks;
    private int placeCooldown;
    @javax.annotation.Nullable
    private BlockPos pillarAt;
    private int pillarTicks;
    /** When it last went by way of its gate (out of its base or home): no way of its own is made then. */
    private int gateTick = -100;

    public MindRattlerEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        xpReward = 5;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.ARMOR).add(Attributes.KNOCKBACK_RESISTANCE);
    }

    @Override
    protected void applyConfig() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(WastelandConfig.MIND_RATTLER_HEALTH.get());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(WastelandConfig.MIND_RATTLER_SPEED.get());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(WastelandConfig.MIND_RATTLER_DAMAGE.get());
    }

    @Override
    protected boolean enabled() {
        return level() instanceof ServerLevel server && MindComputerBlockEntity.enabled(server)
                && (node == null || MindNodes.get(server.getServer()).alive(node));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!isRemoved() && node != null && tickCount % 5 == 0 && level() instanceof ServerLevel server) {
            var home = MindNodes.get(server.getServer()).byId(node);
            MindGateBlock.openFor(server, this, home);
            advanceRaid(server);
            if (!onRaid() && getTarget() == null && post() != null && blockPosition().distSqr(post()) > 36) {
                // home from a raid: back in through its gate
                throughGate(server, post());
            }
        }
        if (!isRemoved() && level() instanceof ServerLevel server && getType().is(BUILDERS)) {
            makeWay(server);
        }
    }

    // ------------------------------------------------------------------ making its way

    /**
     * Held up on the way to its target, to a player it cannot see but knows of (within its reach) or to the target of its raid,
     * it breaks what stands in its way (all but the hard blocks) and puts plating of the node: a step up to a goal above it,
     * a bridge over a gap. Going down to a goal below, it digs a stair down. Other machines walk the way after it.
     */
    private void makeWay(ServerLevel server) {
        if (breaker == null) {
            breaker = new BlockBreaker(this).onBlow(() -> triggerAnim("action", "strike"));
        }
        if (placeCooldown > 0) {
            placeCooldown--;
        }
        boolean on = WastelandConfig.MIND_RATTLER_BUILDS.get() && net.neoforged.neoforge.event.EventHooks.canEntityGrief(server, this);
        LivingEntity target = getTarget();
        if (target != null || !on) {
            quarry = null;
        } else if (tickCount % 20 == 0 || quarry != null && !quarryFair(quarry)) {
            quarry = hiddenQuarry();
        }
        LivingEntity chase = target != null ? target : quarry;
        Vec3 goal = chase != null ? chase.position() : onRaid() ? Vec3.atBottomCenterOf(raidTarget) : null;
        if (goal == null || !on || tickCount - gateTick < 20) {
            breaker.reset(server);
            return;
        }
        double dx = goal.x - getX(), dz = goal.z - getZ();
        double flat = Math.sqrt(dx * dx + dz * dz);
        int dy = net.minecraft.util.Mth.floor(goal.y + 0.2) - blockPosition().getY();
        if (flat < 1.2 && Math.abs(dy) <= 1 || chase != null && isWithinMeleeAttackRange(chase)) {
            breaker.reset(server);
            return;
        }
        if (chase != null && chase == quarry && !breaker.busy() && tickCount % 20 == 0) {
            getNavigation().moveTo(quarry, 1.0);
        }
        if (!breaker.stuck(goal)) {
            return;
        }
        if (pillarAt != null && pillar(server)) {
            return;
        }
        net.minecraft.core.Direction side = BlockBreaker.towards(this, goal);
        boolean done = flat >= 1.5 && wayStep(server, side, dy, flat);
        if (!done && flat >= 1.5) {
            net.minecraft.core.Direction other = BlockBreaker.aside(this, goal, side);
            done = other != null && wayStep(server, other, dy, flat);
        }
        if (!done && dy >= 2) {
            // shut in front or right below its goal: up on a pillar of its own
            done = pillarUp(server);
        }
        if (!done) {
            breaker.stop(server);
        }
    }

    /** Jumps to put a block under itself (room above its head first). */
    private boolean pillarUp(ServerLevel server) {
        BlockPos feet = blockPosition();
        if (BlockBreaker.blocks(server, feet.above(2))) {
            return dig(server, feet.above(2));
        }
        if (wayBlocks >= WastelandConfig.MIND_RATTLER_WAY_BLOCKS.get() || !server.getBlockState(feet).canBeReplaced()) {
            return false;
        }
        if (onGround() && placeCooldown == 0) {
            getNavigation().stop();
            getJumpControl().jump();
            pillarAt = feet.immutable();
            pillarTicks = 0;
            breaker.acted();
        }
        return true;
    }

    /** In the jump of a pillar: the block goes under it once it is high enough. */
    private boolean pillar(ServerLevel server) {
        BlockPos at = pillarAt;
        if (getY() >= at.getY() + 1.0) {
            pillarAt = null;
            put(server, at);
            return true;
        }
        if (++pillarTicks > 15) {
            pillarAt = null;
            return false;
        }
        getNavigation().stop();
        return true;
    }

    /** One step of its way to this side; false when the way that side is shut by what it may not break or put. */
    private boolean wayStep(ServerLevel server, net.minecraft.core.Direction side, int dy, double flat) {
        BlockPos feet = blockPosition();
        BlockPos front = feet.relative(side);
        if (dy >= 2) {
            // up (a goal one block up it reaches with a jump): a step ahead, room above the step and above its own head
            for (BlockPos room : new BlockPos[] {feet.above(2), front.above(1), front.above(2)}) {
                if (BlockBreaker.blocks(server, room)) {
                    return dig(server, room);
                }
            }
            if (!BlockBreaker.blocks(server, front)) {
                return put(server, front);
            }
            walkTo(front.above(), true);
            return true;
        }
        if (dy <= -2 && flat <= 3.0) {
            // down: a stair down ahead
            for (BlockPos room : new BlockPos[] {front.above(1), front, front.below()}) {
                if (BlockBreaker.blocks(server, room)) {
                    return dig(server, room);
                }
            }
            walkTo(front, false);
            return true;
        }
        for (BlockPos room : new BlockPos[] {front, front.above(1)}) {
            if (BlockBreaker.blocks(server, room)) {
                return dig(server, room);
            }
        }
        if (!BlockBreaker.blocks(server, front.below()) && !BlockBreaker.blocks(server, front.below(2))) {
            // a gap: a bridge
            return put(server, front.below());
        }
        // the way ahead is open: its pathfinder knows better where to go (round the walls of its own base, say)
        return false;
    }

    private boolean dig(ServerLevel server, BlockPos pos) {
        if (!breaker.mayBreak(server, pos, BlockBreaker.Strength.STRONG)) {
            return false;
        }
        getNavigation().stop();
        if (breaker.work(server, pos, WastelandConfig.MIND_RATTLER_BREAK_TICKS.get(), 8)) {
            breaker.acted();
        }
        return true;
    }

    /** Puts a block of plating of the node, if it has any left and nothing stands there. */
    private boolean put(ServerLevel server, BlockPos pos) {
        var plating = MindRegistry.PLATING.get().defaultBlockState();
        if (wayBlocks >= WastelandConfig.MIND_RATTLER_WAY_BLOCKS.get() || !server.isLoaded(pos) || !server.getBlockState(pos).canBeReplaced()
                || !server.isUnobstructed(plating, pos, net.minecraft.world.phys.shapes.CollisionContext.empty())) {
            return false;
        }
        getNavigation().stop();
        getLookControl().setLookAt(Vec3.atCenterOf(pos));
        if (placeCooldown > 0) {
            return true;
        }
        server.setBlockAndUpdate(pos, plating);
        var sound = plating.getSoundType(server, pos, this);
        server.playSound(null, pos, sound.getPlaceSound(), getSoundSource(), (sound.getVolume() + 1.0f) / 2.0f, sound.getPitch() * 0.8f);
        swing(InteractionHand.MAIN_HAND);
        triggerAnim("action", "strike");
        wayBlocks++;
        placeCooldown = WastelandConfig.MIND_RATTLER_PLACE_TICKS.get();
        breaker.acted();
        return true;
    }

    private void walkTo(BlockPos pos, boolean jump) {
        getNavigation().stop();
        getMoveControl().setWantedPosition(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 1.0);
        if (jump && onGround()) {
            getJumpControl().jump();
        }
    }

    /** A player it cannot see but knows of: the nearest it would fight, within its reach. */
    @javax.annotation.Nullable
    private LivingEntity hiddenQuarry() {
        return level().getEntitiesOfClass(net.minecraft.world.entity.player.Player.class, getBoundingBox().inflate(range()), this::quarryFair).stream()
                .min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private boolean quarryFair(LivingEntity quarry) {
        return quarry.isAlive() && quarry instanceof net.minecraft.world.entity.player.Player && fair(quarry) && withinCombatPost(quarry);
    }

    /** The blocks of plating it has put. */
    public int wayBlocks() {
        return wayBlocks;
    }

    @Override
    public void remove(RemovalReason reason) {
        if (breaker != null && level() instanceof ServerLevel server) {
            breaker.stop(server);
        }
        super.remove(reason);
    }

    public boolean onRaid() {
        return raidTarget != null;
    }

    void sendOnRaid(BlockPos target, long until) {
        raidTarget = target.immutable();
        raidUntil = until;
        setTarget(null);
        getNavigation().stop();
    }

    private void advanceRaid(ServerLevel server) {
        if (!onRaid()) {
            return;
        }
        if (!WastelandConfig.MIND_RAIDS.get() || server.getGameTime() >= raidUntil || !MindRaids.occupied(server, raidTarget)) {
            raidTarget = null;
            restrictTo(post(), postRadius());
            setTarget(null);
            getNavigation().stop();
            return;
        }
        restrictTo(raidTarget, MindRaids.OCCUPANCY);
        if (getTarget() == null && useRaidFlight(raidTarget)) return;
        if (getTarget() == null && throughGate(server, raidTarget)) return;
        if (getTarget() == null && blockPosition().distSqr(raidTarget) > 64 && tickCount % 20 == 0) {
            Vec3 delta = Vec3.atBottomCenterOf(raidTarget).subtract(position());
            Vec3 step = position().add(delta.scale(Math.min(1, 18 / delta.length())));
            BlockPos at = BlockPos.containing(step);
            if (server.isLoaded(at)) {
                int y = server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ());
                getNavigation().moveTo(step.x, Math.abs(y - step.y) <= 10 ? y : step.y, step.z, 1.1);
            }
        }
    }

    protected boolean useRaidFlight(BlockPos destination) { return false; }

    /**
     * From stage III its base has walls. A closed gate is a wall to the pathfinder and opens only for a machine right at
     * it, so a way out of the walls (to a raid) or back in (home to its post) goes in two legs: to the gate on this side,
     * where it opens, then a few blocks past it on the other side. Returns whether it is on such a way now.
     */
    protected boolean throughGate(ServerLevel server, BlockPos destination) {
        MindComputerBlockEntity computer = MindGrowth.computer(server, this);
        if (computer == null) {
            return false;
        }
        // 2026-11-29: the walls of a base go round its computer in rings (an inner fence, the outer wall), each with gates. The
        // way goes through the gates of the rings between it and its destination, the next ring first (it used to take the
        // nearest gate of any ring and went to and fro at an inner gate, never out)
        BlockPos center = computer.getBlockPos();
        int mine = ring(blockPosition(), center), goal = ring(destination, center);
        if (mine == goal) {
            return false;
        }
        boolean inside = goal > mine;
        BlockPos gate = computer.gates(server).stream()
                .filter(pos -> inside ? ring(pos, center) >= mine - 1 && ring(pos, center) < goal : ring(pos, center) <= mine + 1 && ring(pos, center) > goal)
                .min(Comparator.<BlockPos>comparingInt(pos -> (ring(pos, center) + 1) / 3 * (inside ? 1 : -1))
                        .thenComparingDouble(pos -> pos.distSqr(blockPosition()))).orElse(null);
        if (gate == null) {
            return false;
        }
        // out of the walls: the side of the gate away from the computer
        int dx = gate.getX() - center.getX(), dz = gate.getZ() - center.getZ();
        net.minecraft.core.Direction out = Math.abs(dx) >= Math.abs(dz)
                ? (dx >= 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST)
                : (dz >= 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH);
        // through the middle of the gateway (five gates side by side), so that a wide machine passes
        java.util.Set<BlockPos> all = new java.util.HashSet<>(computer.gates(server));
        net.minecraft.core.Direction across = out.getClockWise();
        int left = 0, right = 0;
        while (all.contains(gate.relative(across, right + 1))) right++;
        while (all.contains(gate.relative(across, -(left + 1)))) left++;
        gate = gate.relative(across, (right - left) / 2);
        BlockPos near = gate.relative(inside ? out.getOpposite() : out, 1 + net.minecraft.util.Mth.floor(getBbWidth() / 2)),
                far = gate.relative(inside ? out : out.getOpposite(), 4 + net.minecraft.util.Mth.ceil(getBbWidth() / 2));
        BlockPos leg = horizontalDistanceTo(gate) > 1.3 + getBbWidth() / 2 ? near : far;
        gateTick = tickCount;
        if (tickCount % 10 == 0 || getNavigation().isDone()) {
            getNavigation().moveTo(leg.getX() + 0.5, leg.getY(), leg.getZ() + 0.5, 1.0);
        }
        return true;
    }

    /** Which ring round the computer a place is on: the larger of its two horizontal offsets. */
    private static int ring(BlockPos pos, BlockPos center) {
        return Math.max(Math.abs(pos.getX() - center.getX()), Math.abs(pos.getZ() - center.getZ()));
    }

    private double horizontalDistanceTo(BlockPos pos) {
        double x = getX() - (pos.getX() + 0.5), z = getZ() - (pos.getZ() + 0.5);
        return Math.sqrt(x * x + z * z);
    }

    @Override
    protected boolean withinCombatPost(LivingEntity target) {
        return onRaid() ? isWithinRestriction(target.blockPosition()) : super.withinCombatPost(target);
    }

    @Override
    protected boolean fair(LivingEntity target) {
        if (!onRaid()) {
            return !(target instanceof MindUnit) && super.fair(target);
        }
        return target != null && target.isAlive() && !(target instanceof MindUnit) && !RemainsEntity.isWreck(target)
                && (!(target instanceof net.minecraft.world.entity.player.Player) || com.projectrebirth.hostile.Gunnery.fair(target))
                && raidTarget.distToCenterSqr(target.position()) <= (double) MindRaids.OCCUPANCY * MindRaids.OCCUPANCY
                && distanceToSqr(target) <= range() * range();
    }

    @Override
    protected LivingEntity findNewTarget() {
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(range()),
                target -> target != this && fair(target) && distanceToSqr(target) <= range() * range()).stream()
                .sorted(Comparator.comparingDouble(this::distanceToSqr))
                .filter(target -> com.projectrebirth.hostile.Gunnery.heard(this, target) || getSensing().hasLineOfSight(target)).findFirst().orElse(null);
    }

    /**
     * 2026-11-29: machines of the mind pass through one another (to a player and the rest they stay solid); a squad in a
     * gateway used to jam on itself and stand there for good.
     */
    @Override
    public boolean canCollideWith(Entity other) {
        return !(other instanceof MindUnit) && super.canCollideWith(other);
    }

    @Override
    protected boolean ignoresDamageFrom(Entity attacker) {
        return attacker instanceof MindUnit;
    }

    @Override
    protected boolean closeCombat(LivingEntity target, double distance, boolean sees) {
        if (!sees || distance > shootingDistance()) {
            return false;
        }
        if (tickCount >= meleeCooldown && doHurtTarget(target)) {
            meleeCooldown = tickCount + WastelandConfig.MIND_RATTLER_INTERVAL.get();
            swing(InteractionHand.MAIN_HAND);
            triggerAnim("action", "strike");
            playSound(SoundEvents.IRON_GOLEM_ATTACK, 0.7f, 1.4f);
            rallyPack(target);
        }
        return true;
    }

    private void rallyPack(LivingEntity target) {
        for (MindRattlerEntity ally : level().getEntitiesOfClass(MindRattlerEntity.class, getBoundingBox().inflate(8.0),
                other -> other.getClass() == MindRattlerEntity.class && other != this && Objects.equals(node, other.node) && other.getTarget() == null && other.fair(target))) {
            ally.setTarget(target);
        }
    }

    @Override protected double range() { return WastelandConfig.MIND_RATTLER_RANGE.get(); }
    @Override protected int postRadius() { return WastelandConfig.MIND_RATTLER_RADIUS.get(); }
    @Override protected double shootingDistance() { return 1.8; }
    @Override protected boolean canShoot() { return false; }
    @Override protected double spread() { return 0; }
    @Override protected float bulletDamage() { return 0; }
    @Override protected int burst() { return 0; }
    @Override protected int shotInterval() { return 0; }
    @Override protected int burstPause() { return 0; }
    @Override protected int lockTicks() { return 0; }
    @Override protected Vec3 muzzle() { return getEyePosition(); }
    @Override protected float shotPitch() { return 1; }
    @Override protected void onShot() {}
    @Override protected RemainsEntity.Kind remainsKind() { return RemainsEntity.Kind.MIND_RATTLER; }

    @Override
    public UUID node() {
        return node;
    }

    @Override
    public void setNode(UUID node) {
        this.node = node;
    }

    @Override
    public void shutDown() {
        discard();
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (node != null) {
            tag.putUUID("Node", node);
        }
        if (raidTarget != null) {
            tag.putLong("RaidTarget", raidTarget.asLong());
            tag.putLong("RaidUntil", raidUntil);
        }
        tag.putInt("WayBlocks", wayBlocks);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        node = tag.hasUUID("Node") ? tag.getUUID("Node") : null;
        raidTarget = tag.contains("RaidTarget") ? BlockPos.of(tag.getLong("RaidTarget")) : null;
        raidUntil = tag.getLong("RaidUntil");
        wayBlocks = tag.getInt("WayBlocks");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> state.setAndContinue(walking(state) ? WALK : IDLE)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP).triggerableAnim("strike", STRIKE));
    }
}
