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
    /** Blocks broken and placed on the way to one place (1.9: 48, enough for a pillar out of a cave). */
    private static final int MAX_EDITS = 48;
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
    /** The path it walks and how far along it was last seen (going on along it is progress). */
    private Path followed;
    private int followedNode;

    AndroidRoute(AndroidEntity android, AndroidWork work) {
        this.android = android;
        this.work = work;
    }

    void reset() {
        cancelStep();
        target = null;
        followed = null;
        nextSearch = 0;
        refused.clear();
        edits = 0;
        failedSearches = 0;
    }

    /** For tests and benches. */
    String debugState() {
        return "target=" + target + " step=" + step + " planned=" + route.size() + " edits=" + edits + " failed=" + failedSearches
                + " sinceProgress=" + (android.level().getGameTime() - lastProgress) + " nearest=" + String.format("%.2f", nearest)
                + " path=" + lastPath;
    }

    private String lastPath = "-";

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
        }
        // 1.9 (owner: miners stood at the rim of their quarry): going on along its path is progress too, where the path leads
        // away for a while (the top of a quarry's stair turns away from the chest)
        Path current = android.getNavigation().getPath();
        if (current != null && !current.isDone()) {
            if (current != followed) {
                followed = current;
                followedNode = current.getNextNodeIndex();
            } else if (current.getNextNodeIndex() > followedNode) {
                followedNode = current.getNextNodeIndex();
                progressed = true;
            }
        }
        if (progressed) {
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
            lastPath = path == null ? "none" : "nodes=" + path.getNodeCount() + " reach=" + path.canReach() + " end=" + path.getEndNode()
                    + " abovePit=" + staysAbovePit(path, destination);
            if (path != null && (path.canReach() || staysAbovePit(path, destination))) {
                android.getNavigation().moveTo(path, speed);
            } else {
                android.getNavigation().stop();
                // the last resort, when twice in a row it got nowhere, no way on foot leads on and the place is above it
                if (stalled && failedSearches >= 2 && edits < MAX_EDITS && android.onGround()
                        && destination.getY() >= android.blockPosition().getY() + 2) {
                    pillar(level, android.blockPosition(), destination, reserved, arrives);
                    if (!route.isEmpty()) {
                        failedSearches = 0;
                        nextStep(now);
                        return advance(level, speed);
                    }
                }
            }
        } else {
            android.getNavigation().moveTo(goal.x, goal.y, goal.z, speed);
        }
        return progressed;
    }

    /**
     * 1.9 (owner: a miner fell into a cave and stood there with blocks in its gear): no walk and no stair of steps gets it up to
     * where it must be, so it builds a pillar under itself: it jumps and puts a filler where it stood, a block a step, clearing
     * the ceiling over its head on the way, until it reaches the place or stands at its level (from there the planner bridges
     * over). Only a whole pillar is planned: one that ends below that, short of fillers, headroom or the right to build, is none.
     */
    private void pillar(ServerLevel level, BlockPos start, BlockPos destination, BlockPos reserved, Predicate<BlockPos> arrives) {
        if (!hasFloor(level, start.below())) {
            return;
        }
        int supplies = Math.min(MAX_EDITS - edits, work.fillerCount());
        int height = (int) Math.ceil(android.getBbHeight());
        List<Step> planned = new ArrayList<>();
        BlockPos from = start;
        int clears = 0;
        while (planned.size() < supplies && !arrives.test(from) && from.getY() < destination.getY()) {
            BlockPos feet = from.above();
            List<BlockPos> clear = new ArrayList<>(2);
            if (level.isOutsideBuildHeight(feet.above(height)) || !level.isEmptyBlock(from) || !work.mayWorkAt(level, from)
                    || !inspectClearance(level, feet, reserved, clear) || !inspectClearance(level, feet.above(height - 1), reserved, clear)
                    || clears + clear.size() + planned.size() + 1 > MAX_EDITS - edits) {
                return;
            }
            clears += clear.size();
            planned.add(new Step(from, feet, clear, true));
            from = feet;
        }
        if (arrives.test(from) || from.getY() >= destination.getY()) {
            route.addAll(planned);
        }
    }

    /** A step straight up: a pillar block where it stood (see {@link #pillar}). */
    private static boolean vertical(Step step) {
        return step.feet().equals(step.from().above());
    }

    private void nextStep(long now) {
        work.cancelRouteBreak();
        step = route.pollFirst();
        stepStarted = now;
        stepDistance = Double.MAX_VALUE;
    }

    /**
     * An incomplete route can lead into a hole with no way back up. It is taken when it ends nearer the destination and never goes
     * more than a block below both where it starts and the destination: out of a deep quarry and on over hills to the chest, or
     * down a quarry's stair toward a job deep in it, but not down into a pit on the way to something level with it.
     * <p>
     * 1.9 (owner: miners stuck at the bottom of a deep quarry): before, any step down on it refused it, so the path up the stair
     * and on over the hills to a chest beyond the path range was refused, and the miner stood at the bottom for ever.
     */
    private boolean staysAbovePit(Path path, BlockPos destination) {
        if (path.getNodeCount() == 0) {
            return false;
        }
        BlockPos start = android.blockPosition();
        BlockPos end = path.getEndNode() != null ? path.getEndNode().asBlockPos() : start;
        if (end.distSqr(destination) + 1.0 >= start.distSqr(destination)) {
            return false;
        }
        int lowest = Math.min(start.getY(), destination.getY()) - 1;
        for (int i = path.getNextNodeIndex(); i < path.getNodeCount(); i++) {
            if (path.getNode(i).y < lowest) {
                return false;
            }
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
            if (step.fill() && vertical(step) && android.getY() < step.from().getY() + 1.0) {
                // a pillar block goes in where it stands: first up out of that cell, with a jump
                if (android.onGround()) {
                    android.getJumpControl().jump();
                }
                Vec3 middle = Vec3.atBottomCenterOf(step.from());
                android.getMoveControl().setWantedPosition(middle.x, android.getY(), middle.z, speed * 0.5);
                return true;
            }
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

    static boolean hasFloor(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.isFaceSturdy(level, pos, Direction.UP)
                && !state.is(Blocks.MAGMA_BLOCK) && !state.is(Blocks.CACTUS);
    }

    static boolean passable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return state.getFluidState().isEmpty() && state.getCollisionShape(level, pos).isEmpty() && !state.is(BlockTags.FIRE)
                && !state.is(Blocks.POWDER_SNOW) && !state.is(Blocks.SWEET_BERRY_BUSH);
    }
}
