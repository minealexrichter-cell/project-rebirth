package com.projectrebirth.machinemind;

import com.projectrebirth.hostile.Gunnery;
import com.projectrebirth.hostile.RemainsEntity;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import com.projectrebirth.config.WastelandConfig;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;

/** The ranged units share the target and node lifecycle of the basic frame. */
public final class MindRangedEntity extends MindRattlerEntity {
    private final MindRangedKind kind;
    private int swordImpact;
    private int swordReady;

    public MindRangedEntity(EntityType<? extends Monster> type, Level level, MindRangedKind kind) {
        super(type, level);
        this.kind = kind;
        if (usesArrows() && !level.isClientSide) {
            prepareProjectileWeapon();
        }
    }

    private boolean usesArrows() {
        return kind == MindRangedKind.ARCHER || kind == MindRangedKind.CROSSBOW;
    }

    public InteractionHand weaponHand() {
        return kind == MindRangedKind.ARCHER ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
    }

    private ItemStack prepareProjectileWeapon() {
        boolean bow = kind == MindRangedKind.ARCHER;
        var item = bow ? Items.BOW : Items.CROSSBOW;
        EquipmentSlot slot = bow ? EquipmentSlot.OFFHAND : EquipmentSlot.MAINHAND;
        ItemStack stack = getItemBySlot(slot);
        if (!stack.is(item)) {
            stack = new ItemStack(item);
            setItemSlot(slot, stack);
        }
        setDropChance(slot, 0);
        return stack;
    }

    public MindRangedKind kind() {
        return kind;
    }

    @Override
    protected RemainsEntity.Kind remainsKind() {
        return switch (kind) {
            case ARCHER -> RemainsEntity.Kind.MIND_ARCHER;
            case CROSSBOW -> RemainsEntity.Kind.MIND_CROSSBOW;
            case RIFLE -> RemainsEntity.Kind.MIND_RIFLEMAN;
            case AUTOMATIC -> RemainsEntity.Kind.MIND_AUTOMATIC;
            case GATLING -> RemainsEntity.Kind.MIND_GATLING;
            case STRIDER -> RemainsEntity.Kind.MIND_STRIDER;
        };
    }

    /** Where its shots start (tests). */
    public Vec3 gunMuzzle() {
        return muzzle();
    }

    @Override
    protected Vec3 muzzle() {
        // the heavy's gatling is on its right arm (bone cannon_muzzle_gatling at x -10 px = 0.625 blocks to the right,
        // 20.5 px forward); its left hand holds the blade, where the shots used to come from
        double side = kind == MindRangedKind.GATLING ? 0.625 : kind == MindRangedKind.ARCHER ? -0.16 : 0.12;
        double length = switch (kind) {
            case ARCHER -> 0.58;
            case CROSSBOW -> 0.73;
            case RIFLE -> 1.45;
            case AUTOMATIC -> 1.11;
            case GATLING -> 1.28;
            case STRIDER -> 1.1;
        };
        return position().add(0, kind == MindRangedKind.GATLING ? 1.0 : 1.25, 0)
                .add(right().scale(side)).add(forward().scale(length));
    }

