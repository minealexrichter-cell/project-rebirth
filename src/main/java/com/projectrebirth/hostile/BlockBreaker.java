package com.projectrebirth.hostile;

import javax.annotation.Nullable;

import com.projectrebirth.ProjectRebirth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.CommonHooks;

/**
 * 1.9.0, owner's change (2026-11-29): a creature that breaks its way to its target (mutants, the Rattler of the machine mind).
 * What it may break is in the data: every breaker breaks the weak blocks of {@code projectrebirth:weak_blocks} (glass, wooden
 * doors, fences, leaves...), a strong one (the entity tag {@code projectrebirth:breaks_strong_blocks}) almost every block
 * besides the hard ones of {@code projectrebirth:break_proof} (obsidian, iron blocks, the walls of a node...). Nothing
 * unbreakable or as blast-proof as obsidian goes, and the game rule mobGriefing (and the events of other mods) is kept.
 * One instance per creature: it works at one block at a time, with the cracks a player sees, and forgets it when told to stop.
 */
public final class BlockBreaker {
    public static final TagKey<Block> WEAK_BLOCKS = TagKey.create(Registries.BLOCK, ProjectRebirth.id("weak_blocks"));
    public static final TagKey<Block> BREAK_PROOF = TagKey.create(Registries.BLOCK, ProjectRebirth.id("break_proof"));
    public static final TagKey<EntityType<?>> WEAK_BREAKERS = TagKey.create(Registries.ENTITY_TYPE, ProjectRebirth.id("breaks_weak_blocks"));
    public static final TagKey<EntityType<?>> STRONG_BREAKERS = TagKey.create(Registries.ENTITY_TYPE, ProjectRebirth.id("breaks_strong_blocks"));
    /** Blast resistance from which a block is never broken (obsidian and reinforced deepslate have 1200). */
    private static final float PROOF_RESISTANCE = 600.0f;

    public enum Strength { NONE, WEAK, STRONG }

    private final Mob mob;
    @Nullable
    private BlockPos at;
    private int progress;
    private int stage = -1;
    @Nullable
    private Vec3 lastSpot;
    private int still;
    private int active;
    private double best = Double.MAX_VALUE;
    private int noGain;

    /** Ticks between two blows at a block (each plays the strike animation of the creature). */
    private static final int BLOW_TICKS = 12;
    @Nullable
    private Runnable blow;
    /** The smash of a strong mutant: the blocks it strikes at once, the blows struck, the ticks to the next. */
    private java.util.List<BlockPos> smashCells = java.util.List.of();
    private int smashBlows;
    private int smashWait;

    public BlockBreaker(Mob mob) {
        this.mob = mob;
    }

    /** What it does at each blow (2026-11-29, owner's change: the breaking is seen, with the strike animation of the kind). */
    public BlockBreaker onBlow(Runnable blow) {
        this.blow = blow;
        return this;
    }

    /**
     * The blocks it would smash at once: the face before its body (across width cells, up height cells from its feet; the
     * row above over a step), those it may break. Empty when nothing breakable stands there.
     */
    public java.util.List<BlockPos> face(ServerLevel level, Direction side, Strength strength, int width, int height) {
        BlockPos feet = mob.blockPosition();
        int ahead = Math.max(1, Mth.ceil(mob.getBbWidth() / 2.0f + 0.1f));
        Direction across = side.getClockWise();
        BlockPos front = feet.relative(side, ahead);
        java.util.List<BlockPos> out = new java.util.ArrayList<>();
        for (int w = -(width - 1) / 2; w <= width / 2; w++) {
            BlockPos column = front.relative(across, w);
            for (int y = 0; y <= height; y++) {
                BlockPos pos = column.above(y);
                if (y == height && !blocks(level, column)) {
                    continue;
                }
                if (blocks(level, pos) && mayBreak(level, pos, strength)) {
                    out.add(pos.immutable());
                }
            }
        }
        return out;
    }

