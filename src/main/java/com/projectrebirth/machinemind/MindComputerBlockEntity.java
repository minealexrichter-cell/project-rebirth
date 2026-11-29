package com.projectrebirth.machinemind;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.config.WastelandConfig;
import com.projectrebirth.core.ModSounds;
import com.projectrebirth.core.RebirthGameRules;
import com.projectrebirth.environment.Wasteland;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * 1.9.0, block F: the central computer of a node of the machine mind. It wakes when its chunk is first ticked (if the world has room
 * for one more node), grows through the stages, has its drones build the base of each stage by the plan of the data and put back
 * what is broken, and has the factory make its machines. While its chunk is not loaded nothing runs; the time is made up for when
 * it is loaded again. Two scales of strength, as the machines have: first the structure, then the core.
 */
public class MindComputerBlockEntity extends MindModuleBlockEntity {
    /** A gap in the game time longer than this is made up for. */
    private static final long GAP = 200L;
    /** Ticks a block of the plan takes while nobody sees it built. */
    private static final long CATCH_UP_BLOCK = 60L;
    private static final long DAY = 24000L;
    /** Ticks after damage in which the node does not grow. */
    private static final long ALARM = 1200L;
    private static final int BASE_REACH = 20;
    /** Ticks between the asks of a sleeping base for a free place. */
    private static final long RETRY = 1200L;
    private static final int UNIT_RANGE = 96;
    private long nextRaid;
    private long raidReturnUntil;

    private UUID nodeId = UUID.randomUUID();
    private boolean awake;
    private boolean asked;
    private boolean forced;
    private int stage = 1;
    /** Points towards the next stage (1.9.0: earned by kills and mining; worlds from before keep their share of the days). */
    private int points;
    private int resources = -1;
    private float structure = -1.0f;
    private float core = -1.0f;
    private long lastTime = -1L;
    private final Map<EntityType<?>, Long> madeAt = new HashMap<>();

