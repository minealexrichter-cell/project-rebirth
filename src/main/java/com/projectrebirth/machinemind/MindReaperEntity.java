package com.projectrebirth.machinemind;

import com.projectrebirth.config.WastelandConfig;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/** The four-bladed assault frame charges with folded blades and engages with three melee patterns. */
public final class MindReaperEntity extends MindRattlerEntity {
    @Override
    protected com.projectrebirth.hostile.RemainsEntity.Kind remainsKind() {
        return com.projectrebirth.hostile.RemainsEntity.Kind.MIND_REAPER;
    }

    private enum Attack {
        SWEEP("sweep", 22, 7),
        FLURRY("flurry", 45, 6, 16, 26, 36),
        CROSS_STRIKE("cross_strike", 21, 9),
        CHARGE_STAB("charge_stab", 13, 3);

        final String animation;
        final int duration;
        final int[] contacts;

        Attack(String animation, int duration, int... contacts) {
            this.animation = animation;
            this.duration = duration;
            this.contacts = contacts;
        }
    }

    private static final Attack[] MELEE = {Attack.SWEEP, Attack.FLURRY, Attack.CROSS_STRIKE};
    private static final double SWEEP_EXTENSION = 0.95;
    private int nextSweep;
    private int attackStart;
    private int contact;
    private int sequence;
    private Attack attack;
    private static final int CHARGE_WINDUP = 8;
    private static final int CHARGE_TICKS = 20;
    private int nextCharge;
    private int chargeStart;
    private int chargeEnd;
    private Vec3 chargeDirection = Vec3.ZERO;

    public MindReaperEntity(EntityType<? extends Monster> type, Level level) {
        super(type, level);
    }

