package com.projectrebirth.garrison;

import java.util.ArrayList;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.function.Predicate;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.multiblock.MultiblockTracker;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

/** Plans a complete local detour before editing terrain, then executes it one step at a time. */
final class AndroidRoute {
    private static final int SEARCH_RADIUS = 16;
    private static final int MAX_NODES = 384;
    private static final int RETRY_TICKS = 20;
    private static final int MAX_EDITS = 24;
    private static final int MAX_FAILED_SEARCHES = 3;
    private static final int STALL_LIMIT = 280;

    private record Step(BlockPos from, BlockPos feet, List<BlockPos> clear, boolean fill) {}
    private record Edge(BlockPos from, BlockPos to) {}
    private record Visit(BlockPos feet, int fillers) {}
    private record Node(Visit visit, Step step, Node previous, int cost, int estimate) {}

    private final AndroidEntity android;
    private final AndroidWork work;
    private final Set<Edge> refused = new HashSet<>();
    private final ArrayDeque<Step> route = new ArrayDeque<>();
    private BlockPos target;
    private Step step;
    private Vec3 lastPosition;
    private long nextSearch;
    private long stepStarted;
    private double stepDistance;
    private long stepProgressAt;
    private int edits;
    private int failedSearches;
    private double nearest;
    private long lastProgress;

    AndroidRoute(AndroidEntity android, AndroidWork work) {
        this.android = android;
        this.work = work;
    }

    void reset() {
        cancelStep();
        target = null;
        nextSearch = 0;
        refused.clear();
        edits = 0;
        failedSearches = 0;
    }

    boolean blocked() {
        return target != null && (failedSearches >= MAX_FAILED_SEARCHES || android.level().getGameTime() - lastProgress >= STALL_LIMIT);
    }

    private void cancelStep() {
        route.clear();
        step = null;
        work.cancelRouteBreak();
    }

    /** True while making progress on foot or preparing a planned step. */
    boolean walk(ServerLevel level, Vec3 goal, BlockPos reserved, Predicate<BlockPos> arrives, double speed) {
        BlockPos destination = BlockPos.containing(goal);
        long now = level.getGameTime();
        if (target == null || target.distManhattan(destination) > 2) {
            reset();
            target = destination;
            lastPosition = android.position();
            nearest = android.position().distanceToSqr(goal);
            lastProgress = now;
        }
        double distance = android.position().distanceToSqr(goal);
        boolean progressed = distance + 0.25 < nearest;
        if (progressed) {
            nearest = distance;
            lastProgress = now;
        }
        boolean enabled = RebirthConfig.WORK_BUILD_PATH.get() && android.isWorker() && android.working();
        if (!enabled && step != null) {
            cancelStep();
        }
        if (step != null) {
            return advance(level, speed);
        }
        if (now < nextSearch || !MachineNavigation.mayLookForPath(level)) {
            return progressed;
        }
        boolean stalled = nextSearch != 0 && lastPosition.distanceToSqr(android.position()) < 0.25;
        lastPosition = android.position();
        nextSearch = now + RETRY_TICKS;
        failedSearches = stalled ? failedSearches + 1 : 0;
        if (!stalled && !android.getNavigation().isDone()) {
            return progressed;
        }
        if (enabled && stalled && edits < MAX_EDITS && android.onGround()) {
            plan(level, android.blockPosition(), destination, reserved, arrives);
            if (!route.isEmpty()) {
                android.getNavigation().stop();
                failedSearches = 0;
                nextStep(now);
                return advance(level, speed);
            }
        }
        if (enabled) {
            Path path = android.getNavigation().createPath(destination, 1);
            if (path != null && (path.canReach() || staysAbovePit(path))) {
                android.getNavigation().moveTo(path, speed);
            } else {
                android.getNavigation().stop();
            }
        } else {
            android.getNavigation().moveTo(goal.x, goal.y, goal.z, speed);
        }
        return progressed;
    }

    private void nextStep(long now) {
        work.cancelRouteBreak();
        step = route.pollFirst();
        stepStarted = now;
        stepDistance = Double.MAX_VALUE;
    }