    private List<MindBase.Cell> plan = List.of();
    private boolean archiveIssued;
    private int plannedStage;
    private Direction plannedFacing;
    private int cursor;
    private final Map<BlockPos, MindBase.Cell> missing = new LinkedHashMap<>();
    /** Places a drone is on its way to, with the time the claim ends. */
    private final Map<BlockPos, Long> claims = new HashMap<>();
    private final ServerBossEvent structureBar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10);
    private final ServerBossEvent coreBar = new ServerBossEvent(Component.empty(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.PROGRESS);
    private int shownStage = 1;

    public MindComputerBlockEntity(BlockPos pos, BlockState state) {
        super(MindRegistry.COMPUTER_ENTITY.get(), pos, state);
    }

    public static boolean enabled(ServerLevel level) {
        return WastelandConfig.MIND_ENABLED.get() && RebirthGameRules.on(level.getServer(), RebirthGameRules.MACHINE_MIND);
    }

    // ------------------------------------------------------------------ state

    public UUID nodeId() {
        return nodeId;
    }

    public int stage() {
        return stage;
    }

    public int resources() {
        return resources < 0 ? WastelandConfig.MIND_START_RESOURCES.get() : resources;
    }

    public void addResources(int amount) {
        resources = Mth.clamp(resources() + amount, 0, WastelandConfig.MIND_MAX_RESOURCES.get());
        setChanged();
    }

    @Override
    public int tier() {
        return MindModule.tier(level != null && level.isClientSide ? shownStage : stage);
    }

    /** Awake, its systems on in this world. */
    @Override
    public boolean active() {
        return awake && level instanceof ServerLevel server && enabled(server);
    }

    @Override
    public MindComputerBlockEntity computer() {
        return this;
    }

    public float maxStructure() {
        return (float) (WastelandConfig.MIND_STRUCTURE.get() * (1.0 + 0.5 * (stage - 1)));
    }

    public float maxCore() {
        return (float) (WastelandConfig.MIND_CORE.get() * (1.0 + 0.5 * (stage - 1)));
    }

    public float structure() {
        return structure < 0.0f ? maxStructure() : structure;
    }

    public float core() {
        return core < 0.0f ? maxCore() : core;
    }

    public List<MindBase.Cell> plan(ServerLevel server) {
        Direction facing = getBlockState().getValue(MindModuleBlock.FACING);
        if (plannedStage != stage || plannedFacing != facing) {
            plan = MindBase.plan(server, worldPosition, facing, stage);
            plannedStage = stage;
            plannedFacing = facing;
            cursor = 0;
            missing.clear();
        }
        return plan;
    }

    /** The ground its base covers (the plan of this stage), walls included. */
    public net.minecraft.world.level.levelgen.structure.BoundingBox baseArea(ServerLevel server) {
        List<MindBase.Cell> cells = plan(server);
        if (cells.isEmpty()) {
            return new net.minecraft.world.level.levelgen.structure.BoundingBox(worldPosition);
        }
        return net.minecraft.world.level.levelgen.structure.BoundingBox.encapsulatingPositions(cells.stream().map(MindBase.Cell::pos).toList())
                .orElse(new net.minecraft.world.level.levelgen.structure.BoundingBox(worldPosition));
    }

    /** The gates in the walls of its base, by the plan. */
    public List<BlockPos> gates(ServerLevel server) {
        return plan(server).stream().filter(cell -> cell.state().getBlock() instanceof MindGateBlock).map(MindBase.Cell::pos).toList();
    }

    /** The gates of its outermost ring of walls (none before stage III, when there is only a fence). */
    public List<BlockPos> outerGates(ServerLevel server) {
        List<BlockPos> gates = gates(server);
        int outer = gates.stream().mapToInt(this::ring).max().orElse(0);
        return outer < 12 ? List.of() : gates.stream().filter(pos -> ring(pos) == outer).toList();
    }

    private int ring(BlockPos pos) {
        return Math.max(Math.abs(pos.getX() - worldPosition.getX()), Math.abs(pos.getZ() - worldPosition.getZ()));
    }

    /** The side of a gate away from the computer. */
    public net.minecraft.core.Direction outward(BlockPos gate) {
        int dx = gate.getX() - worldPosition.getX(), dz = gate.getZ() - worldPosition.getZ();
        return Math.abs(dx) >= Math.abs(dz) ? (dx >= 0 ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST)
                : (dz >= 0 ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH);
    }

    /** Wakes it whatever the limit of nodes is (the command, tests). */
    public void forceAwake() {
        forced = true;
        asked = false;
        setChanged();
    }

    public int points() {
        return points;
    }

    /** Points the next stage takes (0 at the last stage). */
    public int needed() {
        return needed(stage);
    }

    public static int needed(int stage) {
        return stage >= 5 ? 0 : WastelandConfig.MIND_STAGE_POINTS[Mth.clamp(stage, 1, 4) - 1].get();
    }

    /** Points earned (kills, mining) or lost (a destroyed module, generator or drone); never below nothing. */
    public void addPoints(int amount) {
        if (amount == 0 || stage >= 5 && amount > 0) {
            return;
        }
        points = (int) Mth.clamp((long) points + amount, 0L, Integer.MAX_VALUE);
        setChanged();
    }

    public static int cap(ServerLevel server) {
        int wasteland = Wasteland.stage(server) + WastelandConfig.MIND_AHEAD.get();
        return Math.min(wasteland, RebirthGameRules.machineMindMaxStage(server.getServer()));
    }


    public void noteDamage(ServerLevel server) {
        lastDamage = server.getGameTime();
    }

    // ------------------------------------------------------------------ the second

    @Override
    public void serverTick(ServerLevel server, BlockPos pos) {
        if (Math.floorMod(server.getGameTime() + pos.asLong(), 20L) != 0L) {
            return;
        }
        // a base sleeping for want of a place (never one destroyed: that one is a wreck) asks again once a minute
        if (!asked || (!awake && Math.floorMod(server.getGameTime() + pos.asLong(), RETRY) < 20L
                && MindNodes.get(server.getServer()).byId(nodeId) == null)) {
            asked = true;
            awake = MindNodes.get(server.getServer()).wake(nodeId, server, pos, stage, WastelandConfig.MIND_MAX_NODES.get(), forced);
            setChanged();
        }
        if (awake && MindNodes.get(server.getServer()).byId(nodeId) == null) {
            // the list was not saved with the chunk (a crash): it enters itself again
            MindNodes.get(server.getServer()).wake(nodeId, server, pos, stage, 0, true);
        }
        long now = server.getGameTime();
        if (active()) {
            if (lastTime >= 0L && now - lastTime > GAP) {
                // the land of the whole base must be there before the time is made up for
                if (!server.hasChunksAt(pos.offset(-BASE_REACH, 0, -BASE_REACH), pos.offset(BASE_REACH, 0, BASE_REACH))) {
                    return;
                }
                catchUp(server, now - lastTime);
            }
            lastTime = now;
            second(server, now);
        } else {
            lastTime = now;
        }
        bars(server);
        show(server);
    }

    private void second(ServerLevel server, long now) {
        fillBox(server);
        look(server, 48);
        claims.values().removeIf(until -> until < now);
        boolean calm = now - lastDamage > CALM;
        if (calm && (structure() < maxStructure() || core() < maxCore())) {
            structure = Math.min(maxStructure(), structure() + WastelandConfig.MIND_REPAIR.get().floatValue());
            core = Math.min(maxCore(), core() + WastelandConfig.MIND_REPAIR.get().floatValue() * 0.25f);
            setChanged();
        }
        if (now - lastDamage > ALARM && stage < cap(server)) {
            // it grows on its points, with most of the base of this stage standing
            if (points >= needed() && missing.size() <= plan(server).size() / 10) {
                int rest = points - needed();
                setStage(server, stage + 1);
                points = Math.min(rest, needed());
            }
        }
        int income = WastelandConfig.MIND_INCOME.get();
        if (income > 0 && now / 20L % Math.max(1, 60 / income) == 0L) {
            addResources(Math.max(1, income / 60));
        }
        make(server, now);
        raids(server, now);
        if (now % 100L < 20L) {
            server.playSound(null, worldPosition, ModSounds.MIND_HUM.get(), SoundSource.HOSTILE, 0.6f, 1.0f);
        }
    }

    /** Looks over a part of the plan: what is missing, whose modules are whose. */
    private void look(ServerLevel server, int cells) {
        List<MindBase.Cell> all = plan(server);
        for (int i = 0; i < Math.min(cells, all.size()); i++) {
            cursor = (cursor + 1) % all.size();
            MindBase.Cell cell = all.get(cursor);
            if (!server.isLoaded(cell.pos())) {
                continue;
            }
            if (MindBase.built(server, cell)) {
                missing.remove(cell.pos());
                if (server.getBlockEntity(cell.pos()) instanceof MindModuleBlockEntity module) {
                    module.setComputer(worldPosition);
                }
            } else if (MindBase.canBuild(server, cell)) {
                missing.put(cell.pos(), cell);
            } else {
                missing.remove(cell.pos());
            }
        }
    }

    /** Looks the whole plan over at once (tests, the making up of time). */
    public int lookAll(ServerLevel server) {
        look(server, plan(server).size());
        return missing.size();
    }

    public void setStage(ServerLevel server, int next) {
        int old = stage;
        float structureShare = structure() / maxStructure(), coreShare = core() / maxCore();
        stage = Mth.clamp(next, 1, 5);
        structure = maxStructure() * structureShare;
        core = maxCore() * coreShare;
        points = 0;
        MindNodes.get(server.getServer()).update(nodeId, stage, true);
        lookAll(server);
        sync();
        if (stage > old) {
            server.playSound(null, worldPosition, ModSounds.MIND_STAGE.get(), SoundSource.HOSTILE, 4.0f, 1.0f);
            for (ServerPlayer player : server.players()) {
                if (player.blockPosition().closerThan(worldPosition, 160.0)) {
                    player.displayClientMessage(Component.translatable("message.projectrebirth.mind.stage", roman(stage), stageName(stage)), false);
                }
            }
        }
    }

    public static Component stageName(int stage) {
        return Component.translatable("mind.projectrebirth.stage." + Mth.clamp(stage, 1, 5));
    }

    public static String roman(int stage) {
        return switch (stage) {
            case 2 -> "II";
            case 3 -> "III";
            case 4 -> "IV";
            case 5 -> "V";
            default -> "I";
        };
    }

    // ------------------------------------------------------------------ time made up for

    /** What the node did while nobody was there: it grew, its drones built, the stores filled. Public for tests. */
    public void catchUp(ServerLevel server, long ticks) {
        long left = Math.min(ticks, 200L * DAY);
        int gathered = (int) Math.min(WastelandConfig.MIND_MAX_RESOURCES.get(), left / 100L);
        addResources(gathered);
        // the blocks its drones would have mined for those resources count as mined
        int worth = Math.max(1, WastelandConfig.MIND_BLOCK_WORTH.get());
        addPoints(gathered / worth * WastelandConfig.MIND_POINTS_BLOCK.get());
        while (true) {
            lookAll(server);
            int blocks = (int) Math.min(missing.size(), left / CATCH_UP_BLOCK);
            List<MindBase.Cell> now = new ArrayList<>(missing.values());
            for (int i = 0; i < blocks; i++) {
                if (MindBase.build(server, now.get(i), worldPosition)) {
                    missing.remove(now.get(i).pos());
                }
            }
            left -= blocks * CATCH_UP_BLOCK;
            if (stage >= cap(server) || missing.size() > plan(server).size() / 10 || points < needed()) {
                break;
            }
            int rest = points - needed();
            setStage(server, stage + 1);
            points = Math.min(rest, needed());
        }
        // its machines, within their limits
        for (MindStage.Production production : productions(server)) {
            int count = units(server, production.entity());
            int more = (int) Math.min(Math.max(0, production.cap() - count), ticks / (production.seconds() * 20L));
            for (int i = 0; i < more; i++) {
                BlockPos module = hasModule(server, production.module());
                boolean drone = production.entity() == MindRegistry.DRONE.get();
                if (module == null || !drone && resources() < production.cost() || spawn(server, production, module) == null) {
                    break;
                }
                if (!drone) {
                    addResources(-production.cost());
                }
            }
        }
        setChanged();
    }

    // ------------------------------------------------------------------ building

    /** The next block for a drone to put, claimed for it; null: nothing to build or nothing to build it of. */
    @Nullable
    public MindBase.Cell takeJob(ServerLevel server, Vec3 from) {
        if (resources() < WastelandConfig.MIND_BLOCK_COST.get()) {
            return null;
        }
        MindBase.Cell best = null;
        int seen = 0;
        for (MindBase.Cell cell : missing.values()) {
            if (claims.containsKey(cell.pos())) {
                continue;
            }
            // low blocks first; among those the nearest of a few
            if (best != null && (cell.pos().getY() > best.pos().getY() || ++seen > 24)) {
                break;
            }
            if (best == null || cell.pos().distToCenterSqr(from) < best.pos().distToCenterSqr(from)) {
                best = cell;
            }
        }
        if (best != null) {
            claims.put(best.pos(), server.getGameTime() + 600L);
        }
        return best;
    }

    /** A drone is at the place: the block is put, for its price. */
    public boolean finishJob(ServerLevel server, MindBase.Cell cell) {
        claims.remove(cell.pos());
        if (resources() < WastelandConfig.MIND_BLOCK_COST.get() || !MindBase.build(server, cell, worldPosition)) {
            missing.remove(cell.pos());
            return false;
        }
        missing.remove(cell.pos());
        if (!archiveIssued && cell.state().is(Blocks.BARREL)
                && server.getBlockEntity(cell.pos()) instanceof net.minecraft.world.level.block.entity.BarrelBlockEntity barrel) {
            barrel.setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ProjectRebirth.id("chests/mind_archive")), server.random.nextLong());
            archiveIssued = true;
            setChanged();
        }
        addResources(-WastelandConfig.MIND_BLOCK_COST.get());
        server.levelEvent(2001, cell.pos(), Block.getId(cell.state()));
        return true;
    }

    public int missing() {
        return missing.size();
    }

    // ------------------------------------------------------------------ making machines

    /** What it may make now: a later stage's entry of a kind takes the place of the earlier. */
    public List<MindStage.Production> productions(ServerLevel server) {
        Map<EntityType<?>, MindStage.Production> out = new LinkedHashMap<>();
        for (MindStage data : MindStage.upTo(server.registryAccess(), stage)) {
            for (MindStage.Production production : data.robots()) {
                out.put(production.entity(), production);
            }
        }
        return List.copyOf(out.values());
    }

    private void raids(ServerLevel server, long now) {
        MindNodes nodes = MindNodes.get(server.getServer());
        MindNodes.Raid raid = nodes.raid(nodeId);
        if (raid != null && (now >= raid.until() || !MindRaids.occupied(server, raid.target()) || !WastelandConfig.MIND_RAIDS.get())) {
            nodes.clearRaid(nodeId);
            raid = null;
        }
        if (stage < 3 || !WastelandConfig.MIND_RAIDS.get() || raid != null || now < nextRaid) {
            return;
        }
        nextRaid = now + 200;
        BlockPos target = MindRaids.destination(server, worldPosition, WastelandConfig.MIND_RAID_RADIUS.get());
        if (target == null) {
            return;
        }
        // 2026-11-29, owner's change: any machine of the node goes (every fighting kind; never a work drone), from all over its
        // land, the kinds taken in turn so that a squad is mixed, the nearest of each kind first
        var squad = raidSquad(server.getEntitiesOfClass(MindRattlerEntity.class, new AABB(worldPosition).inflate(UNIT_RANGE, 32, UNIT_RANGE),
                robot -> robot.isAlive() && nodeId.equals(robot.node()) && !robot.onRaid()
                        && (!(robot instanceof MindCalamityEntity) || stage >= 5)), WastelandConfig.MIND_RAID_SIZE.get());
        if (squad.size() < 2) {
            return;
        }
        long until = now + WastelandConfig.MIND_RAID_DURATION.get() * 20L;
        raidReturnUntil = until + 3600;
        nextRaid = now + WastelandConfig.MIND_RAID_INTERVAL.get() * 20L;
        nodes.recordRaid(nodeId, target, until);
        squad.forEach(robot -> robot.sendOnRaid(target, until));
        setChanged();
    }

    /** The squad of a raid: the Calamity first, then the kinds in turn, the nearest machine of each first. */
    public static List<MindRattlerEntity> raidSquad(List<MindRattlerEntity> robots, BlockPos from, int size) {
        Map<EntityType<?>, java.util.ArrayDeque<MindRattlerEntity>> kinds = new LinkedHashMap<>();
        robots.stream().sorted(java.util.Comparator.<MindRattlerEntity>comparingInt(robot -> robot instanceof MindCalamityEntity ? 0 : 1)
                        .thenComparingDouble(robot -> from.distToCenterSqr(robot.position())))
                .forEach(robot -> kinds.computeIfAbsent(robot.getType(), type -> new java.util.ArrayDeque<>()).add(robot));
        List<MindRattlerEntity> squad = new ArrayList<>();
        while (squad.size() < size && !kinds.isEmpty()) {
            for (var it = kinds.values().iterator(); it.hasNext() && squad.size() < size; ) {
                var queue = it.next();
                squad.add(queue.poll());
                if (queue.isEmpty()) {
                    it.remove();
                }
            }
        }
        return squad;
    }

    private List<MindRattlerEntity> raidSquad(List<MindRattlerEntity> robots, int size) {
        return raidSquad(robots, worldPosition, size);
    }

    public int units(ServerLevel server, EntityType<?> type) {
        if (type == MindRegistry.CALAMITY.get() && MindNodes.get(server.getServer()).hasCalamity(nodeId)) return 1;
        int radius = server.getGameTime() >= raidReturnUntil ? UNIT_RANGE : Math.max(UNIT_RANGE, WastelandConfig.MIND_RAID_RADIUS.get() + MindRaids.OCCUPANCY);
        return server.getEntities((Entity) null, new AABB(worldPosition).inflate(radius, UNIT_RANGE, radius),
                e -> e.getType() == type && e.isAlive() && e instanceof MindUnit unit && nodeId.equals(unit.node())).size();
    }

    @Nullable
    private BlockPos hasModule(ServerLevel server, Block block) {
        for (MindBase.Cell cell : plan(server)) {
            if (cell.state().is(block) && server.isLoaded(cell.pos()) && server.getBlockState(cell.pos()).is(block)) {
                return cell.pos();
            }
        }
        return null;
    }

    private void make(ServerLevel server, long now) {
        if (now % 100L >= 20L) {
            return;
        }
        for (MindStage.Production production : productions(server)) {
            long last = madeAt.getOrDefault(production.entity(), 0L);
            if (now - last < production.seconds() * 20L) {
                continue;
            }
            int count = units(server, production.entity());
            if (count >= production.cap()) {
                continue;
            }
            BlockPos module = hasModule(server, production.module());
            boolean drone = production.entity() == MindRegistry.DRONE.get();
            // The node can still replace its first construction drone after losing its factory.
            boolean emergency = module == null && drone && now - last > production.seconds() * 100L;
            if (module == null && !emergency || resources() < production.cost() && (!drone || count > 0)
                    || spawn(server, production, module) == null) {
                continue;
            }
            madeAt.put(production.entity(), now);
            addResources(-production.cost());
            if (module != null && server.getBlockEntity(module) instanceof MindModuleBlockEntity entity) {
                entity.work(server, 160);
            }
            break;
        }
    }

    @Nullable
    private Entity spawn(ServerLevel server, MindStage.Production production, @Nullable BlockPos module) {
        boolean calamity = production.entity() == MindRegistry.CALAMITY.get();
        var nodes = MindNodes.get(server.getServer());
        if (calamity && nodes.hasCalamity(nodeId)) {
            return null;
        }
        BlockPos from = module == null ? worldPosition : module;
        // 2026-11-29: a machine wider than a block (the gatling, the Strider, the crab, the Calamity) is let out before a gate of
        // the wall, on the ground: inside, among the modules and cables, it got stuck (on the roof of a module, the Calamity)
        float width = production.entity().getDimensions().width();
        List<BlockPos> outerGates = width > 1.1f ? outerGates(server) : List.of();
        for (int attempt = 0; attempt < 12; attempt++) {
            boolean large = production.entity() == MindRegistry.SIEGE_CRAB.get() || production.entity() == MindRegistry.CALAMITY.get();
            int spread = calamity ? 15 : large ? 11 : 3;
            BlockPos at = from.offset(server.random.nextInt(2 * spread + 1) - spread, (calamity ? 12 : large ? 9 : 1) + server.random.nextInt(3),
                    server.random.nextInt(2 * spread + 1) - spread);
            if (!outerGates.isEmpty()) {
                BlockPos gate = outerGates.get(server.random.nextInt(outerGates.size()));
                net.minecraft.core.Direction out = outward(gate);
                BlockPos before = gate.relative(out, 3 + net.minecraft.util.Mth.ceil(width / 2) + server.random.nextInt(4))
                        .relative(out.getClockWise(), server.random.nextInt(5) - 2);
                if (!server.isLoaded(before)) {
                    continue;
                }
                at = new BlockPos(before.getX(), server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        before.getX(), before.getZ()), before.getZ());
                // on firm ground, not on a fence post or a lamp of a village (a crab stood on one for good)
                if (!server.getBlockState(at.below()).isFaceSturdy(server, at.below(), net.minecraft.core.Direction.UP)) {
                    continue;
                }
            }
            AABB box = production.entity().getDimensions().makeBoundingBox(Vec3.atBottomCenterOf(at));
            if (!server.isLoaded(at) || !server.noCollision(box)) {
                continue;
            }
            Entity entity = production.entity().create(server, null, at, MobSpawnType.EVENT, false, false);
            if (entity == null) {
                return null;
            }
            if (entity instanceof MindUnit unit) {
                unit.setNode(nodeId);
            }
            if (entity instanceof MindDroneEntity drone) {
                drone.setComputer(worldPosition);
            }
            if (entity instanceof Mob mob) {
                mob.setPersistenceRequired();
            }
            if (server.addFreshEntity(entity)) {
                if (calamity) {
                    nodes.recordCalamity(nodeId, entity.getUUID());
                }
                return entity;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ damage and the end

    @Override
    public void damage(ServerLevel server, float amount) {
        lastDamage = server.getGameTime();
        float over = Math.max(0.0f, amount - structure());
        structure = Math.max(0.0f, structure() - amount);
        if (over > 0.0f) {
            core = Math.max(0.0f, core() - over);
        }
        setChanged();
        hurtEffects(server);
        if (core() <= 0.0f) {
            destroy(server);
        }
    }

    /** The end of the node: its machines go dead, the computer becomes a wreck, the base a ruin to take apart. */
    public void destroy(ServerLevel server) {
        BlockPos pos = worldPosition;
        burst(server, pos, 2.5);
        server.playSound(null, pos, ModSounds.MIND_DEATH.get(), SoundSource.HOSTILE, 5.0f, 1.0f);
        dropLoot(server, pos, "mind_computer_" + stage);
        Direction facing = getBlockState().getValue(MindModuleBlock.FACING);
        end(server);
        server.setBlockAndUpdate(pos, MindRegistry.WRECK.get().defaultBlockState().setValue(MindModuleBlock.FACING, facing));
        for (ServerPlayer player : server.players()) {
            if (player.blockPosition().closerThan(pos, 160.0)) {
                player.displayClientMessage(Component.translatable("message.projectrebirth.mind.destroyed"), false);
            }
        }
    }

    private void end(ServerLevel server) {
        if (!awake) {
            return;
        }
        awake = false;
        MindNodes.get(server.getServer()).update(nodeId, stage, false);
        structureBar.removeAllPlayers();
        coreBar.removeAllPlayers();
        for (Entity entity : server.getEntities((Entity) null, new AABB(worldPosition).inflate(UNIT_RANGE), e -> e instanceof MindUnit unit && nodeId.equals(unit.node()))) {
            ((MindUnit) entity).shutDown();
        }
    }

    @Override
    public void removed(ServerLevel server) {
        end(server);
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        structureBar.removeAllPlayers();
        coreBar.removeAllPlayers();
    }

    static void burst(ServerLevel server, BlockPos pos, double size) {
        server.sendParticles(ParticleTypes.EXPLOSION_EMITTER, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 1, 0.0, 0.0, 0.0, 0.0);
        server.sendParticles(ParticleTypes.LARGE_SMOKE, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, 40, size, size, size, 0.05);
        server.playSound(null, pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.HOSTILE, 2.0f, 0.8f);
    }

    /** Drops of a destroyed module: the loot table entities/&lt;name&gt;. */
    static void dropLoot(ServerLevel server, BlockPos pos, String name) {
        ResourceLocation id = ProjectRebirth.id("entities/" + name);
        var table = server.getServer().reloadableRegistries().getLootTable(ResourceKey.create(Registries.LOOT_TABLE, id));
        LootParams params = new LootParams.Builder(server).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos)).create(LootContextParamSets.CHEST);
        for (ItemStack drop : table.getRandomItems(params)) {
            Block.popResource(server, pos.above(), drop);
        }
    }

    // ------------------------------------------------------------------ what players see

    /** The two bars of its strength, for players at the node. */
    private void bars(ServerLevel server) {
        Set<ServerPlayer> near = new HashSet<>();
        if (active()) {
            for (ServerPlayer player : server.players()) {
                if (player.blockPosition().closerThan(worldPosition, 32.0) && !player.isSpectator()) {
                    near.add(player);
                }
            }
        }
        structureBar.setName(Component.translatable("mind.projectrebirth.bar.structure", roman(stage), stageName(stage)));
        coreBar.setName(Component.translatable("mind.projectrebirth.bar.core"));
        structureBar.setProgress(Mth.clamp(structure() / maxStructure(), 0.0f, 1.0f));
        coreBar.setProgress(Mth.clamp(core() / maxCore(), 0.0f, 1.0f));
        for (ServerBossEvent bar : new ServerBossEvent[] {structureBar, coreBar}) {
            for (ServerPlayer player : List.copyOf(bar.getPlayers())) {
                if (!near.contains(player)) {
                    bar.removePlayer(player);
                }
            }
            near.forEach(bar::addPlayer);
        }
    }

    @Override
    public void clientTick(Level level, BlockPos pos) {
        super.clientTick(level, pos);
        if (shownActive() && level.random.nextInt(10) == 0) {
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, pos.getX() + level.random.nextDouble(), pos.getY() + level.random.nextDouble() * (1 + tier()),
                    pos.getZ() + level.random.nextDouble(), 0.0, 0.02, 0.0);
        }
    }

    // ------------------------------------------------------------------ saving

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        tag.putUUID("node", nodeId);
        tag.putBoolean("awake", awake);
        tag.putBoolean("asked", asked);
        tag.putBoolean("forced", forced);
        tag.putBoolean("archive_issued", archiveIssued);
        tag.putInt("stage", stage);
        tag.putInt("points", points);
        tag.putInt("resources", resources);
        tag.putFloat("structure", structure);
        tag.putFloat("core", core);
        tag.putLong("last_time", lastTime);
        tag.putLong("next_raid", nextRaid);
        tag.putLong("raid_return_until", raidReturnUntil);
        CompoundTag made = new CompoundTag();
        madeAt.forEach((type, at) -> made.putLong(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString(), at));
        tag.put("made_at", made);
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        if (tag.contains("shown_stage")) {
            shownStage = tag.getInt("shown_stage");
            return;
        }
        if (tag.hasUUID("node")) {
            nodeId = tag.getUUID("node");
            awake = tag.getBoolean("awake");
            asked = tag.getBoolean("asked");
            forced = tag.getBoolean("forced");
            archiveIssued = tag.getBoolean("archive_issued");
            stage = Mth.clamp(tag.getInt("stage"), 1, 5);
            if (tag.contains("points")) {
                points = Math.max(0, tag.getInt("points"));
            } else if (tag.contains("grown")) {
                // a node of a world from before 1.9.0 grew by days (2.5 a stage, put off by damage): it keeps its share
                long days = Math.round(2.5 * DAY) + Math.max(0L, tag.getLong("delay"));
                points = (int) Math.round(Mth.clamp(tag.getLong("grown") / (double) days, 0.0, 1.0) * needed(stage));
            }
            resources = tag.getInt("resources");
            structure = tag.getFloat("structure");
            core = tag.getFloat("core");
            lastTime = tag.getLong("last_time");
            nextRaid = tag.getLong("next_raid");
            raidReturnUntil = tag.getLong("raid_return_until");
            CompoundTag made = tag.getCompound("made_at");
            for (String key : made.getAllKeys()) {
                ResourceLocation id = ResourceLocation.tryParse(key);
                if (id != null) {
                    BuiltInRegistries.ENTITY_TYPE.getOptional(id).ifPresent(type -> madeAt.put(type, made.getLong(key)));
                }
            }
        }
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = super.getUpdateTag(registries);
        tag.putInt("shown_stage", stage);
        return tag;
    }
}