    /**
     * One tick of a smash: a blow every interval ticks; on the last of the blows all the cells go at once. Returns true on
     * the tick they go. Started again when the cells change.
     */
    public boolean smash(ServerLevel level, java.util.List<BlockPos> cells, int blows, int interval) {
        if (!cells.equals(smashCells)) {
            stopSmash(level);
            smashCells = java.util.List.copyOf(cells);
            smashBlows = 0;
            smashWait = interval / 2;
        }
        mob.getLookControl().setLookAt(Vec3.atCenterOf(cells.get(cells.size() / 2)));
        if (--smashWait > 0) {
            return false;
        }
        smashWait = interval;
        smashBlows++;
        mob.swing(InteractionHand.MAIN_HAND);
        if (blow != null) {
            blow.run();
        }
        BlockPos middle = cells.get(cells.size() / 2);
        var sound = level.getBlockState(middle).getSoundType(level, middle, mob);
        level.playSound(null, middle, sound.getHitSound(), mob.getSoundSource(), 1.5f, sound.getPitch() * 0.5f);
        level.playSound(null, middle, net.minecraft.sounds.SoundEvents.ZOMBIE_ATTACK_WOODEN_DOOR, mob.getSoundSource(), 1.0f, 0.6f);
        if (smashBlows < blows) {
            int crack = Math.min(9, smashBlows * 10 / blows);
            for (int i = 0; i < smashCells.size(); i++) {
                level.destroyBlockProgress(mob.getId() * 32 + i, smashCells.get(i), crack);
            }
            return false;
        }
        for (int i = 0; i < smashCells.size(); i++) {
            level.destroyBlockProgress(mob.getId() * 32 + i, smashCells.get(i), -1);
        }
        boolean any = false;
        for (BlockPos pos : smashCells) {
            any |= level.destroyBlock(pos, true, mob);
        }
        level.playSound(null, middle, net.minecraft.sounds.SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, mob.getSoundSource(), 1.5f, 0.6f);
        smashCells = java.util.List.of();
        return any;
    }

    private void stopSmash(ServerLevel level) {
        for (int i = 0; i < smashCells.size(); i++) {
            level.destroyBlockProgress(mob.getId() * 32 + i, smashCells.get(i), -1);
        }
        smashCells = java.util.List.of();
        smashBlows = 0;
    }

    /** How strong a breaker a kind of creature is, by the entity tags. */
    public static Strength strength(EntityType<?> type) {
        return type.is(STRONG_BREAKERS) ? Strength.STRONG : type.is(WEAK_BREAKERS) ? Strength.WEAK : Strength.NONE;
    }

    /** Whether a block stands in the way of a creature: it has a collision shape. */
    public static boolean blocks(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && !state.getCollisionShape(level, pos).isEmpty();
    }

    /** Whether a breaker of this strength may break the block (not counting the game rule). */
    public static boolean breakable(ServerLevel level, BlockPos pos, Strength strength) {
        BlockState state = level.getBlockState(pos);
        if (strength == Strength.NONE || state.isAir() || state.is(BREAK_PROOF) || state.getDestroySpeed(level, pos) < 0.0f
                || state.getExplosionResistance(level, pos, null) >= PROOF_RESISTANCE) {
            return false;
        }
        return strength == Strength.STRONG || state.is(WEAK_BLOCKS);
    }

    /** Whether this creature may break the block now: its strength, the game rule mobGriefing and the block's own word. */
    public boolean mayBreak(ServerLevel level, BlockPos pos, Strength strength) {
        return level.isLoaded(pos) && breakable(level, pos, strength) && CommonHooks.canEntityDestroy(level, pos, mob);
    }

    /**
     * One tick of work at a block: ticksPerHardness ticks for each point of its hardness (at least minTicks). Returns true
     * on the tick it breaks (with drops, as a player's hand would leave them).
     */
    public boolean work(ServerLevel level, BlockPos pos, int ticksPerHardness, int minTicks) {
        if (!pos.equals(at)) {
            stop(level);
            at = pos.immutable();
            progress = 0;
        }
        BlockState state = level.getBlockState(pos);
        int needed = Math.max(minTicks, Mth.ceil(state.getDestroySpeed(level, pos) * ticksPerHardness));
        progress++;
        mob.getLookControl().setLookAt(Vec3.atCenterOf(pos));
        if (progress % BLOW_TICKS == 1) {
            // a blow at the block: its strike animation, the block's sound
            mob.swing(InteractionHand.MAIN_HAND);
            if (blow != null) {
                blow.run();
            }
            var sound = state.getSoundType(level, pos, mob);
            level.playSound(null, pos, sound.getHitSound(), mob.getSoundSource(), (sound.getVolume() + 1.0f) / 2.0f, sound.getPitch() * 0.6f);
        }
        int next = Math.min(9, progress * 10 / needed);
        if (next != stage) {
            stage = next;
            level.destroyBlockProgress(mob.getId(), pos, stage);
        }
        if (progress < needed) {
            return false;
        }
        level.destroyBlockProgress(mob.getId(), pos, -1);
        at = null;
        stage = -1;
        progress = 0;
        return level.destroyBlock(pos, true, mob);
    }

