package com.projectrebirth.machinemind;

import java.util.Comparator;
import java.util.Objects;
import java.util.UUID;

import com.projectrebirth.config.WastelandConfig;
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
        var area = computer.baseArea(server);
        boolean inside = area.isInside(new BlockPos(blockPosition().getX(), area.minY(), blockPosition().getZ()));
        boolean there = area.isInside(new BlockPos(destination.getX(), area.minY(), destination.getZ()));
        if (inside == there) {
            return false;
        }
        BlockPos gate = computer.gates(server).stream().min(Comparator.comparingDouble(pos -> pos.distSqr(blockPosition()))).orElse(null);
        if (gate == null) {
            return false;
        }
        // out of the walls: the side of the gate away from the computer
        BlockPos center = computer.getBlockPos();
        int dx = gate.getX() - center.getX(), dz = gate.getZ() - center.getZ();
        net.minecraft.core.Direction out = Math.abs(dx) >= Math.abs(dz)
                ? (dx >= 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST)
                : (dz >= 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH);
        BlockPos near = gate.relative(inside ? out.getOpposite() : out, 1), far = gate.relative(inside ? out : out.getOpposite(), 4);
        BlockPos leg = horizontalDistanceTo(gate) > 1.6 ? near : far;
        if (tickCount % 10 == 0 || getNavigation().isDone()) {
            getNavigation().moveTo(leg.getX() + 0.5, leg.getY(), leg.getZ() + 0.5, 1.0);
        }
        return true;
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
                .filter(target -> getSensing().hasLineOfSight(target)).findFirst().orElse(null);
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        node = tag.hasUUID("Node") ? tag.getUUID("Node") : null;
        raidTarget = tag.contains("RaidTarget") ? BlockPos.of(tag.getLong("RaidTarget")) : null;
        raidUntil = tag.getLong("RaidUntil");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> state.setAndContinue(walking(state) ? WALK : IDLE)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP).triggerableAnim("strike", STRIKE));
    }
}
