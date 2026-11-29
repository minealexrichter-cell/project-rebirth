package com.projectrebirth.garrison;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.mojang.authlib.GameProfile;
import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.bodies.power.BodyPower;
import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.factions.Faction;
import com.projectrebirth.factions.FactionService;
import com.projectrebirth.multiblock.MultiblockTracker;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.AttachedStemBlock;
import net.minecraft.world.level.block.BambooStalkBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.NetherWartBlock;
import net.minecraft.world.level.block.SugarCaneBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.CommonHooks;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * The work of a work android (1.7.0, block F; the concept's section 5.3): a miner, a lumberjack or a farmer in the area of its
 * order, handing in at the order's chest. Everything runs on the server, as fast as a player with the same tool times its body
 * class's work speed, and only in loaded chunks.
 *
 * <ul>
 *   <li>Common: the area is scanned a few hundred cells a tick; what it gets goes into its gear (never the hand, the armor or the
 *   off hand); full, or done, it carries it to the chest and keeps a few seeds, saplings or fillers. The tool is the one in hand
 *   and wears; a miner without a pickaxe fetches one from the chest. Attacked, it runs to the chest (the console hears of the
 *   fight).</li>
 *   <li>Safety: no block with a block entity (containers, the machines of the mod, capsules, the faction core), none of the tag
 *   {@code projectrebirth:android_protected} (shelter doors and hatches), nothing unbreakable, nothing on land its owner may not
 *   use, nothing another mod's protection forbids (a break event of a stand-in player with the owner's id).</li>
 *   <li>Miner: layer by layer from the top; along the wall a spiral stair is left (one block a layer) to climb out; water and lava
 *   are plugged with a filler from the gear or skipped. In "ores only" everything is mined but only ores are kept.</li>
 *   <li>Lumberjack: a tree is a log on no log with natural leaves near it (buildings are left); it is felled whole from the bottom,
 *   its leaves cut (option), a sapling planted where it stood (option).</li>
 *   <li>Farmer: only what is ripe, replanted from what it got; empty farmland is sown; tilling with a hoe is an option.</li>
 * </ul>
 */
