package com.projectrebirth.garrison;

import java.util.ArrayDeque;

import com.projectrebirth.config.RebirthConfig;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Local recovery for a physical trap. A failed route on walkable ground is left to the job scheduler. */
final class AndroidRecovery {
    private static final int CHECK_INTERVAL = 20;
    private static final int RADIUS = 12;
    private final AndroidEntity android;
    private final AndroidWork work;
    private final ArrayDeque<BlockPos> checkpoints = new ArrayDeque<>();
    private long nextCheck;
    private long nextEscape;
    private int trappedChecks;

    AndroidRecovery(AndroidEntity android, AndroidWork work) {
        this.android = android;
        this.work = work;
    }

    boolean tick(ServerLevel level) {
        long now = level.getGameTime();
        if (!RebirthConfig.WORK_RECOVERY.get() || now < nextCheck) {
            return false;
        }
        nextCheck = now + CHECK_INTERVAL;
        BlockPos at = android.blockPosition();
        if (android.isInWall() || android.onGround() && !hasExit(level, at)) {
            return ++trappedChecks >= 3 && escape(level, at, false);
        }
        trappedChecks = 0;
        if (android.onGround() && safeLanding(level, at) && !at.equals(checkpoints.peekFirst())) {
            checkpoints.remove(at);
            checkpoints.addFirst(at);
            if (checkpoints.size() > 12) {
                checkpoints.removeLast();
            }
        }
        return false;
    }

    /** A wide pit may have room to walk around its bottom. Only a known higher ledge proves that escape is called for. */
    boolean afterFailedRoute(ServerLevel level) {
        if (!RebirthConfig.WORK_RECOVERY.get() || !android.onGround()) {
            return false;
        }
        BlockPos at = android.blockPosition();
        return checkpoints.stream().anyMatch(pos -> pos.getY() >= at.getY() + 2 && pos.distManhattan(at) <= RADIUS
                && safeLanding(level, pos) && hasExit(level, pos)) && escape(level, at, true);
    }

    private boolean escape(ServerLevel level, BlockPos at, boolean higher) {
        long now = level.getGameTime();
        if (now < nextEscape) {
            return false;
        }
        nextEscape = now + 100;
        BlockPos landing = null;
        for (BlockPos pos : checkpoints) {
            if (eligible(level, at, pos, at.getY() + (higher ? 2 : 0))) {
                landing = pos;
                break;
            }
        }
        if (landing == null && !higher) {
            // Search for the rim first. Ground below a suspended platform is closer but can leave the worker stranded again.
            landing = findLanding(level, at, at.getY() + 2);
            if (landing == null) {
                landing = findLanding(level, at, at.getY());
            }
        }
        if (landing == null) {
            return false;
        }
        Vec3 feet = Vec3.atBottomCenterOf(landing);
        android.getNavigation().stop();
        android.setDeltaMovement(Vec3.ZERO);
        android.teleportTo(feet.x, feet.y, feet.z);
        android.resetFallDistance();
        trappedChecks = 0;
        return true;
    }

    private BlockPos findLanding(ServerLevel level, BlockPos at, int minY) {
        for (BlockPos pos : BlockPos.withinManhattan(at, RADIUS, RADIUS, RADIUS)) {
            if (pos.distManhattan(at) > RADIUS) {
                break;
            }
            if (eligible(level, at, pos, minY)) {
                return pos.immutable();
            }
        }
        return null;
    }

    private boolean eligible(ServerLevel level, BlockPos at, BlockPos pos, int minY) {
        return !at.equals(pos) && pos.distManhattan(at) <= RADIUS && pos.getY() >= minY
                && safeLanding(level, pos) && hasExit(level, pos) && work.mayWorkAt(level, pos) && work.mayWorkAt(level, pos.above());
    }

    private boolean hasExit(ServerLevel level, BlockPos at) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockPos neighbor = at.relative(direction);
            if (safeLanding(level, neighbor) || clear(level, neighbor.above()) && safeLanding(level, neighbor.below())
                    || clear(level, at.above(2)) && safeLanding(level, neighbor.above())) {
                return true;
            }
        }
        return false;
    }

    private boolean safeLanding(ServerLevel level, BlockPos feet) {
        if (!clear(level, feet) || !clear(level, feet.above()) || level.isOutsideBuildHeight(feet.below())
                || !level.getWorldBorder().isWithinBounds(feet)) {
            return false;
        }
        BlockPos below = feet.below();
        BlockState floor = level.getBlockState(below);
        Vec3 offset = Vec3.atBottomCenterOf(feet).subtract(android.position());
        return floor.getFluidState().isEmpty() && floor.isFaceSturdy(level, below, Direction.UP)
                && !floor.is(Blocks.MAGMA_BLOCK) && !floor.is(Blocks.CACTUS)
                && level.noCollision(android, android.getBoundingBox().move(offset));
    }

    private static boolean clear(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos) || level.isOutsideBuildHeight(pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty()
                && !state.is(BlockTags.FIRE) && !state.is(Blocks.POWDER_SNOW) && !state.is(Blocks.SWEET_BERRY_BUSH)
                && !state.is(Blocks.WITHER_ROSE);
    }
}