    @Override
    protected void applyConfig() {
        super.applyConfig();
        getAttribute(Attributes.ARMOR).setBaseValue(kind.settings().armor().get());
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.settings().health().get());
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(kind.settings().speed().get());
        if (kind == MindRangedKind.GATLING) {
            getAttribute(Attributes.ATTACK_DAMAGE).setBaseValue(WastelandConfig.MIND_GATLING_SWORD_DAMAGE.get());
            getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(0.75);
        }
    }

    @Override protected boolean canShoot() { return true; }
    @Override protected double range() { return kind.settings().range().get(); }
    @Override protected double shootingDistance() { return kind == MindRangedKind.GATLING ? 0 : range() * 0.75; }
    @Override protected double spread() { return kind.settings().spread().get(); }
    @Override protected float bulletDamage() { return kind.settings().damage().get().floatValue(); }
    @Override protected int burst() { return kind.settings().burst().get(); }
    @Override protected int shotInterval() { return kind.settings().interval().get(); }
    @Override protected int burstPause() { return kind.settings().pause().get(); }
    @Override protected int lockTicks() { return kind.settings().windup().get(); }

    @Override
    protected boolean closeCombat(LivingEntity target, double distance, boolean sees) {
        if (kind == MindRangedKind.GATLING && swingSword(target, distance, sees)) {
            return true;
        }
        return false;
    }

    private boolean swingSword(LivingEntity target, double distance, boolean sees) {
        double reach = WastelandConfig.MIND_GATLING_SWORD_REACH.get();
        if (swordImpact > 0) {
            if (tickCount >= swordImpact) {
                swordImpact = 0;
                if (sees && distance <= reach && fair(target)) {
                    doHurtTarget(target);
                }
            }
            return true;
        }
        if (sees && distance <= reach && tickCount >= swordReady) {
            swordImpact = tickCount + 10;
            swordReady = tickCount + 28;
            triggerAnim("action", "sword");
            return true;
        }
        return sees && distance <= reach;
    }

    @Override
    protected boolean withinCombatPost(LivingEntity target) {
        return kind == MindRangedKind.GATLING || super.withinCombatPost(target);
    }

    @Override
    protected boolean keepCombatPath(LivingEntity target, double distance, boolean sees) {
        if (kind == MindRangedKind.STRIDER && sees && distance < range() * 0.8) {
            getNavigation().stop();
            Vec3 toward = target.position().subtract(position()).multiply(1, 0, 1).normalize();
            int side = ((tickCount / 40 + getId()) & 1) == 0 ? 1 : -1;
            Vec3 flank = new Vec3(toward.z, 0, -toward.x).scale(side);
            if (isWithinRestriction(net.minecraft.core.BlockPos.containing(position().add(flank)))) {
                setYRot(getYHeadRot());
                getMoveControl().strafe(distance < 8 ? -0.35f : 0.12f, 0.9f * side);
            }
            return true;
        }
        if (kind == MindRangedKind.GATLING || !sees || distance >= range() * 0.30) {
            return false;
        }
        getNavigation().stop();
        Vec3 backwards = position().subtract(target.position()).multiply(1, 0, 1).normalize();
        if (isWithinRestriction(net.minecraft.core.BlockPos.containing(position().add(backwards)))) {
            setYRot(getYHeadRot());
            getMoveControl().strafe(-0.38f, 0);
        }
        return true;
    }

    @Override
    protected void fireAt(LivingEntity target) {
        if (kind == MindRangedKind.STRIDER) {
            Vec3 center = position().add(0, 1.82, 0).add(forward().scale(1.1));
            Gunnery.fire(this, center.add(right().scale(-0.69)), target, spread(), bulletDamage(),
                    range() + 4, shotPitch(), entity -> !(entity instanceof MindUnit), SoundSource.HOSTILE);
            Gunnery.fire(this, center.add(right().scale(0.69)), target, spread(), bulletDamage(),
                    range() + 4, shotPitch(), entity -> !(entity instanceof MindUnit), SoundSource.HOSTILE);
            return;
        }
        if (usesArrows()) {
            boolean crossbow = kind == MindRangedKind.CROSSBOW;
            ItemStack weapon = prepareProjectileWeapon();
            stopUsingItem();
            AbstractArrow arrow = ProjectileUtil.getMobArrow(this, new ItemStack(Items.ARROW), 1.0f, weapon);
            Vec3 origin = muzzle();
            arrow.setPos(origin.x, origin.y, origin.z);
            var aim = target.position().add(0, target.getBbHeight() / 3.0, 0).subtract(arrow.position());
            arrow.setBaseDamage(bulletDamage());
            arrow.shoot(aim.x, aim.y + aim.horizontalDistance() * (crossbow ? 0.12 : 0.19), aim.z,
                    crossbow ? 2.4f : 1.6f, (float) spread());
            level().addFreshEntity(arrow);
            playSound(crossbow ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.SKELETON_SHOOT, 1.0f, 1.0f);
        } else {
            Gunnery.fire(this, muzzle(), target, spread(), bulletDamage(), range() + 4, shotPitch(),
                    entity -> !(entity instanceof MindUnit), SoundSource.HOSTILE, this::suppress);
        }
    }

    private void suppress(LivingEntity victim) {
        int duration = WastelandConfig.MIND_SUPPRESSION_TICKS.get();
        if (kind == MindRangedKind.AUTOMATIC && duration > 0) {
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, duration, 0, false, false, false));
        }
    }

    @Override
    protected boolean windupEachBurst() {
        return kind == MindRangedKind.GATLING || kind == MindRangedKind.ARCHER || kind == MindRangedKind.CROSSBOW;
    }

    @Override
    protected void onWindup() {
        if (usesArrows()) {
            prepareProjectileWeapon();
            startUsingItem(weaponHand());
        }
        if (windupEachBurst()) {
            triggerAnim("action", "windup");
        }
    }

    @Override
    protected void onWindupInterrupted() {
        stopUsingItem();
    }

    @Override
    protected void onBurstFinished() {
        if (!windupEachBurst()) {
            triggerAnim("handling", "reload");
        }
    }

    @Override
    protected void onShot() {
        triggerAnim("action", "shot");
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        String prefix = "animation." + kind.id() + ".";
        RawAnimation idle = RawAnimation.begin().thenLoop(prefix + "idle");
        RawAnimation walk = RawAnimation.begin().thenLoop(prefix + "walk");
        RawAnimation shot = RawAnimation.begin().thenPlay(prefix + "shot");
        controllers.add(new AnimationController<>(this, "main", 4, state -> state.setAndContinue(walking(state) ? walk : idle)));
        var action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP).triggerableAnim("shot", shot);
        if (windupEachBurst()) {
            action.triggerableAnim("windup", RawAnimation.begin().thenPlay(prefix + "windup"));
        }
        if (kind == MindRangedKind.GATLING) {
            action.triggerableAnim("sword", RawAnimation.begin().thenPlay(prefix + "sword"));
        } else if (!windupEachBurst()) {
            controllers.add(new AnimationController<>(this, "handling", 0, state -> PlayState.STOP)
                    .triggerableAnim("reload", RawAnimation.begin().thenPlay(prefix + "reload")));
        }
        controllers.add(action);
    }
}