    /** An incomplete route can lead into a hole with no way back up. */
    private boolean staysAbovePit(Path path) {
        int previousY = android.blockPosition().getY();
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            int y = path.getNode(i).y;
            if (y < previousY) {
                return false;
            }
            previousY = y;
        }
        return true;
    }

    private boolean advance(ServerLevel level, double speed) {
        Vec3 feet = Vec3.atBottomCenterOf(step.feet());
        double distance = android.position().distanceToSqr(feet);
        long now = level.getGameTime();
        if (distance < 0.14 && android.onGround()) {
            nextStep(now);
            return true;
        }
        if (now - stepStarted > 240 || !level.isLoaded(step.feet())
                || android.position().distanceToSqr(Vec3.atBottomCenterOf(step.from())) > 9) {
            return refuse();
        }
        for (BlockPos pos : step.clear()) {
            if (level.getBlockState(pos).getCollisionShape(level, pos).isEmpty()) {
                continue;
            }
            if (edits >= MAX_EDITS) {
                return refuse();
            }
            int result = work.clearRouteBlock(level, pos);
            if (result < 0) {
                return refuse();
            }
            edits += result;
            if (result > 0) {
                stepStarted = now;
                lastProgress = now;
            }
            return true;
        }
        BlockPos below = step.feet().below();
        if (!hasFloor(level, below)) {
            if (!step.fill() || edits >= MAX_EDITS || !work.placeRouteBlock(level, below)) {
                return refuse();
            }
            edits++;
            lastProgress = now;
        }
        for (int y = 0; y < Math.ceil(android.getBbHeight()); y++) {
            if (!passable(level, step.feet().above(y))) {
                return refuse();
            }
        }
        if (distance < stepDistance - 0.04) {
            stepDistance = distance;
            stepProgressAt = now;
        } else if (now - stepProgressAt >= RETRY_TICKS) {
            return refuse();
        }
        if (feet.y > android.getY() + 0.2 && android.onGround()) {
            android.getJumpControl().jump();
        }
        android.getMoveControl().setWantedPosition(feet.x, feet.y, feet.z, speed);
        return true;
    }

    private boolean refuse() {
        refused.add(new Edge(step.from(), step.feet()));
        cancelStep();
        return false;
    }

    private void plan(ServerLevel level, BlockPos start, BlockPos goal, BlockPos reserved, Predicate<BlockPos> arrives) {
        int initial = start.distManhattan(goal);
        int supplies = Math.min(MAX_EDITS - edits, work.fillerCount());
        Node bestFrontier = null;
        Map<Visit, Integer> visited = new HashMap<>();
        PriorityQueue<Node> open = new PriorityQueue<>(Comparator.comparingInt(Node::estimate).thenComparingInt(Node::cost));
        Visit first = new Visit(start, 0);
        open.add(new Node(first, null, null, 0, initial * 2));
        visited.put(first, 0);
        for (int read = 0; read < MAX_NODES && !open.isEmpty(); read++) {
            Node node = open.remove();
            if (node.cost() != visited.get(node.visit())) {
                continue;
            }
            BlockPos from = node.visit().feet();
            if (node.step() != null && arrives.test(from)) {
                savePlan(node);
                return;
            }
            if (initial > SEARCH_RADIUS && start.distManhattan(from) >= SEARCH_RADIUS - 2
                    && from.distManhattan(goal) <= initial - 6 && (bestFrontier == null || node.estimate() < bestFrontier.estimate())) {
                bestFrontier = node;
            }
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos next = from.relative(dir);
                for (int dy = -1; dy <= 1; dy++) {
                    BlockPos feet = next.offset(0, dy, 0);
                    if (start.distManhattan(feet) > SEARCH_RADIUS || refused.contains(new Edge(from, feet))) {
                        continue;
                    }
                    Step candidate = inspect(level, from, feet, reserved, node.visit().fillers() < supplies, node.step() != null && node.step().fill());
                    if (candidate == null) {
                        continue;
                    }
                    Visit visit = new Visit(feet, node.visit().fillers() + (candidate.fill() ? 1 : 0));
                    int cost = node.cost() + 2 + Math.abs(dy) + candidate.clear().size() * 12 + (candidate.fill() ? 9 : 0);
                    if (cost < visited.getOrDefault(visit, Integer.MAX_VALUE)) {
                        visited.put(visit, cost);
                        open.add(new Node(visit, candidate, node, cost, cost + feet.distManhattan(goal) * 2));
                    }
                }
            }
        }
        if (bestFrontier != null) {
            savePlan(bestFrontier);
        }
    }

    private void savePlan(Node last) {
        for (Node node = last; node.step() != null; node = node.previous()) {
            route.addFirst(node.step());
        }
    }

    private Step inspect(ServerLevel level, BlockPos from, BlockPos feet, BlockPos goal, boolean filler, boolean previousFill) {
        BlockPos floor = feet.below();
        if (level.isOutsideBuildHeight(floor) || !level.isLoaded(feet)) {
            return null;
        }
        boolean fill = !hasFloor(level, floor);
        if (fill && (!filler || !level.isEmptyBlock(floor) || floor.equals(goal) || MultiblockTracker.contains(level, floor)
                || feet.getY() > from.getY() && !hasFloor(level, floor.below())
                || !(previousFill && floor.distManhattan(from.below()) == 1) && !work.hasRouteSupport(level, floor))) {
            return null;
        }
        List<BlockPos> clear = new ArrayList<>(3);
        int height = (int) Math.ceil(android.getBbHeight());
        for (int y = 0; y < height; y++) {
            if (!inspectClearance(level, feet.above(y), goal, clear)) {
                return null;
            }
        }
        if (feet.getY() > from.getY() && !inspectClearance(level, from.above(height), goal, clear)) {
            return null;
        }
        if (feet.getY() < from.getY() && !inspectClearance(level, feet.above(height), goal, clear)) {
            return null;
        }
        return new Step(from, feet, clear, fill);
    }

    private boolean inspectClearance(ServerLevel level, BlockPos pos, BlockPos goal, List<BlockPos> clear) {
        BlockState state = level.getBlockState(pos);
        if (level.isOutsideBuildHeight(pos) || !state.getFluidState().isEmpty() || state.is(BlockTags.FIRE)
                || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.SWEET_BERRY_BUSH)) {
            return false;
        }
        if (!state.getCollisionShape(level, pos).isEmpty()) {
            if (pos.equals(goal) || !work.routeObstacle(level, pos, state)) {
                return false;
            }
            clear.add(pos);
        }
        return true;
    }

    private static boolean hasFloor(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.isFaceSturdy(level, pos, Direction.UP)
                && !state.is(Blocks.MAGMA_BLOCK) && !state.is(Blocks.CACTUS);
    }

    private static boolean passable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty() && !state.is(BlockTags.FIRE)
                && !state.is(Blocks.POWDER_SNOW) && !state.is(Blocks.SWEET_BERRY_BUSH);
    }
}