    /**
     * Call every tick while it goes for its goal: whether it is stuck (it has stood within a block of one place for two
     * seconds, or has come no closer to the goal for three, pacing along a wall), or it has just made its way a step and
     * goes on.
     */
    public boolean stuck(Vec3 goal) {
        if (active > 0) {
            active--;
        }
        if (mob.tickCount % 20 == 0) {
            still = lastSpot != null && mob.position().distanceToSqr(lastSpot) < 1.0 ? still + 20 : 0;
            lastSpot = mob.position();
            double distance = mob.position().distanceTo(goal);
            if (distance < best - 1.0) {
                best = distance;
                noGain = 0;
            } else {
                noGain += 20;
            }
        }
        return still >= 40 || noGain >= 60 || active > 0 || busy();
    }

    /** It has broken or put a block: it goes on with its way for the next three seconds without waiting to be stuck. */
    public void acted() {
        active = 60;
    }

    /** It has no goal now: it forgets its block and whether it was stuck. */
    public void reset(ServerLevel level) {
        stop(level);
        still = 0;
        active = 0;
        lastSpot = null;
        best = Double.MAX_VALUE;
        noGain = 0;
    }

    public boolean busy() {
        return at != null || !smashCells.isEmpty();
    }

    /** Leaves the block it was at; its cracks go. */
    public void stop(ServerLevel level) {
        stopSmash(level);
        if (at != null) {
            level.destroyBlockProgress(mob.getId(), at, -1);
        }
        at = null;
        stage = -1;
        progress = 0;
    }

    /** The side its target is on, by the larger of the two horizontal offsets; its own facing when right above or below. */
    public static Direction towards(Mob mob, Vec3 goal) {
        double dx = goal.x - mob.getX(), dz = goal.z - mob.getZ();
        if (dx * dx + dz * dz < 0.25) {
            return mob.getDirection();
        }
        return Direction.getNearest(dx, 0, dz);
    }

    /** The second side towards the goal (the smaller offset), or null when the goal is straight that way. */
    @Nullable
    public static Direction aside(Mob mob, Vec3 goal, Direction main) {
        double dx = goal.x - mob.getX(), dz = goal.z - mob.getZ();
        double off = main.getAxis() == Direction.Axis.X ? dz : dx;
        if (Math.abs(off) < 0.5) {
            return null;
        }
        return main.getAxis() == Direction.Axis.X ? (off > 0 ? Direction.SOUTH : Direction.NORTH) : (off > 0 ? Direction.EAST : Direction.WEST);
    }

    /**
     * The first block that stands in its way to the goal and that it may break: the cells just ahead of its body (as wide and as
     * tall as it is) from its feet up. Null when the way ahead is open or blocked only by what it cannot break.
     */
    @Nullable
    public BlockPos obstacle(ServerLevel level, Direction side, Strength strength) {
        BlockPos feet = mob.blockPosition();
        int height = Math.max(1, Mth.ceil(mob.getBbHeight()));
        int half = Math.max(0, Mth.floor(mob.getBbWidth() / 2.0f + 0.4f));
        int ahead = Math.max(1, Mth.ceil(mob.getBbWidth() / 2.0f + 0.1f));
        Direction across = side.getClockWise();
        BlockPos front = feet.relative(side, ahead);
        for (int y = 0; y <= height; y++) {
            for (int w = 0; w <= half * 2; w++) {
                int offset = (w + 1) / 2 * (w % 2 == 0 ? -1 : 1);
                BlockPos pos = front.relative(across, offset).above(y);
                // the row above its height counts only over a step it would climb (a block left at its feet)
                if (y == height && !blocks(level, front.relative(across, offset))) {
                    continue;
                }
                if (blocks(level, pos) && mayBreak(level, pos, strength)) {
                    return pos;
                }
            }
        }
        return null;
    }
}