    @Override
    protected void applyConfig() {
        super.applyConfig();
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(WastelandConfig.MIND_REAPER_HEALTH.get());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(WastelandConfig.MIND_REAPER_SPEED.get());
        getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(WastelandConfig.MIND_REAPER_DAMAGE.get());
        getAttribute(Attributes.ARMOR).setBaseValue(8);
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.45);
    }

    @Override
    protected double shootingDistance() {
        return WastelandConfig.MIND_REAPER_REACH.get();
    }

    @Override
    protected boolean closeCombat(LivingEntity target, double distance, boolean sees) {
        if (chargeEnd != 0) {
            return runCharge(target);
        }
        if (attack != null) {
            if (attack != Attack.CHARGE_STAB) {
                face(directionTo(target));
            }
            int elapsed = tickCount - attackStart;
            if (contact < attack.contacts.length && elapsed >= attack.contacts[contact]) {
                strike(target, attack);
                contact++;
            }
            if (elapsed >= attack.duration) {
                attack = null;
            }
            return true;
        }
        if (!sees) {
            return false;
        }
        Attack next = MELEE[sequence];
        if (distance > reach(next)) {
            if (onGround() && distance <= 14 && Math.abs(target.getY() - getY()) < 1.25 && tickCount >= nextCharge) {
                chargeDirection = directionTo(target);
                face(chargeDirection);
                chargeStart = tickCount + CHARGE_WINDUP;
                chargeEnd = chargeStart + CHARGE_TICKS;
                nextCharge = tickCount + 58;
                setDeltaMovement(0, getDeltaMovement().y, 0);
                triggerAnim("action", "charge_ready");
                return true;
            }
            return false;
        }
        if (tickCount >= nextSweep) {
            face(directionTo(target));
            beginAttack(next);
            sequence = (sequence + 1) % MELEE.length;
        }
        return true;
    }

    private void beginAttack(Attack next) {
        attack = next;
        attackStart = tickCount;
        contact = 0;
        nextSweep = tickCount + Math.max(next.duration, WastelandConfig.MIND_REAPER_INTERVAL.get());
        triggerAnim("action", next.animation);
    }

    private double reach(Attack pattern) {
        return shootingDistance() + (pattern == Attack.SWEEP ? SWEEP_EXTENSION : 0);
    }

    private Vec3 directionTo(LivingEntity target) {
        return target.position().subtract(position()).multiply(1, 0, 1).normalize();
    }

    private void face(Vec3 direction) {
        if (direction.lengthSqr() > 1.0e-4) {
            float yaw = (float) Math.toDegrees(Math.atan2(-direction.x, direction.z));
            setYRot(yaw);
            yBodyRot = yaw;
            yHeadRot = yaw;
        }
    }

    private boolean runCharge(LivingEntity target) {
        if (tickCount < chargeStart) {
            chargeDirection = directionTo(target);
            face(chargeDirection);
            return true;
        }
        if (tickCount == chargeStart) {
            triggerAnim("action", "charge_run");
        }
        face(chargeDirection);
        Vec3 ahead = chargeDirection.scale(0.85);
        var reach = getBoundingBox().expandTowards(ahead).inflate(0.18);
        boolean targetAhead = reach.intersects(target.getBoundingBox()) && fair(target) && hasLineOfSight(target)
                && chargeDirection.dot(directionTo(target)) >= 0;
        if (targetAhead || tickCount >= chargeEnd || horizontalCollision) {
            stopCharge();
            beginAttack(Attack.CHARGE_STAB);
            return true;
        }
        setDeltaMovement(ahead.x, getDeltaMovement().y, ahead.z);
        hasImpulse = true;
        return true;
    }

    private void stopCharge() {
        chargeEnd = 0;
        setDeltaMovement(0, getDeltaMovement().y, 0);
    }

    @Override
    protected void onWindupInterrupted() {
        if (chargeEnd != 0) {
            stopCharge();
        }
        attack = null;
    }

    private void strike(LivingEntity target, Attack strike) {
        double reach = reach(strike);
        if (strike == Attack.FLURRY || strike == Attack.CHARGE_STAB) {
            Vec3 direction = directionTo(target);
            if (fair(target) && distanceToSqr(target) <= reach * reach && forward().dot(direction) >= 0.35
                    && hasLineOfSight(target)) {
                boolean hit = doHurtTarget(target);
                if (hit && strike == Attack.CHARGE_STAB) {
                    target.knockback(0.8, -direction.x, -direction.z);
                }
            }
            return;
        }
        Vec3 front = forward();
        for (LivingEntity enemy : level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(reach),
                other -> other != this && fair(other) && distanceToSqr(other) <= reach * reach && hasLineOfSight(other))) {
            Vec3 direction = enemy.position().subtract(position()).multiply(1, 0, 1).normalize();
            if (strike == Attack.SWEEP || front.dot(direction) >= 0.35) {
                if (doHurtTarget(enemy) && strike == Attack.CROSS_STRIKE) {
                    enemy.knockback(0.85, -direction.x, -direction.z);
                }
            }
        }
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        RawAnimation idle = RawAnimation.begin().thenLoop("animation.mind_reaper.idle");
        RawAnimation walk = RawAnimation.begin().thenLoop("animation.mind_reaper.walk");
        controllers.add(new AnimationController<>(this, "main", 4, state -> state.setAndContinue(walking(state) ? walk : idle)));
        controllers.add(new AnimationController<>(this, "action", 0, state -> PlayState.STOP)
                .triggerableAnim("sweep", RawAnimation.begin().thenPlay("animation.mind_reaper.sweep"))
                .triggerableAnim("charge_ready", RawAnimation.begin().thenPlay("animation.mind_reaper.charge_ready"))
                .triggerableAnim("charge_run", RawAnimation.begin().thenPlay("animation.mind_reaper.charge_run"))
                .triggerableAnim("flurry", RawAnimation.begin().thenPlay("animation.mind_reaper.flurry"))
                .triggerableAnim("cross_strike", RawAnimation.begin().thenPlay("animation.mind_reaper.cross_strike"))
                .triggerableAnim("charge_stab", RawAnimation.begin().thenPlay("animation.mind_reaper.charge_stab")));
    }
}
