package com.projectrebirth.hostile;

import com.projectrebirth.config.RebirthConfig;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.animation.AnimationController;
import software.bernie.geckolib.animation.PlayState;
import software.bernie.geckolib.animation.RawAnimation;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * A mutant of the contaminated lands (1.6.0, part B3c): the mutated hound, the glowing ghoul and the brute. One shared body:
 * it wanders, goes for players and fights in melee; each kind sets its numbers from the config ([hostile.mutants]) and its
 * own touches. They do not spawn by the vanilla rules: {@link MutantSpawner} brings them to contaminated places.
 */
public abstract class MutantEntity extends Monster implements GeoEntity {
    private final AnimatableInstanceCache cache = GeckoLibUtil.createInstanceCache(this);
    private final RawAnimation idle, walk, attack;
    private final String name;
    private boolean configured;
    @javax.annotation.Nullable
    private BlockBreaker breaker;
    @javax.annotation.Nullable
    private net.minecraft.world.entity.LivingEntity chase;
    private int chaseUntil;

    protected MutantEntity(EntityType<? extends Monster> type, Level level, String name) {
        super(type, level);
        this.name = name;
        this.idle = RawAnimation.begin().thenLoop("animation." + name + ".idle");
        this.walk = RawAnimation.begin().thenLoop("animation." + name + ".walk");
        this.attack = RawAnimation.begin().thenPlay("animation." + name + ".attack");
    }

    /** The looping animation now (1.9.0: a kind may have its own, burrowed or swimming). */
    protected RawAnimation mainAnimation(boolean moving) {
        return moving ? walk : idle;
    }

    /** The species config of a mutant of block D (null for the older ones). */
    protected RebirthConfig.MutantStats species() {
        return RebirthConfig.MUTANT_SPECIES.get(name);
    }