public final class AndroidWork {
    static final TagKey<Block> PROTECTED = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ProjectRebirth.MOD_ID, "android_protected"));
    /** Cells looked at in one tick while it looks for the next job. */
    private static final int SCAN_PER_TICK = 512;
    /** Ticks it tries to reach a job before it gives it up for this pass. */
    private static final int GIVE_UP_TICKS = 200;
    /** A job whose place this many path searches in a row did not reach is skipped for this pass (1.7.3, block F). */
    private static final double REACH = 4.5;
    private static final int TREE_LOGS = 320;
    private static final int TREE_LEAVES = 600;

    private enum Kind {
        BREAK, BERRIES, PLANT, TILL,
        /** 1.8.0: a cell made solid with a filler (what is there is broken first). */
        FILL,
        /** 1.8.0: a torch on the floor. */
        TORCH,
        /** 1.9: a step of the quarry's stair made of a filler (a falling block there broken first, a missing one put in). */
        STEP
    }

    /** One thing to do at one block; tall jobs (trees, cane) are reached from beside, at any height. */
    private record Job(Kind kind, BlockPos pos, boolean tall) {
    }

    private final AndroidEntity android;
    private final AndroidRoute route;
    private final AndroidRecovery recovery;
    private static final int RETRY_BLOCKED_TICKS = 400;
    private final Map<Long, Long> blockedJobs = new HashMap<>();
    private final Map<UUID, Long> blockedPickups = new HashMap<>();
    private long suppliesBlockedUntil;
    private BlockPos routeBreaking;
    private BlockState routeState;
    private float routeProgress;
    private MachineTask task = MachineTask.STAND_DOWN;
    /**
     * 1.8.0, block J: the order as the console gave it. A work order without an area is the android's own: {@link #task} is then
     * what it made of it (the area round its storage, the storage as its chest), found again every ten seconds.
     */
    private MachineTask order = MachineTask.STAND_DOWN;
    private boolean resolved;
    private long resolvedAt = Long.MIN_VALUE;
    /** 1.8.0: when it may go to its chest or storage again for a tool it lacks (an axe, a hoe) and for saplings to plant. */
    private long toolRetryAt;
    private long saplingRetryAt;
    /** 1.8.0: when a miner may go to its chest or storage again for fillers to plug water and lava with. */
    private long fillerRetryAt;
    private int cursor;
    private boolean workedThisPass;
    /** 1.8.0: a miner of its own with no place for a quarry yet: it hands in and fetches its tool, but digs nothing. */
    private boolean noSite;
    /** The last layer of its quarry it looked at for its progress and a torch (once a layer). */
    private int layerChecked = -1;
    private int deferredMineLayer = Integer.MAX_VALUE;
    private final Set<Long> plugged = new HashSet<>();
    private final Set<Long> skipped = new HashSet<>();
    private final List<BlockPos> toPlant = new ArrayList<>();
    private final List<BlockPos> treeBases = new ArrayList<>();
    private final Deque<Job> queue = new ArrayDeque<>();
    private final Set<UUID> ignoredItems = new HashSet<>();
    @Nullable
    private Job job;
    @Nullable
    private ItemEntity pickup;
    private float progress;
    private int stage = -1;
    private int approach;
    /** Path searches in a row that did not reach the current job's place (1.7.3, block F). */
    private boolean unloading;
    private int rest;
    private int flee;
    private int pickupWait;
    /** Ticks between two blocks broken, as a player has (block J: the vanilla delay of five ticks). */
    private int pause;
    /** 1.9: the wear of its tool not yet taken (a share of a point; see {@link #wear}). */
    private float toolWear;
    private final EnumSet<ConsoleAlarm> raised = EnumSet.noneOf(ConsoleAlarm.class);

    AndroidWork(AndroidEntity android) {
        this.android = android;
        this.route = new AndroidRoute(android, this);
        this.recovery = new AndroidRecovery(android, this);
    }

    // ------------------------------------------------------------------ the order

    private boolean hasOrder() {
        MachineTask now = android.machineCore().task();
        if (now.type() != MachineTask.Type.WORK || !MachineTask.WORKS.contains(now.work())) {
            return false;
        }
        if (now.from().isPresent() && now.to().isPresent() && now.chest().isPresent()) {
            return true;
        }
        // 1.8.0: no area: it finds its work itself
        return own(now) && RebirthConfig.WORK_AUTO.get();
    }

    /** 1.8.0: a work order without an area (the android's own work). */
    static boolean own(MachineTask order) {
        return order.type() == MachineTask.Type.WORK && (order.from().isEmpty() || order.to().isEmpty());
    }

    /** Whether it works now: a work android with a work order, in working order. */
    boolean active() {
        return android.isWorker() && android.working() && hasOrder();
    }

    /**
     * 1.8.0: what it makes of an order of its own: the nearest storage of its faction (else the order's chest) to hand in at, and
     * for the lumberjack and the farmer the area of searchRadius round it. With neither a storage nor a chest it waits, and the
     * console hears «No storage».
     */
    private void resolve(ServerLevel level) {
        resolvedAt = level.getGameTime();
        var storage = com.projectrebirth.logistics.Storages.nearest(level, android.blockPosition(), android.machineCore().owner(),
                RebirthConfig.STORAGE_RANGE.get());
        BlockPos chest = storage != null ? storage.getBlockPos() : order.chest().orElse(null);
        report(ConsoleAlarm.NO_STORAGE, chest == null);
        resolved = chest != null;
        if (chest == null) {
            return;
        }
        int r = searchRadius(level);
        MachineTask next;
        int layersDone = 0;
        if (order.work().startsWith("mine")) {
            // its quarry (kept with the world), or a new place for one
            WorkSites sites = WorkSites.get(level.getServer());
            WorkSites.Site site = sites.of(android.getUUID());
            if (site != null && site.kind().equals("mine") && !sites.ownsMine(android.getUUID(), site)) {
                sites.set(android.getUUID(), null);
                site = null;
            }
            if (site == null || !site.kind().equals("mine") || !site.dimension().equals(level.dimension())) {
                if (site != null && site.kind().equals("mine")) {
                    sites.finishMine(android.getUUID());
                }
                BlockPos found = MineShaft.findSite(level, chest, android.machineCore().owner(), android.getUUID(), android.getRandom());
                site = found == null ? null : new WorkSites.Site("mine", level.dimension(), found, Direction.EAST, 0);
                noSite = site == null || !sites.reserveMine(android.getUUID(), site);
                report(ConsoleAlarm.NO_MINE_SITE, noSite);
                if (noSite) {
                    task = MachineTask.work(order.work(), chest, chest, chest);
                    return;
                }
            }
            report(ConsoleAlarm.NO_MINE_SITE, false);
            noSite = false;
            BlockPos corner = site.pos();
            int size = site.size();
            int depth = Math.min(RebirthConfig.MINE_DEPTH.get(), corner.getY());
            next = MachineTask.work(order.work(), corner, new BlockPos(corner.getX() + size - 1, depth, corner.getZ() + size - 1), chest);
            layersDone = site.progress();
        } else {
            int down = order.work().equals("lumber") ? 5 : 3;
            next = MachineTask.work(order.work(), chest.offset(-r, -down, -r), chest.offset(r, down, r), chest);
            WorkSites sites = WorkSites.get(level.getServer());
            sites.finishMine(android.getUUID());
            sites.set(android.getUUID(), new WorkSites.Site(order.work(), level.dimension(), chest, Direction.EAST, 0));
        }
        if (!next.equals(task)) {
            boolean moved = !next.from().equals(task.from()) || !next.to().equals(task.to());
            task = next;
            if (moved) {
                // a quarry goes on from the layer it got to (after a restart too)
                reset();
                cursor = mining() ? Math.min(layersDone * sizeX() * sizeZ(), cells() - 1) : 0;
            }
        }
    }

    /** The search radius: the config's, or less if its console says so. */
    private int searchRadius(ServerLevel level) {
        int radius = RebirthConfig.WORK_SEARCH_RADIUS.get();
        ConsoleBlockEntity console = console(level);
        return console != null && console.searchRadius() > 0 ? Math.min(radius, console.searchRadius()) : radius;
    }

    @Nullable
    private ConsoleBlockEntity console(ServerLevel level) {
        net.minecraft.core.GlobalPos at = android.machineCore().console();
        if (at == null || !at.dimension().equals(level.dimension()) || !level.isLoaded(at.pos())) {
            return null;
        }
        return level.getBlockEntity(at.pos()) instanceof ConsoleBlockEntity console ? console : null;
    }

    /** A new order starts the work over; an order of another kind ends the work's reports. */
    void checkOrder() {
        MachineTask now = android.machineCore().task();
        if (!now.equals(order)) {
            order = now;
            if (!own(now) || !now.equals(task)) {
                boolean same = now.equals(task);
                task = now;
                if (!same) {
                    reset();
                    cursor = 0;
                    plugged.clear();
                    toPlant.clear();
                }
            }
            resolved = !own(now);
            resolvedAt = Long.MIN_VALUE;
        }
        if (own(order) && hasOrder() && android.level() instanceof ServerLevel level && (resolvedAt == Long.MIN_VALUE || level.getGameTime() - resolvedAt >= 200)) {
            resolve(level);
        }
        if (!hasOrder()) {
            for (ConsoleAlarm alarm : List.copyOf(raised)) {
                report(alarm, false);
            }
        }
    }

    private void reset() {
        abortBreak();
        route.reset();
        job = null;
        pickup = null;
        queue.clear();
        treeBases.clear();
        skipped.clear();
        ignoredItems.clear();
        blockedJobs.clear();
        blockedPickups.clear();
        suppliesBlockedUntil = 0;
        layerChecked = -1;
        deferredMineLayer = Integer.MAX_VALUE;
        unloading = false;
        rest = 0;
        workedThisPass = false;
    }

    private String work() {
        return task.work();
    }

    private boolean mining() {
        return work().startsWith("mine");
    }

    private boolean enabled() {
        return switch (work()) {
            case "mine", "mine_ore" -> RebirthConfig.WORK_MINE.get();
            case "lumber" -> RebirthConfig.WORK_LUMBER.get();
            default -> RebirthConfig.WORK_FARM.get();
        };
    }

    private void report(ConsoleAlarm alarm, boolean on) {
        if (on ? raised.add(alarm) : raised.remove(alarm)) {
            ConsoleLink.report(android, android.machineCore(), alarm, on);
        }
    }

    /** For tests and benches: what it is doing now, in one line. */
    String debugState() {
        return "job=" + job + " cursor=" + cursor + "/" + (task.from().isPresent() && task.to().isPresent() ? cells() : -1)
                + " deferred=" + deferredMineLayer + " approach=" + approach + " unloading=" + unloading + " rest=" + rest
                + " blocked=" + blockedJobs.size() + " skipped=" + skipped.size() + " routeBlocked=" + route.blocked()
                + " pos=" + android.blockPosition() + " nav=" + !android.getNavigation().isDone()
                + (android.getNavigation().getPath() != null ? "(" + android.getNavigation().getPath().getNextNodeIndex() + "/" + android.getNavigation().getPath().getNodeCount() + ")" : "")
                + " blockedFor=" + (suppliesBlockedUntil - android.level().getGameTime()) + " onGround=" + android.onGround() + " working=" + android.working()
                + " charge=" + (int) android.charge() + " hand=" + android.gear().getItem(0) + " route[" + route.debugState() + "]"
                + (task.chest().isPresent() ? " chestUse=" + canUseContainer(android.position(), task.chest().get())
                        + " chestDist=" + String.format("%.2f", android.position().distanceToSqr(Vec3.atCenterOf(task.chest().get()))) : "");
    }

    /** Public for tests (through the android): the reports it raised. */
    boolean raised(ConsoleAlarm alarm) {
        return raised.contains(alarm);
    }

    // ------------------------------------------------------------------ the area

    private int minX() {
        return Math.min(task.from().get().getX(), task.to().get().getX());
    }

    private int maxX() {
        return Math.max(task.from().get().getX(), task.to().get().getX());
    }

    private int minZ() {
        return Math.min(task.from().get().getZ(), task.to().get().getZ());
    }

    private int maxZ() {
        return Math.max(task.from().get().getZ(), task.to().get().getZ());
    }

    /** The miner works between the corners; the lumberjack and the farmer a little below and above them (hills, trees). */
    private int minY() {
        int y = Math.min(task.from().get().getY(), task.to().get().getY());
        return mining() ? y : y - 3;
    }

    private int maxY() {
        int y = Math.max(task.from().get().getY(), task.to().get().getY());
        return mining() ? y : y + (work().equals("lumber") ? 8 : 4);
    }

    private int sizeX() {
        return maxX() - minX() + 1;
    }

    private int sizeZ() {
        return maxZ() - minZ() + 1;
    }

    private int cells() {
        return sizeX() * sizeZ() * (maxY() - minY() + 1);
    }

    /** The cell of a scan index: the miner layer by layer from the top, back and forth; the others column by column, from below. */
    private BlockPos cell(int index) {
        int sx = sizeX(), sz = sizeZ();
        if (mining()) {
            int layer = index / (sx * sz);
            int rest = index % (sx * sz);
            int row = rest / sx;
            int col = rest % sx;
            if ((row & 1) == 1) {
                col = sx - 1 - col;
            }
            return new BlockPos(minX() + col, maxY() - layer, minZ() + row);
        }
        int height = maxY() - minY() + 1;
        int column = index / height;
        return new BlockPos(minX() + column % sx, minY() + index % height, minZ() + column / sx);
    }

    /** The spiral stair of a mine: one block a layer along the wall, each a step lower than the one before. */
    boolean isStep(BlockPos pos) {
        if (task.from().isEmpty() || task.to().isEmpty()) {
            return false;
        }
        int sx = sizeX(), sz = sizeZ();
        if (!mining() || sx < 3 || sz < 3) {
            return false;
        }
        int x = pos.getX() - minX(), z = pos.getZ() - minZ();
        int index;
        if (z == 0) {
            index = x;
        } else if (x == sx - 1) {
            index = sx - 1 + z;
        } else if (z == sz - 1) {
            index = sx - 1 + sz - 1 + (sx - 1 - x);
        } else if (x == 0) {
            index = 2 * (sx - 1) + sz - 1 + (sz - 1 - z);
        } else {
            return false;
        }
        int perimeter = 2 * (sx + sz) - 4;
        return index == Math.floorMod(maxY() - pos.getY(), perimeter);
    }

    // ------------------------------------------------------------------ one tick

    void tick() {
        ServerLevel level = (ServerLevel) android.level();
        if (recovery.tick(level)) {
            resumeAfterEscape();
            return;
        }
        if (!resolved) {
            // an order of its own with no storage or chest in reach: it waits (the console has the alarm)
            android.getNavigation().stop();
            return;
        }
        if (level.getGameTime() % 5 == 0 && underFalling(level)) {
            route.reset();
            return;
        }
        if (flee > 0) {
            flee--;
            BlockPos chest = task.chest().orElse(android.blockPosition());
            if (android.distanceToSqr(Vec3.atCenterOf(chest)) > 9.0) {
                route.walk(level, Vec3.atBottomCenterOf(chest), chest,
                        feet -> Vec3.atBottomCenterOf(feet).distanceToSqr(Vec3.atCenterOf(chest)) <= 9, 1.2);
                if (route.blocked()) {
                    recoverOrStop(level);
                    flee = 0;
                }
            } else {
                route.reset();
                android.getNavigation().stop();
            }
            return;
        }
        if (pause > 0) {
            pause--;
            return;
        }
        if (rest > 0) {
            rest--;
            route.reset();
            android.getNavigation().stop();
            return;
        }
        if (!enabled()) {
            route.reset();
            android.getNavigation().stop();
            return;
        }
        // Cargo may already be full on load, after manual stocking, or after an exact-fit pickup.
        boolean cargoFull = !hasFreeCargoSlot() && hasLoad();
        if (cargoFull) {
            unloading = true;
        }
        if (needsTool() && !unloading) {
            if (level.getGameTime() < suppliesBlockedUntil) {
                return;
            }
            unloading = true;
        }
        // 1.8.0: a lumberjack or a farmer without its tool fetches one from its chest or storage (a miner must, see needsTool);
        // when there is none, not again for a while
        if (!unloading && !mining() && !android.gear().getItem(0).is(toolTag())
                && level.getGameTime() >= Math.max(toolRetryAt, suppliesBlockedUntil)) {
            unloading = true;
            toolRetryAt = level.getGameTime() + 6000;
        }
        boolean waitingForMine = noSite && own(order) && mining();
        if (waitingForMine && level.getGameTime() >= suppliesBlockedUntil && hasLoad()) {
            unloading = true;
        }
        if (unloading) {
            if (level.getGameTime() >= suppliesBlockedUntil) {
                unload(level);
                return;
            }
            if (cargoFull) {
                android.getNavigation().stop();
                return;
            }
            unloading = false;
        }
        if (waitingForMine) {
            android.getNavigation().stop();
            return;
        }
        if (job != null) {
            doJob(level);
            return;
        }
        if (pickup != null) {
            doPickup();
            return;
        }
        if (!treeBases.isEmpty()) {
            if (RebirthConfig.WORK_REPLANT_SAPLINGS.get()) {
                toPlant.addAll(treeBases);
                while (toPlant.size() > 64) {
                    toPlant.remove(0);
                }
            }
            treeBases.clear();
        }
        // a sapling in its gear goes in as soon as the stump is gone, before the leaves left to cut
        if (!toPlant.isEmpty() && hasSapling() && plantSapling(level)) {
            return;
        }
        while (!queue.isEmpty()) {
            Job next = queue.removeFirst();
            if (blockedJobs.getOrDefault(next.pos().asLong(), 0L) <= level.getGameTime()) {
                job = next;
                approach = 0;
                return;
            }
        }
        if (!toPlant.isEmpty() && plantSapling(level)) {
            return;
        }
        if (!mining() && --pickupWait <= 0) {
            pickupWait = 20;
            pickup = nearestItem(level);
            if (pickup != null) {
                approach = 0;
                return;
            }
        }
        scan(level);
    }

    private void resumeAfterEscape() {
        route.reset();
        abortBreak();
        approach = 0;
    }

    private boolean recoverOrStop(ServerLevel level) {
        if (recovery.afterFailedRoute(level)) {
            resumeAfterEscape();
            return true;
        }
        android.getNavigation().stop();
        return false;
    }

    /** 1.8.0: a falling block (sand, gravel) coming down over it: it steps out from under it, and waits a moment. */
    private boolean underFalling(ServerLevel level) {
        var above = level.getEntitiesOfClass(net.minecraft.world.entity.item.FallingBlockEntity.class,
                android.getBoundingBox().inflate(0.6, 4.0, 0.6).move(0, 2.0, 0));
        if (above.isEmpty()) {
            return false;
        }
        Vec3 away = android.position().subtract(above.get(0).position()).multiply(1, 0, 1);
        if (away.lengthSqr() < 1.0e-4) {
            away = Vec3.directionFromRotation(0, android.getYRot());
        }
        Vec3 to = android.position().add(away.normalize().scale(1.5));
        android.getNavigation().moveTo(to.x, to.y, to.z, 1.3);
        pause = 10;
        return true;
    }

    private int torchSlot() {
        SimpleContainer gear = android.gear();
        for (int i = 1; i < 36; i++) {
            if (gear.getItem(i).is(net.minecraft.world.item.Items.TORCH)) {
                return i;
            }
        }
        return -1;
    }

    /**
     * 1.8.0: a layer of its quarry looked through: the world keeps how far it got (once), and every mineTorchEvery layers a torch
     * goes on the stair. True when that gave it a job.
     */
    private boolean layerDone(ServerLevel level, int layer) {
        if (layer == layerChecked || layer >= deferredMineLayer) {
            return false;
        }
        layerChecked = layer;
        WorkSites sites = WorkSites.get(level.getServer());
        WorkSites.Site site = sites.of(android.getUUID());
        if (site != null && site.kind().equals("mine") && site.progress() < layer + 1) {
            sites.set(android.getUUID(), site.withProgress(layer + 1));
        }
        int every = RebirthConfig.MINE_TORCH_EVERY.get();
        if (every <= 0 || (layer + 1) % every != 0 || torchSlot() < 0) {
            return false;
        }
        BlockPos step = stepOf(layer);
        BlockPos on = step == null ? null : step.above();
        if (on == null || !level.getBlockState(on).isAir() || !level.getBlockState(step).isFaceSturdy(level, step, net.minecraft.core.Direction.UP)) {
            return false;
        }
        job = new Job(Kind.TORCH, on, true);
        approach = 0;
        return true;
    }

    /** The block of the stair left standing in that layer (see isStep), or null when the area has no stair. */
    @Nullable
    private BlockPos stepOf(int layer) {
        int sx = sizeX(), sz = sizeZ();
        if (sx < 3 || sz < 3) {
            return null;
        }
        int index = Math.floorMod(layer, 2 * (sx + sz) - 4);
        int x, z;
        if (index < sx) {
            x = index;
            z = 0;
        } else if (index < sx - 1 + sz) {
            x = sx - 1;
            z = index - (sx - 1);
        } else if (index < 2 * (sx - 1) + sz) {
            x = sx - 1 - (index - (sx - 1 + sz - 1));
            z = sz - 1;
        } else {
            x = 0;
            z = sz - 1 - (index - (2 * (sx - 1) + sz - 1));
        }
        return new BlockPos(minX() + x, maxY() - layer, minZ() + z);
    }

    /** Looks at the next cells for a job; at the end of a pass with nothing done the area is done for now. */
    private void scan(ServerLevel level) {
        int total = cells();
        for (int i = 0; i < SCAN_PER_TICK; i++) {
            if (mining() && own(order) && cursor > 0 && cursor % (sizeX() * sizeZ()) == 0 && layerDone(level, cursor / (sizeX() * sizeZ()) - 1)) {
                return;
            }
            if (cursor >= total) {
                int retryLayer = deferredMineLayer;
                boolean deferred = retryLayer != Integer.MAX_VALUE;
                cursor = deferred ? retryLayer * sizeX() * sizeZ() : 0;
                deferredMineLayer = Integer.MAX_VALUE;
                skipped.clear();
                ignoredItems.clear();
                long now = level.getGameTime();
                blockedJobs.values().removeIf(until -> until <= now);
                blockedPickups.values().removeIf(until -> until <= now);
                if (!toPlant.isEmpty() && !hasSapling() && level.getGameTime() >= saplingRetryAt) {
                    // 1.8.0: stumps to plant again and no sapling: it fetches saplings from its chest or storage (once in a while)
                    saplingRetryAt = level.getGameTime() + 2400;
                    unloading = true;
                    return;
                }
                if (workedThisPass) {
                    workedThisPass = false;
                    return;
                }
                if (hasLoad() && now >= suppliesBlockedUntil) {
                    unloading = true;
                    return;
                }
                if (deferred) {
                    rest = RebirthConfig.WORK_REST_SECONDS.get() * 20;
                    return;
                }
                report(ConsoleAlarm.WORK_DONE, true);
                rest = RebirthConfig.WORK_REST_SECONDS.get() * 20;
                if (own(order) && mining()) {
                    // the quarry is dug out: a new one next time
                    WorkSites.get(level.getServer()).finishMine(android.getUUID());
                    resolvedAt = Long.MIN_VALUE;
                }
                return;
            }
            BlockPos pos = cell(cursor++);
            if (blockedJobs.getOrDefault(pos.asLong(), 0L) > level.getGameTime() || !level.isLoaded(pos)) {
                deferMineLayer(pos);
                continue;
            }
            if (skipped.contains(pos.asLong())) {
                continue;
            }
            Job found = switch (work()) {
                case "lumber" -> lumberJob(level, pos);
                case "farm" -> farmJob(level, pos);
                default -> mineJob(level, pos);
            };
            if (found != null) {
                if (found.kind() == Kind.FILL) {
                    // Recheck the excavation cell after sealing: another stream may still feed it.
                    cursor--;
                }
                job = found;
                approach = 0;
                return;
            }
            if (unloading) {
                if (mining()) {
                    cursor--;
                }
                return;
            }
        }
    }

    private void deferMineLayer(BlockPos pos) {
        if (mining() && inArea(pos)) {
            deferredMineLayer = Math.min(deferredMineLayer, maxY() - pos.getY());
        }
    }

    // ------------------------------------------------------------------ what it may break

    private boolean mayBreak(ServerLevel level, BlockPos pos, BlockState state) {
        if (state.isAir() || !mayBreakCheap(level, pos, state)) {
            return false;
        }
        return mayWorkAt(level, pos) && !CommonHooks.fireBlockBreak(level, GameType.SURVIVAL, standIn(level), pos, state).isCanceled();
    }

    boolean routeObstacle(ServerLevel level, BlockPos pos, BlockState state) {
        return mayBreakCheap(level, pos, state) && !state.is(BlockTags.DOORS) && !state.is(BlockTags.TRAPDOORS)
                && !state.is(Blocks.FARMLAND) && !state.isSignalSource()
                && (!mining() || (!inArea(pos) || !isStep(pos)) && fluidThreat(level, pos) == null);
    }

    /** Returns -1 on denial, 0 while breaking and 1 when the obstacle has been removed. */
    int clearRouteBlock(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!routeObstacle(level, pos, state) || !mayWorkAt(level, pos)) {
            return -1;
        }
        if (!pos.equals(routeBreaking) || state != routeState) {
            cancelRouteBreak();
            routeBreaking = pos;
            routeState = state;
            if (mining()) {
                equipFor(state);
            }
        }
        android.getLookControl().setLookAt(Vec3.atCenterOf(pos));
        routeProgress += breakSpeed(level, pos, state);
        if (level.getGameTime() % 5 == 0) {
            android.workSwing();
            level.destroyBlockProgress(android.getId(), pos, Math.min(9, (int) (routeProgress * 10)));
        }
        if (routeProgress < 1.0f) {
            return 0;
        }
        cancelRouteBreak();
        return mayBreak(level, pos, state) && breakBlock(level, pos, state, true) ? 1 : -1;
    }

    void cancelRouteBreak() {
        if (routeBreaking != null) {
            android.level().destroyBlockProgress(android.getId(), routeBreaking, -1);
            routeBreaking = null;
            routeState = null;
            routeProgress = 0;
        }
    }

    boolean placeRouteBlock(ServerLevel level, BlockPos pos) {
        int slot = fillerSlot();
        if (slot < 0 || !level.isEmptyBlock(pos) || !mayWorkAt(level, pos)) {
            return false;
        }
        ItemStack filler = android.gear().getItem(slot);
        Direction side = routeSupport(level, pos);
        if (side != null) {
            BlockPos support = pos.relative(side);
            FakePlayer player = standIn(level);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos).relative(side, 0.5), side.getOpposite(), support, false);
            if (!filler.useOn(new UseOnContext(level, player, InteractionHand.MAIN_HAND, filler, hit)).consumesAction()
                    || level.isEmptyBlock(pos)) {
                return false;
            }
            android.gear().setChanged();
            android.workSwing();
            used(level);
            return true;
        }
        return false;
    }

    boolean hasRouteSupport(ServerLevel level, BlockPos pos) {
        return routeSupport(level, pos) != null;
    }

    @Nullable
    private static Direction routeSupport(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            BlockPos support = pos.relative(side);
            if (level.isLoaded(support) && level.getBlockState(support).isFaceSturdy(level, support, side.getOpposite())) {
                return side;
            }
        }
        return null;
    }

    /** Off faction land, or on the land of its owner's faction where the owner may use containers. */
    boolean mayWorkAt(ServerLevel level, BlockPos pos) {
        if (MultiblockTracker.contains(level, pos)) {
            return false;
        }
        // 1.8.0: the zones its console marked «do not touch»
        ConsoleBlockEntity console = console(level);
        if (console != null && console.untouchable(pos)) {
            return false;
        }
        Optional<Faction> land = FactionService.territoryAt(level.getServer(), level, pos);
        if (land.isEmpty()) {
            return true;
        }
        UUID owner = android.machineCore().owner();
        return owner != null && land.get().isMember(owner) && land.get().role(owner).canUseContainers();
    }

    /** A player that stands in for the owner when other mods are asked whether a block may be broken. */
    private FakePlayer standIn(ServerLevel level) {
        UUID owner = android.machineCore().owner();
        return FakePlayerFactory.get(level, new GameProfile(owner != null ? owner : android.getUUID(), "[Android]"));
    }

    // ------------------------------------------------------------------ the miner

    @Nullable
    private Job mineJob(ServerLevel level, BlockPos pos) {
        BlockPos wet = fluidThreat(level, pos);
        if (wet != null) {
            return sealJob(level, pos, wet);
        }
        if (isStep(pos)) {
            return stepJob(level, pos);
        }
        if (plugged.contains(pos.asLong())) {
            return null;
        }
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH)) {
            return null;
        }
        if (!mayBreak(level, pos, state)) {
            skipped.add(pos.asLong());
            return null;
        }
        return new Job(Kind.BREAK, pos, false);
    }

    /**
     * 1.9 (owner: stairs of sand and gravel): the stair is the ground left standing, one block a layer, so a step of sand or
     * gravel fell as soon as the layer under it was dug, and a step in a cave was never there. Such a step is made of a filler
     * from its gear (one that is no block to stand on at all, a flower or a torch, too). Without fillers it fetches some and the
     * layer waits.
     */
    @Nullable
    private Job stepJob(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        boolean sound = !MineShaft.falling(state) && state.isFaceSturdy(level, pos, Direction.UP);
        if (sound || skipped.contains(pos.asLong())) {
            return null;
        }
        if (!state.isAir() && !state.canBeReplaced() && !mayBreak(level, pos, state) || !mayWorkAt(level, pos)) {
            skipped.add(pos.asLong());
            return null;
        }
        if (fillerSlot() < 0) {
            wantFillers(level);
            deferMineLayer(pos);
            return null;
        }
        return new Job(Kind.STEP, pos, true);
    }

    /** Whether a cell is in its area. */
    private boolean inArea(BlockPos pos) {
        return pos.getX() >= minX() && pos.getX() <= maxX() && pos.getZ() >= minZ() && pos.getZ() <= maxZ() && pos.getY() >= minY()
                && pos.getY() <= maxY();
    }

    @Nullable
    private BlockPos fluidThreat(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.values()) {
            if (side == Direction.DOWN) {
                continue;
            }
            BlockPos near = pos.relative(side);
            if (wet(level, near)) {
                return near;
            }
            if (pos.getY() == maxY() && side.getAxis().isHorizontal() && !inArea(near) && wet(level, near.above())) {
                return near.above();
            }
        }
        return wet(level, pos) ? pos : null;
    }

    @Nullable
    private Job sealJob(ServerLevel level, BlockPos excavation, BlockPos wet) {
        if (fillerSlot() < 0) {
            wantFillers(level);
        } else {
            BlockPos spring = springOf(level, wet);
            if (canSeal(level, spring)) {
                return new Job(Kind.FILL, spring, true);
            }
            if (canSeal(level, wet)) {
                return new Job(Kind.FILL, wet, true);
            }
        }
        deferMineLayer(excavation);
        return null;
    }

    private boolean canSeal(ServerLevel level, BlockPos pos) {
        if (!wet(level, pos) || skipped.contains(pos.asLong())
                || blockedJobs.getOrDefault(pos.asLong(), 0L) > level.getGameTime() || !mayWorkAt(level, pos)) {
            return false;
        }
        BlockState state = level.getBlockState(pos);
        return state.getBlock() instanceof LiquidBlock || mayBreakCheap(level, pos, state);
    }

    /** The source a flowing liquid comes from (up its stream, at most 64 cells), or the cell itself. */
    private BlockPos springOf(ServerLevel level, BlockPos wet) {
        net.minecraft.world.level.material.FluidState fluid = level.getFluidState(wet);
        if (fluid.isSource()) {
            return wet;
        }
        java.util.ArrayDeque<BlockPos> open = new java.util.ArrayDeque<>();
        Set<Long> seen = new HashSet<>();
        open.add(wet);
        seen.add(wet.asLong());
        while (!open.isEmpty() && seen.size() < 64) {
            BlockPos at = open.poll();
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.values()) {
                if (side == net.minecraft.core.Direction.DOWN) {
                    continue;
                }
                BlockPos next = at.relative(side);
                if (!seen.add(next.asLong()) || !level.isLoaded(next)) {
                    continue;
                }
                net.minecraft.world.level.material.FluidState there = level.getFluidState(next);
                if (there.isEmpty() || !there.getType().isSame(fluid.getType())) {
                    continue;
                }
                if (there.isSource() && canSeal(level, next)) {
                    return next;
                }
                // up the stream: the same level or higher, or from above
                if (side == net.minecraft.core.Direction.UP || there.getAmount() >= level.getFluidState(at).getAmount()) {
                    open.add(next);
                }
            }
        }
        return wet;
    }

    private boolean wet(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) {
            return false;
        }
        var fluid = level.getFluidState(pos);
        return fluid.is(FluidTags.WATER) || fluid.is(FluidTags.LAVA);
    }

    /** No filler for water or lava: to its chest or storage for some. */
    private void wantFillers(ServerLevel level) {
        if (level.getGameTime() >= Math.max(fillerRetryAt, suppliesBlockedUntil)) {
            fillerRetryAt = level.getGameTime() + RETRY_BLOCKED_TICKS;
            unloading = true;
        }
    }

    /**
     * 1.8.0: a miner digs with the tool of its gear that digs that block best: a shovel for dirt, sand, gravel, clay and snow,
     * the pickaxe for stone and ore. It is put in its hand.
     */
    private void equipFor(BlockState state) {
        SimpleContainer gear = android.gear();
        int best = 0;
        float bestSpeed = digSpeed(gear.getItem(0), state);
        for (int i = 1; i < 36; i++) {
            ItemStack stack = gear.getItem(i);
            if (!stack.is(ItemTags.PICKAXES) && !stack.is(ItemTags.SHOVELS)) {
                continue;
            }
            float speed = digSpeed(stack, state);
            if (speed > bestSpeed + 0.01f) {
                best = i;
                bestSpeed = speed;
            }
        }
        if (best != 0) {
            ItemStack hand = gear.getItem(0);
            gear.setItem(0, gear.getItem(best));
            gear.setItem(best, hand);
            gear.setChanged();
        }
    }

    private static float digSpeed(ItemStack tool, BlockState state) {
        if (tool.isEmpty() || !AndroidEntity.usable(tool)) {
            return 0.0f;
        }
        boolean correct = !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
        return Math.max(1.0f, tool.getDestroySpeed(state)) * (correct ? 1.0f : 0.3f);
    }

    /** Its work's tool: the axe, the hoe, the pickaxe; for a miner its shovel too. */
    private boolean workTool(ItemStack stack) {
        return stack.is(toolTag()) || mining() && stack.is(ItemTags.SHOVELS);
    }

    private boolean keepsAll() {
        return !work().equals("mine_ore");
    }

    private static boolean isOre(BlockState state) {
        if (state.is(Tags.Blocks.ORES)) {
            return true;
        }
        String id = BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString();
        return RebirthConfig.WORK_ORE_BLOCKS.get().contains(id);
    }

    /**
     * A block of the fillerBlocks list that can never fall (1.8.0: checked by what the block is, not by the list — sand, gravel,
     * concrete powder and any other falling block are never fillers, even when the list names them).
     */
    public static boolean isFiller(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof BlockItem item
                && RebirthConfig.WORK_FILLER_BLOCKS.get().contains(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString())
                && MineShaft.safeFiller(item.getBlock().defaultBlockState());
    }

    int fillerSlot() {
        SimpleContainer gear = android.gear();
        for (int i = 1; i < 36; i++) {
            if (isFiller(gear.getItem(i))) {
                return i;
            }
        }
        return -1;
    }

    int fillerCount() {
        int count = 0;
        for (int slot = 1; slot < 36; slot++) {
            ItemStack stack = android.gear().getItem(slot);
            if (isFiller(stack)) {
                count += stack.getCount();
            }
        }
        return count;
    }

    // ------------------------------------------------------------------ the lumberjack

    @Nullable
    private Job lumberJob(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(BlockTags.LOGS) || level.getBlockState(pos.below()).is(BlockTags.LOGS)) {
            return null;
        }
        List<BlockPos> logs = tree(level, pos);
        if (logs.isEmpty()) {
            skipped.add(pos.asLong());
            return null;
        }
        int bottom = logs.stream().mapToInt(BlockPos::getY).min().orElse(pos.getY());
        for (BlockPos log : logs) {
            if (log.getY() == bottom && !level.getBlockState(log.below()).is(BlockTags.LOGS)) {
                treeBases.add(log);
            }
        }
        logs.sort(Comparator.comparingInt((BlockPos p) -> p.getY()).thenComparingDouble(p -> p.distSqr(pos)));
        for (BlockPos log : logs) {
            queue.add(new Job(Kind.BREAK, log, true));
        }
        if (RebirthConfig.WORK_CUT_LEAVES.get()) {
            for (BlockPos leaf : leaves(level, logs)) {
                queue.add(new Job(Kind.BREAK, leaf, true));
            }
        }
        return queue.poll();
    }

    /** The logs of the tree standing on this log, or none when it has no natural leaves (a building) or may not be felled. */
    private List<BlockPos> tree(ServerLevel level, BlockPos base) {
        List<BlockPos> logs = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        Deque<BlockPos> open = new ArrayDeque<>();
        open.add(base);
        seen.add(base.asLong());
        boolean natural = false;
        while (!open.isEmpty() && logs.size() < TREE_LOGS) {
            BlockPos log = open.poll();
            BlockState state = level.getBlockState(log);
            if (!mayBreak(level, log, state)) {
                return List.of();
            }
            logs.add(log);
            for (Direction side : Direction.values()) {
                if (naturalLeaves(level.getBlockState(log.relative(side)))) {
                    natural = true;
                }
            }
            for (BlockPos near : BlockPos.betweenClosed(log.offset(-1, 0, -1), log.offset(1, 1, 1))) {
                if (near.getY() < base.getY() || near.getX() < minX() - 6 || near.getX() > maxX() + 6 || near.getZ() < minZ() - 6
                        || near.getZ() > maxZ() + 6 || !seen.add(near.asLong()) || !level.isLoaded(near)) {
                    continue;
                }
                if (level.getBlockState(near).is(BlockTags.LOGS)) {
                    open.add(near.immutable());
                }
            }
        }
        return natural ? logs : List.of();
    }

    private static boolean naturalLeaves(BlockState state) {
        return state.is(BlockTags.LEAVES) && state.hasProperty(LeavesBlock.PERSISTENT) && !state.getValue(LeavesBlock.PERSISTENT);
    }

    /** The natural leaves close to the felled logs (not those of the trees around). */
    private List<BlockPos> leaves(ServerLevel level, List<BlockPos> logs) {
        List<BlockPos> found = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        for (BlockPos log : logs) {
            for (BlockPos near : BlockPos.betweenClosed(log.offset(-3, -1, -3), log.offset(3, 3, 3))) {
                if (found.size() >= TREE_LEAVES) {
                    break;
                }
                if (seen.add(near.asLong()) && level.isLoaded(near) && naturalLeaves(level.getBlockState(near))
                        && mayWorkAt(level, near)) {
                    found.add(near.immutable());
                }
            }
        }
        found.sort(Comparator.comparingInt((BlockPos p) -> p.getY()).reversed());
        return found;
    }

    /** The sapling of the kind of the felled tree when it has one, else any. */
    private boolean hasSapling() {
        for (int i = 1; i < 36; i++) {
            if (android.gear().getItem(i).is(ItemTags.SAPLINGS)) {
                return true;
            }
        }
        return false;
    }

    private boolean plantSapling(ServerLevel level) {
        BlockPos pos = toPlant.get(0);
        if (level.isLoaded(pos) && level.getBlockState(pos).is(BlockTags.LOGS)) {
            // the stump is still to be cut: the next sapling first, this one later
            if (toPlant.size() > 1) {
                toPlant.add(toPlant.remove(0));
            }
            return false;
        }
        if (!level.isLoaded(pos) || !level.getBlockState(pos).canBeReplaced() || !level.getBlockState(pos).getFluidState().isEmpty()
                || !mayWorkAt(level, pos)) {
            toPlant.remove(0);
            return true;
        }
        int slot = -1;
        for (int i = 1; i < 36 && slot < 0; i++) {
            ItemStack stack = android.gear().getItem(i);
            if (stack.is(ItemTags.SAPLINGS) && stack.getItem() instanceof BlockItem item && item.getBlock().defaultBlockState().canSurvive(level, pos)) {
                slot = i;
            }
        }
        if (slot < 0) {
            return false;
        }
        if (!reach(pos, false)) {
            if (++approach > GIVE_UP_TICKS || route.blocked()) {
                if (recoverOrStop(level)) {
                    return true;
                }
                toPlant.remove(0);
                approach = 0;
                route.reset();
            }
            return true;
        }
        approach = 0;
        ItemStack sapling = android.gear().getItem(slot);
        level.setBlockAndUpdate(pos, ((BlockItem) sapling.getItem()).getBlock().defaultBlockState());
        level.playSound(null, pos, SoundEvents.GRASS_PLACE, SoundSource.BLOCKS, 1.0f, 0.8f);
        sapling.shrink(1);
        android.gear().setChanged();
        android.workSwing();
        toPlant.remove(0);
        return true;
    }

    // ------------------------------------------------------------------ the farmer

    @Nullable
    private Job farmJob(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        Block block = state.getBlock();
        boolean ripe = block instanceof CropBlock crop && crop.isMaxAge(state)
                || block instanceof NetherWartBlock && state.getValue(NetherWartBlock.AGE) >= NetherWartBlock.MAX_AGE
                || block instanceof CocoaBlock && state.getValue(CocoaBlock.AGE) >= CocoaBlock.MAX_AGE
                || (state.is(Blocks.MELON) || state.is(Blocks.PUMPKIN)) && attachedFruit(level, pos);
        if (ripe) {
            return mayBreak(level, pos, state) ? new Job(Kind.BREAK, pos, false) : skip(pos);
        }
        if (block instanceof SweetBerryBushBlock && state.getValue(SweetBerryBushBlock.AGE) >= 2) {
            return mayWorkAt(level, pos) ? new Job(Kind.BERRIES, pos, false) : skip(pos);
        }
        if ((block instanceof SugarCaneBlock || block instanceof BambooStalkBlock) && level.getBlockState(pos.below()).is(block)
                && !level.getBlockState(pos.below(2)).is(block)) {
            // the cane above the lowest block, from the top down
            List<BlockPos> column = new ArrayList<>();
            for (BlockPos up = pos; level.getBlockState(up).is(block) && column.size() < 32; up = up.above()) {
                column.add(up);
            }
            for (int i = column.size() - 1; i >= 0; i--) {
                if (!mayBreak(level, column.get(i), level.getBlockState(column.get(i)))) {
                    queue.clear();
                    return skip(pos);
                }
                queue.add(new Job(Kind.BREAK, column.get(i), true));
            }
            return queue.poll();
        }
        if (state.isAir() && (level.getBlockState(pos.below()).is(Blocks.FARMLAND) || level.getBlockState(pos.below()).is(Blocks.SOUL_SAND))
                && seedSlot(level, pos) >= 0 && mayWorkAt(level, pos)) {
            return new Job(Kind.PLANT, pos, false);
        }
        if (RebirthConfig.WORK_TILL.get() && android.gear().getItem(0).is(ItemTags.HOES) && tillable(state)
                && level.getBlockState(pos.above()).isAir() && mayWorkAt(level, pos)) {
            return new Job(Kind.TILL, pos, false);
        }
        return null;
    }

    @Nullable
    private Job skip(BlockPos pos) {
        skipped.add(pos.asLong());
        return null;
    }

    private static boolean tillable(BlockState state) {
        return state.is(Blocks.DIRT) || state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT_PATH);
    }

    /** A melon or a pumpkin that grew from a stem (not one set as a block). */
    private static boolean attachedFruit(ServerLevel level, BlockPos pos) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockState near = level.getBlockState(pos.relative(side));
            if (near.getBlock() instanceof AttachedStemBlock && near.getValue(AttachedStemBlock.FACING) == side.getOpposite()) {
                return true;
            }
        }
        return false;
    }

    /** A slot of its gear with a seed that grows here (on farmland or soul sand), or -1. */
    private int seedSlot(ServerLevel level, BlockPos pos) {
        for (int i = 1; i < 36; i++) {
            ItemStack stack = android.gear().getItem(i);
            if (stack.getItem() instanceof BlockItem item && (item.getBlock() instanceof CropBlock || item.getBlock() instanceof NetherWartBlock)
                    && item.getBlock().defaultBlockState().canSurvive(level, pos)) {
                return i;
            }
        }
        return -1;
    }

    /** What it plants again where a crop was: the crop's own seed from its gear, if it has one. */
    private void replant(ServerLevel level, BlockPos pos, BlockState was) {
        Block block = was.getBlock();
        if (!(block instanceof CropBlock || block instanceof NetherWartBlock || block instanceof CocoaBlock)) {
            return;
        }
        Item seed = block.asItem();
        for (int i = 1; i < 36; i++) {
            ItemStack stack = android.gear().getItem(i);
            if (stack.is(seed)) {
                BlockState planted = block instanceof CropBlock crop ? crop.getStateForAge(0)
                        : block instanceof CocoaBlock ? was.setValue(CocoaBlock.AGE, 0) : block.defaultBlockState();
                if (planted.canSurvive(level, pos)) {
                    level.setBlockAndUpdate(pos, planted);
                    level.playSound(null, pos, SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0f, 1.0f);
                    stack.shrink(1);
                    android.gear().setChanged();
                }
                return;
            }
        }
    }

    // ------------------------------------------------------------------ doing a job

    /** Whether it reaches the block from where it stands; if not, it walks there. */
    private boolean reach(BlockPos pos, boolean tall) {
        Vec3 center = Vec3.atCenterOf(pos);
        if (withinReach(android.position(), center, tall)) {
            route.reset();
            android.getNavigation().stop();
            android.getLookControl().setLookAt(center.x, center.y, center.z);
            return true;
        }
        if (route.walk((ServerLevel) android.level(), new Vec3(center.x, tall ? android.getY() : pos.getY() + 1, center.z), pos,
                feet -> withinReach(Vec3.atBottomCenterOf(feet), center, tall), 1.0)) {
            approach = 0;
        }
        return false;
    }

    private boolean withinReach(Vec3 feet, Vec3 center, boolean tall) {
        return tall
                ? Math.pow(feet.x - center.x, 2) + Math.pow(feet.z - center.z, 2) <= REACH * REACH && Math.abs(center.y - feet.y) < 40
                : feet.add(0, android.getEyeHeight(), 0).distanceToSqr(center) <= REACH * REACH;
    }

    private boolean canUseContainer(Vec3 feet, BlockPos pos) {
        if (feet.distanceToSqr(Vec3.atCenterOf(pos)) > 6.25) {
            return false;
        }
        BlockHitResult hit = android.level().clip(new ClipContext(feet.add(0, android.getEyeHeight(), 0), Vec3.atCenterOf(pos),
                ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, android));
        return hit.getType() == net.minecraft.world.phys.HitResult.Type.MISS || hit.getBlockPos().equals(pos);
    }

    private void doJob(ServerLevel level) {
        Job now = job;
        BlockState state = level.getBlockState(now.pos());
        if (!level.isLoaded(now.pos()) || !mayWorkAt(level, now.pos())) {
            if (!level.isLoaded(now.pos())) {
                deferMineLayer(now.pos());
            }
            skipped.add(now.pos().asLong());
            finishJob(false);
            return;
        }
        if (now.kind() == Kind.BREAK && mining() && overDrop(level, now.pos())) {
            return;
        }
        if (!reach(now.pos(), now.tall())) {
            if (++approach > GIVE_UP_TICKS || route.blocked()) {
                if (!recoverOrStop(level)) {
                    blockedJobs.put(now.pos().asLong(), level.getGameTime() + RETRY_BLOCKED_TICKS);
                    deferMineLayer(now.pos());
                    skipped.add(now.pos().asLong());
                    finishJob(false);
                }
            }
            return;
        }
        switch (now.kind()) {
            case BREAK -> {
                if (mining() && fluidThreat(level, now.pos()) != null) {
                    cursor = Math.max(0, cursor - 1);
                    finishJob(false);
                    return;
                }
                if (state.isAir() || !mayBreakCheap(level, now.pos(), state)) {
                    finishJob(false);
                    return;
                }
                if (progress == 0.0f && mining()) {
                    equipFor(state);
                }
                progress += breakSpeed(level, now.pos(), state);
                if (level.getGameTime() % 5 == 0) {
                    android.workSwing();
                }
                int next = (int) (progress * 10.0f);
                if (next != stage && progress < 1.0f) {
                    stage = next;
                    level.destroyBlockProgress(android.getId(), now.pos(), stage);
                }
                if (progress >= 1.0f) {
                    finishJob(breakBlock(level, now.pos(), state, false));
                    // leaves go one after another; other blocks with a short pause
                    pause = state.is(BlockTags.LEAVES) ? 1 : 5;
                }
            }
            case BERRIES -> {
                if (!(state.getBlock() instanceof SweetBerryBushBlock) || state.getValue(SweetBerryBushBlock.AGE) < 2) {
                    finishJob(false);
                    return;
                }
                int age = state.getValue(SweetBerryBushBlock.AGE);
                store(new ItemStack(net.minecraft.world.item.Items.SWEET_BERRIES, 1 + level.random.nextInt(2) + (age == 3 ? 1 : 0)));
                level.setBlockAndUpdate(now.pos(), state.setValue(SweetBerryBushBlock.AGE, 1));
                level.playSound(null, now.pos(), SoundEvents.SWEET_BERRY_BUSH_PICK_BERRIES, SoundSource.BLOCKS, 1.0f, 0.8f + level.random.nextFloat() * 0.4f);
                android.workSwing();
                used(level);
                finishJob(true);
            }
            case PLANT -> {
                int slot = seedSlot(level, now.pos());
                if (slot >= 0 && state.isAir()) {
                    ItemStack seed = android.gear().getItem(slot);
                    level.setBlockAndUpdate(now.pos(), ((BlockItem) seed.getItem()).getBlock().defaultBlockState());
                    level.playSound(null, now.pos(), SoundEvents.CROP_PLANTED, SoundSource.BLOCKS, 1.0f, 1.0f);
                    seed.shrink(1);
                    android.gear().setChanged();
                    android.workSwing();
                }
                finishJob(slot >= 0);
            }
            case FILL -> {
                boolean sealed = sealLiquid(level, now.pos(), state);
                if (!sealed && wet(level, now.pos())) {
                    blockedJobs.put(now.pos().asLong(), level.getGameTime() + RETRY_BLOCKED_TICKS);
                }
                finishJob(sealed);
            }
            case STEP -> {
                boolean done = false;
                if (fillerSlot() >= 0 && (state.isAir() || state.canBeReplaced()
                        || mayBreakCheap(level, now.pos(), state) && breakBlock(level, now.pos(), state, false))) {
                    // the slot again: what the broken block dropped went into the gear
                    ItemStack filler = android.gear().getItem(fillerSlot());
                    if (level.setBlockAndUpdate(now.pos(), ((BlockItem) filler.getItem()).getBlock().defaultBlockState())) {
                        filler.shrink(1);
                        android.gear().setChanged();
                        level.playSound(null, now.pos(), SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
                        android.workSwing();
                        used(level);
                        done = true;
                    }
                }
                if (!done) {
                    skipped.add(now.pos().asLong());
                }
                finishJob(done);
            }
            case TORCH -> {
                int slot = torchSlot();
                BlockState torch = net.minecraft.world.level.block.Blocks.TORCH.defaultBlockState();
                if (slot >= 0 && state.isAir() && torch.canSurvive(level, now.pos())) {
                    level.setBlockAndUpdate(now.pos(), torch);
                    level.playSound(null, now.pos(), SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
                    android.gear().getItem(slot).shrink(1);
                    android.gear().setChanged();
                    android.workSwing();
                }
                finishJob(slot >= 0);
            }
            case TILL -> {
                ItemStack hoe = android.gear().getItem(0);
                if (!tillable(state) || !hoe.is(ItemTags.HOES) || !level.getBlockState(now.pos().above()).isAir()) {
                    finishJob(false);
                    return;
                }
                level.setBlockAndUpdate(now.pos(), Blocks.FARMLAND.defaultBlockState());
                level.playSound(null, now.pos(), SoundEvents.HOE_TILL, SoundSource.BLOCKS, 1.0f, 1.0f);
                wear(level, hoe);
                android.workSwing();
                finishJob(true);
            }
        }
    }

    /**
     * 1.9 (owner: a miner fell into a cave): it stands on the block it is to break and under that a drop deeper than it takes
     * (safeDropBlocks) opens: it steps off to a place beside it within reach first. True while it does; with no such place, or
     * after GIVE_UP_TICKS, it breaks it from where it stands (a pillar gets it out again, see AndroidRoute#pillar).
     */
    private boolean overDrop(ServerLevel level, BlockPos pos) {
        if (!android.onGround() || !android.getOnPos().equals(pos) || approach > GIVE_UP_TICKS) {
            return false;
        }
        int drop = 0;
        BlockPos.MutableBlockPos below = pos.below().mutable();
        int safe = MachineNavigation.safeDrop();
        while (drop <= safe && !level.isOutsideBuildHeight(below) && level.getBlockState(below).getCollisionShape(level, below).isEmpty()) {
            drop++;
            below.move(0, -1, 0);
        }
        if (drop <= safe) {
            return false;
        }
        Vec3 center = Vec3.atCenterOf(pos);
        BlockPos best = null;
        double bestDistance = Double.MAX_VALUE;
        for (BlockPos feet : BlockPos.betweenClosed(pos.offset(-3, 0, -3), pos.offset(3, 2, 3))) {
            if (feet.getX() == pos.getX() && feet.getZ() == pos.getZ() || !AndroidRoute.hasFloor(level, feet.below())
                    || !AndroidRoute.passable(level, feet) || !AndroidRoute.passable(level, feet.above())
                    || !withinReach(Vec3.atBottomCenterOf(feet), center, false)) {
                continue;
            }
            double distance = android.position().distanceToSqr(Vec3.atBottomCenterOf(feet));
            if (distance < bestDistance) {
                bestDistance = distance;
                best = feet.immutable();
            }
        }
        if (best == null) {
            return false;
        }
        approach++;
        if (android.getNavigation().isDone()) {
            // to that very cell (a search with the vanilla reach of a block ends where it stands, next to it)
            net.minecraft.world.level.pathfinder.Path path = android.getNavigation().createPath(best, 0);
            if (path != null && path.canReach()) {
                android.getNavigation().moveTo(path, 1.0);
            } else {
                android.getMoveControl().setWantedPosition(best.getX() + 0.5, best.getY(), best.getZ() + 0.5, 1.0);
            }
        }
        return true;
    }

    private boolean sealLiquid(ServerLevel level, BlockPos pos, BlockState state) {
        int slot = fillerSlot();
        if (slot < 0) {
            wantFillers(level);
            return false;
        }
        if (!canSeal(level, pos)) {
            return false;
        }
        if (!(state.getBlock() instanceof LiquidBlock) && !state.canBeReplaced()
                && (!mayBreak(level, pos, state) || !breakBlock(level, pos, state, false))) {
            return false;
        }
        ItemStack filler = android.gear().getItem(slot);
        if (!level.setBlockAndUpdate(pos, ((BlockItem) filler.getItem()).getBlock().defaultBlockState())) {
            return false;
        }
        if (!inArea(pos)) {
            plugged.add(pos.asLong());
        }
        filler.shrink(1);
        android.gear().setChanged();
        level.playSound(null, pos, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 1.0f, 1.0f);
        android.workSwing();
        return true;
    }

    /** The checks that may change while it breaks (the rest were made when the job was found). */
    private static boolean mayBreakCheap(ServerLevel level, BlockPos pos, BlockState state) {
        return !state.hasBlockEntity() && !state.is(PROTECTED) && !MultiblockTracker.contains(level, pos)
                && state.getDestroySpeed(level, pos) >= 0.0f;
    }

    private void finishJob(boolean done) {
        abortBreak();
        route.reset();
        job = null;
        approach = 0;
        if (done) {
            workedThisPass = true;
            report(ConsoleAlarm.WORK_DONE, false);
        }
    }

    private void abortBreak() {
        if (job != null && stage >= 0) {
            android.level().destroyBlockProgress(android.getId(), job.pos(), -1);
        }
        progress = 0.0f;
        stage = -1;
    }

    /** What a player with the tool in hand breaks in a tick, times the work speed of its body class. */
    private float breakSpeed(ServerLevel level, BlockPos pos, BlockState state) {
        float hardness = state.getDestroySpeed(level, pos);
        if (hardness <= 0.0f) {
            return 1.0f;
        }
        ItemStack tool = android.gear().getItem(0);
        if (!AndroidEntity.usable(tool)) {
            tool = ItemStack.EMPTY;
        }
        boolean correct = !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
        float speed = Math.max(1.0f, tool.getDestroySpeed(state));
        return speed / hardness / (correct ? 30.0f : 100.0f) * RebirthConfig.androidStats(android.getBodyClass()).workSpeed().get().floatValue();
    }

    private boolean breakBlock(ServerLevel level, BlockPos pos, BlockState state, boolean path) {
        if (level.getBlockState(pos) != state || !mayBreakCheap(level, pos, state) || !mayWorkAt(level, pos)) {
            return false;
        }
        ItemStack tool = android.gear().getItem(0);
        if (!AndroidEntity.usable(tool)) {
            tool = ItemStack.EMPTY;
        }
        boolean keep = path || !mining() || keepsAll() || isOre(state);
        boolean correct = !state.requiresCorrectToolForDrops() || tool.isCorrectToolForDrops(state);
        List<ItemStack> drops = correct && (keep || fillerCount() < RebirthConfig.WORK_KEEP_SEEDS.get())
                ? Block.getDrops(state, level, pos, level.getBlockEntity(pos), android, tool) : List.of();
        if (!keep) {
            // 1.9: "ores only" still keeps a few fillers, else water and lava it meets could never be plugged and the blocks by them
            // stayed for ever
            drops = drops.stream().filter(AndroidWork::isFiller).toList();
        }
        if (!level.destroyBlock(pos, false, android)) {
            return false;
        }
        drops.forEach(this::store);
        if (state.getDestroySpeed(level, pos) != 0.0f) {
            wear(level, tool);
        }
        if (!path) {
            replant(level, pos, state);
        }
        used(level);
        return true;
    }

    /**
     * 1.9 (owner): one use of its tool wears it by [garrison.work] toolWear of a player's: the share adds up, and every whole
     * point is one point of wear (Unbreaking still counts on top).
     */
    private void wear(ServerLevel level, ItemStack tool) {
        if (tool.isEmpty() || !tool.isDamageableItem()) {
            return;
        }
        toolWear += RebirthConfig.WORK_TOOL_WEAR.get().floatValue();
        if (toolWear < 1.0f) {
            return;
        }
        int points = (int) toolWear;
        toolWear -= points;
        tool.hurtAndBreak(points, level, android, item -> {
        });
        android.gear().setChanged();
    }

    private void used(ServerLevel level) {
        if (BodyPower.enabled()) {
            android.setCharge(android.charge() - (float) (RebirthConfig.WORK_ENERGY_PER_BLOCK.get() * BodyPower.useMultiplier(android.getBodyClass())));
        }
    }

    // ------------------------------------------------------------------ its gear

    /** Puts what it got into its gear (never the hand, the armor or the off hand); what does not fit lies where it is, and it goes to unload. */
    private void store(ItemStack stack) {
        ItemStack left = insert(android.gear(), stack.copy());
        if (!left.isEmpty()) {
            android.spawnAtLocation(left);
            unloading = true;
        } else if (!hasFreeCargoSlot()) {
            unloading = true;
        }
    }

    static ItemStack insert(SimpleContainer gear, ItemStack stack) {
        for (int i = 1; i < 36 && !stack.isEmpty(); i++) {
            ItemStack there = gear.getItem(i);
            if (!there.isEmpty() && ItemStack.isSameItemSameComponents(there, stack) && there.getCount() < there.getMaxStackSize()) {
                int moved = Math.min(stack.getCount(), there.getMaxStackSize() - there.getCount());
                there.grow(moved);
                stack.shrink(moved);
            }
        }
        for (int i = 1; i < 36 && !stack.isEmpty(); i++) {
            if (gear.getItem(i).isEmpty()) {
                gear.setItem(i, stack.split(stack.getMaxStackSize()));
            }
        }
        gear.setChanged();
        return stack;
    }

    private boolean hasFreeCargoSlot() {
        for (int i = 1; i < 36; i++) {
            if (android.gear().getItem(i).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private TagKey<Item> toolTag() {
        return switch (work()) {
            case "lumber" -> ItemTags.AXES;
            case "farm" -> ItemTags.HOES;
            default -> ItemTags.PICKAXES;
        };
    }

    /** The miner cannot work without a pickaxe; the lumberjack fells by hand and the farmer needs a hoe only to till. */
    private boolean needsTool() {
        if (!mining()) {
            return false;
        }
        for (int i = 0; i < 36; i++) {
            if (android.gear().getItem(i).is(ItemTags.PICKAXES)) {
                return false;
            }
        }
        return true;
    }

    /** How many of this it keeps when it hands in: its tools, and a few seeds, saplings or fillers of a kind. */
    private int keep(ItemStack stack) {
        if (workTool(stack)) {
            return Integer.MAX_VALUE;
        }
        if (RebirthConfig.WORK_BUILD_PATH.get() && isFiller(stack)) {
            return RebirthConfig.WORK_KEEP_SEEDS.get();
        }
        boolean wanted = switch (work()) {
            case "lumber" -> stack.is(ItemTags.SAPLINGS);
            case "farm" -> stack.getItem() instanceof BlockItem item && (item.getBlock() instanceof CropBlock || item.getBlock() instanceof NetherWartBlock
                    || item.getBlock() instanceof CocoaBlock);
            default -> isFiller(stack) || stack.is(net.minecraft.world.item.Items.TORCH);
        };
        return wanted ? RebirthConfig.WORK_KEEP_SEEDS.get() : 0;
    }

    /** Whether it carries anything it would hand in. */
    private boolean hasLoad() {
        Map<Item, Integer> kept = new HashMap<>();
        for (int i = 1; i < 36; i++) {
            ItemStack stack = android.gear().getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            int already = kept.getOrDefault(stack.getItem(), 0);
            if (already + stack.getCount() > keep(stack)) {
                return true;
            }
            kept.put(stack.getItem(), already + stack.getCount());
        }
        return false;
    }

    /** To the chest: hands in its load, takes a tool if it needs one; a full or lost chest, or no tool, is reported. */
    private void unload(ServerLevel level) {
        BlockPos chest = task.chest().get();
        if (!level.isLoaded(chest)) {
            if (++approach > GIVE_UP_TICKS) {
                postponeSupplies(level);
            }
            return;
        }
        IItemHandler handler = level.getCapability(Capabilities.ItemHandler.BLOCK, chest, null);
        if (handler == null) {
            postponeSupplies(level);
            return;
        }
        if (!canUseContainer(android.position(), chest)) {
            if (route.walk(level, Vec3.atBottomCenterOf(chest), chest, feet -> canUseContainer(Vec3.atBottomCenterOf(feet), chest), 1.0)) {
                approach = 0;
            }
            if (++approach > GIVE_UP_TICKS * 2 || route.blocked()) {
                if (!recoverOrStop(level)) {
                    postponeSupplies(level);
                }
            }
            return;
        }
        approach = 0;
        route.reset();
        android.getNavigation().stop();
        android.getLookControl().setLookAt(Vec3.atCenterOf(chest));
        boolean full = handIn(handler);
        boolean tool = takeTool(handler);
        if (mining()) {
            takeShovel(handler);
        }
        takeSupplies(handler);
        android.workSwing();
        level.playSound(null, chest, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5f, 1.0f);
        report(ConsoleAlarm.CHEST_FULL, full);
        report(ConsoleAlarm.NO_TOOL, mining() && !tool);
        unloading = false;
        suppliesBlockedUntil = 0;
        if (full) {
            postponeSupplies(level);
        } else if (mining() && !tool) {
            rest = RebirthConfig.WORK_REST_SECONDS.get() * 20;
        }
    }

    private void postponeSupplies(ServerLevel level) {
        approach = 0;
        route.reset();
        android.getNavigation().stop();
        suppliesBlockedUntil = level.getGameTime() + RETRY_BLOCKED_TICKS;
        toolRetryAt = Math.min(toolRetryAt, suppliesBlockedUntil);
        report(ConsoleAlarm.CHEST_FULL, true);
        unloading = false;
    }

    /** Hands in all but what it keeps; true when the chest had no room for all of it. */
    private boolean handIn(IItemHandler handler) {
        Map<Item, Integer> kept = new HashMap<>();
        boolean full = false;
        SimpleContainer gear = android.gear();
        for (int i = 1; i < 36; i++) {
            ItemStack stack = gear.getItem(i);
            if (stack.isEmpty()) {
                continue;
            }
            int already = kept.getOrDefault(stack.getItem(), 0);
            int stays = Math.max(0, Math.min(stack.getCount(), keep(stack) - already));
            kept.put(stack.getItem(), already + stays);
            if (stays >= stack.getCount()) {
                continue;
            }
            ItemStack out = stack.copyWithCount(stack.getCount() - stays);
            ItemStack left = ItemHandlerHelper.insertItem(handler, out, false);
            full |= !left.isEmpty();
            stack.setCount(stays + left.getCount());
        }
        gear.setChanged();
        return full;
    }

    /**
     * 1.8.0: takes what its work uses up from the chest or storage, up to what it keeps: saplings, seeds, fillers (that never
     * fall) and torches.
     */
    private void takeSupplies(IItemHandler handler) {
        SimpleContainer gear = android.gear();
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            ItemStack there = handler.getStackInSlot(slot);
            int keep = there.isEmpty() || workTool(there) ? 0 : keep(there);
            if (keep <= 0) {
                continue;
            }
            int have = 0;
            for (int i = 1; i < 36; i++) {
                if (ItemStack.isSameItemSameComponents(gear.getItem(i), there)) {
                    have += gear.getItem(i).getCount();
                }
            }
            if (have >= keep) {
                continue;
            }
            ItemStack taken = handler.extractItem(slot, keep - have, false);
            ItemStack left = insert(gear, taken);
            if (!left.isEmpty()) {
                ItemHandlerHelper.insertItem(handler, left, false);
            }
        }
    }

    /** 1.8.0: a miner with no shovel takes one from its chest or storage, when there is one. */
    private void takeShovel(IItemHandler handler) {
        SimpleContainer gear = android.gear();
        for (int i = 0; i < 36; i++) {
            if (gear.getItem(i).is(ItemTags.SHOVELS)) {
                return;
            }
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).is(ItemTags.SHOVELS)) {
                ItemStack taken = handler.extractItem(slot, 1, false);
                ItemStack left = insert(gear, taken);
                if (!left.isEmpty()) {
                    ItemHandlerHelper.insertItem(handler, left, false);
                }
                return;
            }
        }
    }

    /** Takes the tool of its work from the chest when its hand has none; true when it has one now. */
    private boolean takeTool(IItemHandler handler) {
        SimpleContainer gear = android.gear();
        if (gear.getItem(0).is(toolTag())) {
            return true;
        }
        for (int i = 1; i < 36; i++) {
            if (gear.getItem(i).is(toolTag())) {
                ItemStack hand = gear.getItem(0);
                gear.setItem(0, gear.getItem(i));
                gear.setItem(i, hand);
                return true;
            }
        }
        for (int slot = 0; slot < handler.getSlots(); slot++) {
            if (handler.getStackInSlot(slot).is(toolTag())) {
                ItemStack taken = handler.extractItem(slot, 1, false);
                if (taken.isEmpty()) {
                    continue;
                }
                ItemStack hand = gear.getItem(0);
                gear.setItem(0, taken);
                if (!hand.isEmpty()) {
                    ItemStack left = insert(gear, hand);
                    if (!left.isEmpty()) {
                        left = ItemHandlerHelper.insertItem(handler, left, false);
                    }
                    if (!left.isEmpty()) {
                        android.spawnAtLocation(left);
                    }
                }
                return true;
            }
        }
        return false;
    }

    // ------------------------------------------------------------------ picking up

    /** The nearest item lying in its area that it can pick up, or null. */
    @Nullable
    private ItemEntity nearestItem(ServerLevel level) {
        AABB area = new AABB(minX() - 4, minY() - 4, minZ() - 4, maxX() + 5, maxY() + 12, maxZ() + 5);
        ItemEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (ItemEntity item : level.getEntitiesOfClass(ItemEntity.class, area, item -> item.isAlive() && !item.hasPickUpDelay()
                && !ignoredItems.contains(item.getUUID()) && blockedPickups.getOrDefault(item.getUUID(), 0L) <= level.getGameTime())) {
            double distance = android.distanceToSqr(item);
            if (distance < bestDistance) {
                best = item;
                bestDistance = distance;
            }
        }
        return best;
    }

    private void doPickup() {
        ItemEntity item = pickup;
        if (item == null || !item.isAlive()) {
            pickup = null;
            route.reset();
            return;
        }
        if (android.distanceToSqr(item) > 2.25) {
            if (route.walk((ServerLevel) android.level(), item.position(), item.blockPosition(),
                    feet -> Vec3.atBottomCenterOf(feet).distanceToSqr(item.position()) <= 2.25, 1.0)) {
                approach = 0;
            }
            if (++approach > GIVE_UP_TICKS || route.blocked()) {
                ServerLevel level = (ServerLevel) android.level();
                if (!recoverOrStop(level)) {
                    blockedPickups.put(item.getUUID(), level.getGameTime() + RETRY_BLOCKED_TICKS);
                    ignoredItems.add(item.getUUID());
                    pickup = null;
                    route.reset();
                }
            }
            return;
        }
        ItemStack left = insert(android.gear(), item.getItem().copy());
        android.take(item, item.getItem().getCount() - left.getCount());
        if (left.isEmpty()) {
            item.discard();
        } else {
            item.setItem(left);
            ignoredItems.add(item.getUUID());
            unloading = true;
        }
        pickup = null;
        route.reset();
        approach = 0;
    }

    // ------------------------------------------------------------------ attacked

    /** Hit by someone: it drops the work and runs to its chest for a while; the console hears of the fight. */
    void attacked() {
        if (!active()) {
            return;
        }
        reset();
        queue.clear();
        flee = RebirthConfig.WORK_FLEE_SECONDS.get() * 20;
    }

    void stop() {
        abortBreak();
        route.reset();
        if (job != null) {
            // the job is found again on the next look
            job = null;
        }
        android.getNavigation().stop();
    }

    // ------------------------------------------------------------------ saving

    void save(CompoundTag tag) {
        CompoundTag work = new CompoundTag();
        MachineTask.CODEC.encodeStart(NbtOps.INSTANCE, task).result().ifPresent(found -> work.put("Task", found));
        work.putInt("Cursor", cursor);
        if (deferredMineLayer != Integer.MAX_VALUE) {
            work.putInt("DeferredMineLayer", deferredMineLayer);
        }
        work.putLongArray("Plugged", plugged.stream().mapToLong(Long::longValue).toArray());
        work.putLongArray("Plant", toPlant.stream().mapToLong(BlockPos::asLong).toArray());
        int alarms = 0;
        for (ConsoleAlarm alarm : raised) {
            alarms |= 1 << alarm.ordinal();
        }
        work.putInt("Raised", alarms);
        tag.put("Work", work);
    }

    void load(CompoundTag tag) {
        CompoundTag work = tag.getCompound("Work");
        task = work.contains("Task") ? MachineTask.CODEC.parse(NbtOps.INSTANCE, work.get("Task")).result().orElse(MachineTask.STAND_DOWN)
                : MachineTask.STAND_DOWN;
        cursor = work.getInt("Cursor");
        deferredMineLayer = work.contains("DeferredMineLayer") ? work.getInt("DeferredMineLayer") : Integer.MAX_VALUE;
        // 1.8.0: for an order of its own the saved task is what it made of it: found again after loading
        order = own(task) ? MachineTask.STAND_DOWN : task;
        plugged.clear();
        for (long pos : work.getLongArray("Plugged")) {
            plugged.add(pos);
        }
        toPlant.clear();
        for (long pos : work.getLongArray("Plant")) {
            toPlant.add(BlockPos.of(pos));
        }
        raised.clear();
        int alarms = work.getInt("Raised");
        for (ConsoleAlarm alarm : ConsoleAlarm.values()) {
            if ((alarms & (1 << alarm.ordinal())) != 0) {
                raised.add(alarm);
            }
        }
    }

    /** The goal of a work android: its work, while it has a work order and nothing more urgent (charging) holds it. */
    final class WorkGoal extends Goal {
        WorkGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            checkOrder();
            return active();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void tick() {
            AndroidWork.this.tick();
        }

        @Override
        public void stop() {
            AndroidWork.this.stop();
        }
    }
}
