package com.projectrebirth.hostile;

import com.projectrebirth.config.WastelandConfig;
import com.projectrebirth.factions.FactionService;

import java.util.EnumSet;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.RawAnimation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;

/** A slow, roaming mutant. Only rooted trunks with a natural canopy can be felled. */
public final class BehemothEntity extends MutantEntity {
    private final ServerBossEvent bar = new ServerBossEvent(getType().getDescription(),
            BossEvent.BossBarColor.GREEN, BossEvent.BossBarOverlay.NOTCHED_10);

    public BehemothEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level, "behemoth");
        xpReward = 40;
    }

    // 2026-11-29, owner's change: smaller (was 3.25, about 8.5 blocks tall; now about 5.9)
    public static final float MODEL_SCALE = 2.25f;
    private static final int CALM = 0, ROARING = 1, FRENZIED = 2;
    private static final int ROAR_TICKS = 52;
    private static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(BehemothEntity.class, EntityDataSerializers.INT);
    private static final RawAnimation ROAR = RawAnimation.begin().thenPlayAndHold("animation.behemoth.phase_roar");
    private static final RawAnimation HUNT = RawAnimation.begin().thenLoop("animation.behemoth.hunt");
    private int roarRemaining;

    private enum Strike {
        // 2026-11-29: the ticks of the hits of the reworked clips (longer wind-ups for a heavy body)
        SWEEP("attack", 10), RAKE("rake", 10), SLAM("slam", 14),
        POUNCE("pounce", 8), BACKHAND("backhand", 6);
        final String clip;
        final int impactTick;
        Strike(String clip, int impactTick) {
            this.clip = clip;
            this.impactTick = impactTick;
        }
    }

    private static final Strike[] HEAVY_BLOWS = {Strike.SWEEP, Strike.RAKE, Strike.SLAM};
    private static final Strike[] FRENZY_BLOWS = {Strike.BACKHAND, Strike.POUNCE, Strike.RAKE, Strike.SLAM};

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, CALM);
    }

    @Override
    protected RawAnimation mainAnimation(boolean moving) {
        return switch (entityData.get(PHASE)) {
            case ROARING -> ROAR;
            case FRENZIED -> moving ? HUNT : super.mainAnimation(false);
            default -> super.mainAnimation(moving);
        };
    }

    @Override
    protected java.util.List<String> extraAnimations() {
        return java.util.List.of("rake", "slam", "pounce", "backhand");
    }

    /** 2026-11-29, owner's change: one slam brings down the whole wall before it, as wide and as high as its body. */
    @Override
    protected Smash smash() {
        return new Smash(net.minecraft.util.Mth.ceil(getBbWidth()), net.minecraft.util.Mth.ceil(getBbHeight()), 1);
    }

    @Override
    protected String breakAnimation() {
        return "slam";
    }

    @Override
    protected void registerGoals() {
        super.registerGoals();
        goalSelector.addGoal(1, new Goal() {
            { setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK, Flag.JUMP)); }
            @Override public boolean canUse() { return entityData.get(PHASE) == ROARING; }
            @Override public void start() { getNavigation().stop(); }
        });
    }

    @Override
    protected MeleeAttackGoal meleeGoal() {
        return new MeleeAttackGoal(this, chaseSpeed(), false) {
            private int nextStrike;
            private int nextLeap;
            private LivingEntity intendedTarget;
            private Strike pending;
            private int impactAt;

            @Override
            public boolean canContinueToUse() {
                LivingEntity target = getTarget();
                // A large body can finish its path several ticks before the strike connects.
                return super.canContinueToUse() || target != null && canAttack(target)
                        && isWithinRestriction(target.blockPosition()) && isWithinMeleeAttackRange(target)
                        && getSensing().hasLineOfSight(target);
            }

            @Override
            protected int getAttackInterval() {
                return entityData.get(PHASE) == FRENZIED ? 20 : 28;
            }

            @Override
            protected void checkAndPerformAttack(LivingEntity target) {
                if (entityData.get(PHASE) == ROARING) return;
                if (pending != null) {
                    if (tickCount < impactAt) return;
                    if (target == intendedTarget && target.isAlive() && isWithinMeleeAttackRange(target)
                            && getSensing().hasLineOfSight(target)) {
                        swing(InteractionHand.MAIN_HAND);
                        // owner's change: every blow throws back a little, the backhand more (was only the backhand, 1.1)
                        if (dealMeleeDamage(target)) {
                            target.knockback(pending == Strike.BACKHAND ? 0.8 : 0.5, getX()-target.getX(), getZ()-target.getZ());
                        }
                    }
                    pending = null;
                    intendedTarget = null;
                    return;
                }

                boolean frenzy = entityData.get(PHASE) == FRENZIED;
                boolean canLeap = frenzy && onGround() && tickCount >= nextLeap;
                boolean gap = canLeap && !isWithinMeleeAttackRange(target) && distanceToSqr(target) <= 36
                        && Math.abs(getY()-target.getY()) < 1.6 && getSensing().hasLineOfSight(target);
                if (!canPerformAttack(target) && !(gap && isTimeToAttack())) return;
                Strike[] strikes = frenzy ? FRENZY_BLOWS : HEAVY_BLOWS;
                pending = gap ? Strike.POUNCE : strikes[nextStrike++ % strikes.length];
                if (pending == Strike.POUNCE && !canLeap) pending = Strike.BACKHAND;
                if (pending == Strike.POUNCE) {
                    nextLeap = tickCount + 38;
                    Vec3 toward = target.position().subtract(position()).multiply(1,0,1).normalize();
                    double distance = Math.min(.83, distanceTo(target) * .145);
                    setDeltaMovement(toward.scale(distance).add(0,.32,0));
                    hasImpulse = true;
                }
                intendedTarget = target;
                impactAt = tickCount + pending.impactTick;
                resetAttackCooldown();
                triggerAnim("action", pending.clip);
            }

            @Override
            public void stop() {
                intendedTarget = null;
                pending = null;
                super.stop();
            }
        };
    }

    private void applyPhaseMovement() {
        boolean frenzy = entityData.get(PHASE) == FRENZIED;
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(frenzy ? WastelandConfig.BEHEMOTH_FRENZY_SPEED.get() : WastelandConfig.BEHEMOTH_SPEED.get());
        getAttribute(Attributes.STEP_HEIGHT).setBaseValue(frenzy ? 1.8 : 1.3);
    }

    private void updatePhase() {
        int phase = entityData.get(PHASE);
        if (phase == CALM && getHealth() <= getMaxHealth() * .5f) {
            entityData.set(PHASE, ROARING);
            roarRemaining = ROAR_TICKS;
            stopTriggeredAnim("action", null);
            getNavigation().stop();
            setDeltaMovement(0, getDeltaMovement().y, 0);
        } else if (phase == ROARING) {
            if (--roarRemaining == ROAR_TICKS - 16) playSound(SoundEvents.WARDEN_ROAR, 3, .73f);
            if (roarRemaining <= 0) {
                entityData.set(PHASE, FRENZIED);
                applyPhaseMovement();
            }
        }
        bar.setColor(entityData.get(PHASE) == CALM ? BossEvent.BossBarColor.GREEN : BossEvent.BossBarColor.RED);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("ButcherPhase", entityData.get(PHASE));
        tag.putInt("ButcherRoarTicks", roarRemaining);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(PHASE, Math.clamp(tag.getInt("ButcherPhase"), CALM, FRENZIED));
        roarRemaining = Math.clamp(tag.getInt("ButcherRoarTicks"), 0, ROAR_TICKS);
    }

    @Override
    protected void applyConfig() {
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(WastelandConfig.BEHEMOTH_HEALTH.get());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(WastelandConfig.BEHEMOTH_DAMAGE.get());
        applyPhaseMovement();
        getAttribute(Attributes.ARMOR).setBaseValue(10);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);

    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        updatePhase();
        bar.setProgress(getHealth() / getMaxHealth());
        if (entityData.get(PHASE) == ROARING) return;
        if (!(level() instanceof ServerLevel level) || tickCount % 12 != 0 || !onGround()) return;
        if (getDeltaMovement().horizontalDistanceSqr() > 0.002) {
            playSound(SoundEvents.WARDEN_STEP, 3, 0.53f);
            level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.15, getZ(), 14, 1.1, 0.08, 1.1, 0.03);
        }
        if (level.getGameRules().getBoolean(GameRules.RULE_MOBGRIEFING) && (horizontalCollision || !getNavigation().isDone())) {
            var look = getLookAngle().multiply(1, 0, 1).normalize();
            BlockPos front = BlockPos.containing(position().add(look.scale(2)));
            for (BlockPos log : BlockPos.betweenClosed(front.offset(-1, 0, -1), front.offset(1, 2, 1))) {
                if (fellTree(level, log)) break;
            }
        }
    }

    public static boolean fellTree(ServerLevel level, BlockPos candidate) {
        if (!level.isLoaded(candidate) || !level.getBlockState(candidate).is(BlockTags.LOGS)) return false;
        BlockPos root = candidate.immutable();
        for (int i = 0; i < 6 && level.getBlockState(root.below()).is(BlockTags.LOGS); i++) root = root.below();
        if (!level.getBlockState(root.below()).is(BlockTags.DIRT)
                || FactionService.territoryAt(level.getServer(), level, root).isPresent() || nearShelter(level, root)) return false;
        BlockPos crown = root;
        while (crown.getY() - root.getY() < 13 && level.getBlockState(crown).is(BlockTags.LOGS)) crown = crown.above();
        if (crown.getY() - root.getY() < 3) return false;
        boolean leaves = false;
        for (BlockPos pos : BlockPos.betweenClosed(crown.offset(-2, -1, -2), crown.offset(2, 1, 2))) {
            if (!level.isLoaded(pos)) continue;
            var state = level.getBlockState(pos);
            if (state.is(BlockTags.LEAVES) && state.hasProperty(BlockStateProperties.PERSISTENT)
                    && !state.getValue(BlockStateProperties.PERSISTENT)) {
                leaves = true;
                break;
            }
        }
        if (!leaves) return false;
        for (BlockPos log = root; log.getY() < crown.getY(); log = log.above()) level.destroyBlock(log, true);
        return true;
    }

    private static boolean nearShelter(ServerLevel level, BlockPos root) {
        var shelters = com.projectrebirth.shelter.Shelters.find(level);
        if (shelters == null) return false;
        for (long pos : shelters.unitPositions()) {
            if (BlockPos.of(pos).distSqr(root) <= 24 * 24) return true;
        }
        return false;
    }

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
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        if (dead || isRemoved()) return;
        super.die(source);
        if (dead && !level().isClientSide && enabled()) {
            RemainsEntity.leave(this, RemainsEntity.Kind.BEHEMOTH);
            discard();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        bar.removeAllPlayers();
        super.remove(reason);
    }
}