    /** Health, damage and speed of a mutant of block D from its config. */
    protected void applySpeciesConfig() {
        RebirthConfig.MutantStats stats = species();
        if (stats != null) {
            getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(stats.health().get());
            getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE).setBaseValue(stats.damage().get());
            getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED).setBaseValue(stats.speed().get());
        }
    }

    /** The kind's own one-shot animations besides "attack", played with triggerAnim("action", name). */
    protected java.util.List<String> extraAnimations() {
        return java.util.List.of();
    }

    /** How much it counts for the limits of mutants: 1, a rat of a swarm a part (1.9.0, block D). */
    public float populationWeight() {
        return 1.0f;
    }

    /** Health, damage and speed from the config. */
    protected abstract void applyConfig();

    /** How fast it runs at its target, times its speed. */
    protected double chaseSpeed() {
        return 1.0;
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, meleeGoal());
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.8));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0f));
        goalSelector.addGoal(7, new RandomLookAroundGoal(this));
        var hurtBy = new HurtByTargetGoal(this).setAlertOthers();
        var players = new HearingGoal();
        if (BlockBreaker.strength(getType()) != BlockBreaker.Strength.NONE && RebirthConfig.SERVER_SPEC.isLoaded()) {
            // 2026-11-29, owner's change: a mutant that breaks its way keeps after a player who hides behind a wall
            // (seen first or the one who hit it)
            players.setUnseenMemoryTicks(RebirthConfig.MUTANT_BREAK_MEMORY.get() * 20);
            hurtBy.setUnseenMemoryTicks(RebirthConfig.MUTANT_BREAK_MEMORY.get() * 20);
        }
        targetSelector.addGoal(1, hurtBy);
        targetSelector.addGoal(2, players);
        // 1.9.0, block C: they are beasts of the Wasteland: villagers, animals and machines are prey too, and they keep from fire
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, net.minecraft.world.entity.LivingEntity.class, 10, true, false, MutantEntity::isPrey));
        goalSelector.addGoal(1, new FleeFireGoal(this));
    }

    /**
     * 2026-11-29, owner's change: a mutant goes for a player it sees, or one it hears through walls within
     * [hostile.hearing] mutants blocks (the lore: they come to the noise).
     */
    private class HearingGoal extends NearestAttackableTargetGoal<Player> {
        HearingGoal() {
            super(MutantEntity.this, Player.class, 10, false, false, null);
            targetConditions = net.minecraft.world.entity.ai.targeting.TargetingConditions.forCombat().range(getFollowDistance())
                    .ignoreLineOfSight().selector(MutantEntity.this::noticed);
        }
    }

    /** Whether it notices a player: by sight, or by noise within its hearing. */
    protected boolean noticed(net.minecraft.world.entity.LivingEntity player) {
        if (getSensing().hasLineOfSight(player)) {
            return true;
        }
        int hearing = RebirthConfig.SERVER_SPEC.isLoaded() ? RebirthConfig.MUTANT_HEARING.get() : 16;
        return hearing > 0 && distanceToSqr(player) <= (double) hearing * hearing;
    }

    protected MeleeAttackGoal meleeGoal() {
        return new MeleeAttackGoal(this, chaseSpeed(), false);
    }

    /** Tag of further creatures mutants go for (the wanderers and the robots of the machine mind of later blocks). */
    public static final net.minecraft.tags.TagKey<EntityType<?>> PREY = net.minecraft.tags.TagKey.create(net.minecraft.core.registries.Registries.ENTITY_TYPE,
            com.projectrebirth.ProjectRebirth.id("mutant_prey"));

    /**
     * 1.10.0, block G: a shot was heard: mutants within the radius that hunt nobody now go for the shooter (the lore: they come
     * to the noise). Server only.
     */
    public static void hearShot(Player shooter, double radius) {
        for (MutantEntity mutant : shooter.level().getEntitiesOfClass(MutantEntity.class, shooter.getBoundingBox().inflate(radius),
                mutant -> mutant.isAlive() && mutant.getTarget() == null && !mutant.isNoAi() && mutant.distanceToSqr(shooter) <= radius * radius)) {
            mutant.setTarget(shooter);
        }
    }

    /** What mutants hunt besides players: villagers, animals, garrison machines and the tag projectrebirth:mutant_prey. */
    public static boolean isPrey(net.minecraft.world.entity.LivingEntity target) {
        if (target instanceof MutantEntity || !target.isAlive() || RebirthConfig.SERVER_SPEC.isLoaded() && !RebirthConfig.MUTANTS_HUNT.get()) {
            return false;
        }
        return target instanceof net.minecraft.world.entity.npc.AbstractVillager || target instanceof net.minecraft.world.entity.animal.Animal
                || target instanceof com.projectrebirth.garrison.GarrisonMachine || target.getType().is(PREY);
    }

    public static boolean enabled() {
        return !RebirthConfig.SERVER_SPEC.isLoaded() || (RebirthConfig.HOSTILE_ENABLED.get() && RebirthConfig.MUTANTS_ENABLED.get());
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!configured) {
            configured = true;
            boolean fresh = getHealth() >= getMaxHealth();
            if (RebirthConfig.SERVER_SPEC.isLoaded()) {
                applyConfig();
            }
            if (fresh) {
                setHealth(getMaxHealth());
            }
        }
        if (level() instanceof net.minecraft.server.level.ServerLevel server) {
            breakWay(server);
        }
    }

    /** How strong a breaker of blocks this kind is (the entity tags projectrebirth:breaks_weak_blocks and breaks_strong_blocks). */
    protected BlockBreaker.Strength breakStrength() {
        return BlockBreaker.strength(getType());
    }

    /** Its strike animation for a blow at a block (2026-11-29: the breaking is seen). */
    protected String breakAnimation() {
        return "attack";
    }

    /** How a strong mutant smashes a wall: the face it strikes at once and the most blows it takes (null: block by block). */
    public record Smash(int width, int height, int maxBlows) {
    }

    @javax.annotation.Nullable
    protected Smash smash() {
        return null;
    }

    /**
     * 2026-11-29, owner's change: a mutant held up on the way to its target by a wall, a door or a window breaks through it.
     * The weak ones break only the weak blocks; the brute and the behemoth almost anything but the hard blocks.
     */
    private void breakWay(net.minecraft.server.level.ServerLevel server) {
        BlockBreaker.Strength strength = breakStrength();
        if (strength == BlockBreaker.Strength.NONE) {
            return;
        }
        if (breaker == null) {
            breaker = new BlockBreaker(this).onBlow(() -> triggerAnim("action", breakAnimation()));
        }
        net.minecraft.world.entity.LivingEntity target = getTarget();
        if (RebirthConfig.SERVER_SPEC.isLoaded() && RebirthConfig.MUTANT_BREAKS.get()) {
            // it keeps after the one it chases for memorySeconds since it last saw it, even if the targeting of the game lets go
            // behind a wall (found in the game: a ghoul at a window forgot the player in a few seconds)
            if (target != null) {
                if (target != chase || getSensing().hasLineOfSight(target)) {
                    chaseUntil = tickCount + RebirthConfig.MUTANT_BREAK_MEMORY.get() * 20;
                }
                chase = target;
            } else if (chase != null && chase.isAlive() && tickCount < chaseUntil && distanceToSqr(chase) <= 32 * 32 && canAttack(chase)
                    && !(chase instanceof Player player && (player.isCreative() || player.isSpectator()))) {
                setTarget(chase);
                target = chase;
            } else {
                chase = null;
            }
        }
        if (target == null || !target.isAlive() || !RebirthConfig.SERVER_SPEC.isLoaded() || !RebirthConfig.MUTANT_BREAKS.get()
                || distanceToSqr(target) > 32 * 32 || isWithinMeleeAttackRange(target)) {
            breaker.reset(server);
            return;
        }
        if (!breaker.stuck(target.position())) {
            return;
        }
        net.minecraft.core.Direction side = BlockBreaker.towards(this, target.position());
        net.minecraft.core.BlockPos block = breaker.obstacle(server, side, strength);
        if (block == null) {
            net.minecraft.core.Direction other = BlockBreaker.aside(this, target.position(), side);
            block = other == null ? null : breaker.obstacle(server, other, strength);
        }
        if (block == null) {
            breaker.stop(server);
            return;
        }
        getNavigation().stop();
        Smash smash = smash();
        if (smash != null) {
            // the brute and the butcher strike the whole face of the wall before them at once
            java.util.List<net.minecraft.core.BlockPos> cells = breaker.face(server, side, strength, smash.width(), smash.height());
            if (cells.isEmpty()) {
                net.minecraft.core.Direction other = BlockBreaker.aside(this, target.position(), side);
                cells = other == null ? cells : breaker.face(server, other, strength, smash.width(), smash.height());
            }
            if (cells.isEmpty()) {
                breaker.stop(server);
                return;
            }
            float hardest = 0;
            for (var pos : cells) {
                hardest = Math.max(hardest, server.getBlockState(pos).getDestroySpeed(server, pos));
            }
            int blows = smash.maxBlows() <= 1 ? 1
                    : net.minecraft.util.Mth.clamp(net.minecraft.util.Mth.ceil(hardest / RebirthConfig.MUTANT_HARDNESS_PER_BLOW.get()), 1, smash.maxBlows());
            if (breaker.smash(server, cells, blows, RebirthConfig.MUTANT_SMASH_TICKS.get())) {
                breaker.acted();
            }
            return;
        }
        int ticks = RebirthConfig.MUTANT_BREAK_TICKS.get();
        if (strength == BlockBreaker.Strength.STRONG) {
            ticks = Math.max(1, (int) Math.round(ticks / RebirthConfig.MUTANT_STRONG_BREAK_SPEED.get()));
        }
        if (breaker.work(server, block, ticks, 10)) {
            breaker.acted();
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (breaker != null && level() instanceof net.minecraft.server.level.ServerLevel server) {
            breaker.stop(server);
        }
        super.remove(reason);
    }

    @Override
    public boolean doHurtTarget(Entity target) {
        triggerAnim("action", "attack");
        return dealMeleeDamage(target);
    }

    protected boolean dealMeleeDamage(Entity target) {
        return super.doHurtTarget(target);
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        configured = false;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(this, "main", 4, state -> state.setAndContinue(mainAnimation(state.isMoving()))));
        AnimationController<MutantEntity> action = new AnimationController<>(this, "action", 0, state -> PlayState.STOP);
        action.triggerableAnim("attack", attack);
        for (String extra : extraAnimations()) {
            String id = "animation." + name + "." + extra;
            action.triggerableAnim(extra, extra.equals("charge") ? RawAnimation.begin().thenPlayXTimes(id, 4) : RawAnimation.begin().thenPlay(id));
        }
        controllers.add(action);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return cache;
    }
}
