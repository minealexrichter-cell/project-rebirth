package com.projectrebirth.environment;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.config.WastelandConfig;
import com.projectrebirth.core.RebirthGameRules;
import com.projectrebirth.factions.FactionData;
import com.projectrebirth.garrison.GarrisonMachine;
import com.projectrebirth.hostile.Gunnery;
import com.projectrebirth.hostile.HostileRegistry;
import com.projectrebirth.hostile.MutantEntity;
import com.projectrebirth.hostile.MutantSpawner;
import com.projectrebirth.monitoring.Snapshot;
import com.projectrebirth.shelter.ShelterControlPanelBlockEntity;
import com.projectrebirth.technology.StationBlockEntity;
import com.projectrebirth.technology.TechSounds;
import com.projectrebirth.technology.energy.CombustionGeneratorBlock;
import com.projectrebirth.technology.energy.RadioisotopeGeneratorBlockEntity;
import com.projectrebirth.multiblock.MultiblockControllerBlockEntity;
import com.mojang.brigadier.suggestion.SuggestionProvider;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** Dimension-local schedules. Only loaded chunks are sampled, spawned in or navigated. */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID)
public final class LocalEvents extends SavedData {
    private static final String MEMBERSHIP = "RebirthLocalEvent";
    private static final int HEARING = 48;
    private static final int MAX_EVENTS = 12;
    private static final Direction[] APPROACHES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private static final ResourceKey<LootTable> REWARD =
            ResourceKey.create(Registries.LOOT_TABLE, ProjectRebirth.id("chests/mutant_wave"));

    public enum Kind {
        WAVE("mutant_wave"), PACK("pack_migration"), TIDE("mutant_tide"), BEHEMOTH("behemoth");

        public final String id;

        Kind(String id) {
            this.id = id;
        }

        static Kind byId(String id) {
            for (Kind kind : values()) if (kind.id.equals(id)) return kind;
            return null;
        }
    }

    public record Alert(Kind kind, int seconds, int direction, boolean active) {
        public Component message() {
            Component name = Component.translatable("environment.projectrebirth.event." + kind.id);
            if (kind == Kind.TIDE) return active ? name : Component.translatable("wasteland.projectrebirth.tide_warning", name, seconds);
            Component side = Component.translatable("wasteland.projectrebirth.direction." + APPROACHES[direction].getName());
            return Component.translatable(active ? "wasteland.projectrebirth.active" : "wasteland.projectrebirth.warning", name, seconds, side);
        }
    }

    private static final class Incident {
        UUID id = UUID.randomUUID();
        Kind kind;
        BlockPos site;
        int direction;
        int remaining;
        int size;
        int wave;
        int failures;
        long next;
        long until;
        boolean active;
        final Set<UUID> members = new HashSet<>();

        CompoundTag save() {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Id", id);
            tag.putString("Kind", kind.id);
            tag.putLong("Site", site.asLong());
            tag.putInt("Direction", direction);
            tag.putInt("Remaining", remaining);
            tag.putInt("Size", size);
            tag.putInt("Wave", wave);
            tag.putInt("Failures", failures);
            tag.putLong("Next", next);
            tag.putLong("Until", until);
            tag.putBoolean("Active", active);
            ListTag list = new ListTag();
            for (UUID member : members) {
                CompoundTag item = new CompoundTag();
                item.putUUID("Id", member);
                list.add(item);
            }
            tag.put("Members", list);
            return tag;
        }

        static Incident load(CompoundTag tag) {
            Incident incident = new Incident();
            incident.kind = Kind.byId(tag.getString("Kind"));
            if (incident.kind == null || !tag.hasUUID("Id")) return null;
            incident.id = tag.getUUID("Id");
            incident.site = BlockPos.of(tag.getLong("Site"));
            incident.direction = Math.floorMod(tag.getInt("Direction"), 4);
            incident.remaining = tag.getInt("Remaining");
            incident.size = tag.getInt("Size");
            incident.wave = tag.getInt("Wave");
            incident.failures = tag.getInt("Failures");
            incident.next = tag.getLong("Next");
            incident.until = tag.getLong("Until");
            incident.active = tag.getBoolean("Active");
            ListTag list = tag.getList("Members", Tag.TAG_COMPOUND);
            for (int i = 0; i < list.size(); i++) {
                CompoundTag item = list.getCompound(i);
                if (item.hasUUID("Id")) incident.members.add(item.getUUID("Id"));
            }
            return incident;
        }

        int approach() {
            return (direction + wave) % 4;
        }
    }

    private record Sound(int value, long time) {
        int at(long now) {
            return Math.max(0, value - (int) Math.min(value, (now - time) / 20));
        }
    }

    private final Map<UUID, Incident> incidents = new LinkedHashMap<>();
    private final Map<BlockPos, Long> cooldown = new HashMap<>();
    private final Map<BlockPos, Integer> pressure = new HashMap<>();
    private final Map<Long, Sound> impulses = new HashMap<>();
    private final Map<BlockPos, Sound> readings = new HashMap<>();
    private final Set<UUID> notified = new HashSet<>();
    private long nextRoaming;

    public static LocalEvents get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(new Factory<>(LocalEvents::new, LocalEvents::load, null), "projectrebirth_local_events");
    }

    static LocalEvents load(CompoundTag tag, HolderLookup.Provider registries) {
        LocalEvents data = new LocalEvents();
        data.nextRoaming = tag.getLong("NextRoaming");
        ListTag events = tag.getList("Events", Tag.TAG_COMPOUND);
        for (int i = 0; i < events.size(); i++) {
            Incident incident = Incident.load(events.getCompound(i));
            if (incident != null) data.incidents.put(incident.id, incident);
        }
        ListTag sites = tag.getList("Sites", Tag.TAG_COMPOUND);
        for (int i = 0; i < sites.size(); i++) {
            CompoundTag saved = sites.getCompound(i);
            BlockPos pos = BlockPos.of(saved.getLong("Pos"));
            data.cooldown.put(pos, saved.getLong("Cooldown"));
            if (saved.getInt("Pressure") > 0) data.pressure.put(pos, saved.getInt("Pressure"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("NextRoaming", nextRoaming);
        ListTag events = new ListTag();
        for (Incident incident : incidents.values()) events.add(incident.save());
        tag.put("Events", events);
        ListTag sites = new ListTag();
        Set<BlockPos> known = new HashSet<>(cooldown.keySet());
        known.addAll(pressure.keySet());
        for (BlockPos pos : known) {
            CompoundTag saved = new CompoundTag();
            saved.putLong("Pos", pos.asLong());
            saved.putLong("Cooldown", cooldown.getOrDefault(pos, 0L));
            saved.putInt("Pressure", pressure.getOrDefault(pos, 0));
            sites.add(saved);
        }
        tag.put("Sites", sites);
        return tag;
    }

    public static boolean enabled(ServerLevel level) {
        return RebirthGameRules.on(level.getServer(), RebirthGameRules.MUTANT_EVENTS) && MutantSpawner.spawningAllowed(level);
    }

    static SuggestionProvider<CommandSourceStack> suggestions() {
        return (ctx, builder) -> SharedSuggestionProvider.suggest(
                java.util.stream.Stream.concat(Environment.EVENTS.stream(), java.util.Arrays.stream(Kind.values()).map(kind -> kind.id)), builder);
    }

    static boolean known(String id) {
        return Kind.byId(id) != null;
    }

    public boolean start(ServerLevel level, String id, BlockPos site, int warningSeconds, float intensity) {
        Kind kind = Kind.byId(id);
        int stage = Wasteland.stage(level);
        if (!enabled(level) || kind == null || kind == Kind.BEHEMOTH && stage < 3 || !level.isLoaded(site)
                || incidents.size() >= MAX_EVENTS || kind == Kind.WAVE && !occupied(level, site)
                || incidents.values().stream().anyMatch(event -> event.kind == kind && nearby(event.site, site, HEARING))) return false;
        long now = level.getGameTime();
        Incident incident = new Incident();
        incident.kind = kind;
        incident.site = site.immutable();
        incident.direction = level.random.nextInt(4);
        incident.remaining = kind == Kind.WAVE ? Mth.clamp(2 + (stage - 1) / 2 + (int) (intensity / 2), 2, 4) : 1;
        incident.size = switch (kind) {
            case WAVE -> Mth.clamp(3 + stage * 2 + Math.round(intensity * 2), 5, 22);
            case PACK -> Mth.clamp(5 + stage * 2 + Math.round(intensity), 7, 18);
            case BEHEMOTH -> 1;
            case TIDE -> 0;
        };
        incident.next = now + warningSeconds * 20L;
        incident.until = incident.next + (kind == Kind.TIDE ? WastelandConfig.EVENT_TIDE_SECONDS.get() : 360) * 20L;
        incidents.put(incident.id, incident);
        setDirty();
        if (warningSeconds > 0) announce(level, incident, false);
        return true;
    }

    public void afterBurst(ServerLevel level, float strength) {
        for (ServerPlayer player : level.players()) {
            if (Gunnery.fair(player)) start(level, Kind.TIDE.id, player.blockPosition(), 5, strength);
        }
    }

    public void clear(ServerLevel level, BlockPos around) {
        var iterator = incidents.values().iterator();
        while (iterator.hasNext()) {
            Incident incident = iterator.next();
            if (nearby(incident.site, around, HEARING)) {
                discard(level, incident);
                iterator.remove();
                setDirty();
            }
        }
    }

    /** For tests: drops every incident away from this site, so leftovers of other tests do not fill the limit. */
    public void clearElsewhere(ServerLevel level, BlockPos keep) {
        var iterator = incidents.values().iterator();
        while (iterator.hasNext()) {
            Incident incident = iterator.next();
            if (!nearby(incident.site, keep, HEARING)) {
                discard(level, incident);
                iterator.remove();
                setDirty();
            }
        }
    }

    public static void sound(ServerLevel level, BlockPos pos, int volume) {
        if (!enabled(level)) return;
        LocalEvents events = get(level);
        long now = level.getGameTime();
        long chunk = ChunkPos.asLong(pos);
        Sound previous = events.impulses.get(chunk);
        events.impulses.put(chunk, new Sound(Math.min(90, volume + (previous == null ? 0 : previous.at(now))), now));
        events.readings.clear();
    }

    @SubscribeEvent
    public static void explosion(ExplosionEvent.Detonate event) {
        if (event.getLevel() instanceof ServerLevel level) sound(level, BlockPos.containing(event.getExplosion().center()), 20);
    }

    public static int noise(ServerLevel level, BlockPos site) {
        LocalEvents data = get(level);
        long now = level.getGameTime();
        Sound saved = data.readings.get(site);
        if (saved != null && now - saved.time < 100) return saved.value;
        int[] volume = {0};
        around(level, site, 2, block -> {
            if (!nearby(site, block.getBlockPos(), 36)) return;
            var state = block.getBlockState();
            if (block instanceof RadioisotopeGeneratorBlockEntity
                    || state.getBlock() instanceof CombustionGeneratorBlock && state.getValue(CombustionGeneratorBlock.LIT)) {
                volume[0] += 8;
            } else if (block instanceof StationBlockEntity station && station.progress() > 0
                    || state.hasProperty(TechSounds.WORKING) && state.getValue(TechSounds.WORKING)) {
                volume[0] += 4;
            } else if (block instanceof MultiblockControllerBlockEntity machine && machine.formed()) {
                volume[0] += 3;
            }
        });
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(site).inflate(36, 20, 36),
                entity -> entity instanceof GarrisonMachine machine && machine.machineCore().active())) {
            volume[0] += mob.getTarget() == null ? 2 : 5;
        }
        ChunkPos center = new ChunkPos(site);
        for (int dz = -2; dz <= 2; dz++) for (int dx = -2; dx <= 2; dx++) {
            Sound impulse = data.impulses.get(ChunkPos.asLong(center.x + dx, center.z + dz));
            if (impulse != null) volume[0] += impulse.at(now) / (1 + Math.max(Math.abs(dx), Math.abs(dz)));
        }
        int result = Math.min(200, volume[0]);
        data.readings.put(site.immutable(), new Sound(result, now));
        return result;
    }

    private static void around(ServerLevel level, BlockPos center, int radius, Consumer<BlockEntity> consumer) {
        ChunkPos at = new ChunkPos(center);
        for (int dz = -radius; dz <= radius; dz++) for (int dx = -radius; dx <= radius; dx++) {
            var chunk = level.getChunkSource().getChunkNow(at.x + dx, at.z + dz);
            if (chunk != null) chunk.getBlockEntities().values().forEach(consumer);
        }
    }

    public static Alert alert(ServerLevel level, BlockPos site) {
        if (!enabled(level)) return null;
        return get(level).nearest(level, site, true);
    }

    private Alert nearest(ServerLevel level, BlockPos site, boolean waveOnly) {
        Incident best = null;
        double distance = HEARING * HEARING;
        for (Incident incident : incidents.values()) {
            double candidate = horizontal(incident.site, site);
            if (candidate > distance || waveOnly && incident.kind != Kind.WAVE) continue;
            best = incident;
            distance = candidate;
        }
        return best == null ? null : alert(level, best);
    }

    private static Alert alert(ServerLevel level, Incident incident) {
        int seconds = (int) Math.max(0, (incident.next - level.getGameTime() + 19) / 20);
        int direction = (incident.direction + Math.max(0, incident.wave - 1)) % 4;
        return new Alert(incident.kind, seconds, direction, incident.active);
    }

    public static double tide(ServerLevel level, BlockPos site) {
        return inTide(level, site) ? WastelandConfig.EVENT_TIDE_MULTIPLIER.get() : 1;
    }

    private static boolean inTide(ServerLevel level, BlockPos site) {
        if (!enabled(level)) return false;
        for (Incident incident : get(level).incidents.values()) {
            if (incident.kind == Kind.TIDE && incident.active && nearby(incident.site, site, HEARING)) return true;
        }
        return false;
    }

    public static void strengthen(ServerLevel level, Entity entity) {
        if (!(entity instanceof MutantEntity mutant) || !inTide(level, mutant.blockPosition())) return;
        var modifier = ProjectRebirth.id("tide_strength");
        mutant.getAttribute(Attributes.MAX_HEALTH).addPermanentModifier(new AttributeModifier(modifier, 0.35, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mutant.getAttribute(Attributes.ATTACK_DAMAGE).addPermanentModifier(new AttributeModifier(modifier, 0.25, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        mutant.setHealth(mutant.getMaxHealth());
        mutant.addEffect(new MobEffectInstance(MobEffects.GLOWING, WastelandConfig.EVENT_TIDE_SECONDS.get() * 20, 0, false, false));
    }

    public static List<Snapshot.Marker> markers(ServerLevel level, int centerX, int centerZ, int radius) {
        if (!enabled(level)) return List.of();
        List<Snapshot.Marker> result = new ArrayList<>();
        for (Incident incident : get(level).incidents.values()) {
            if (incident.kind != Kind.PACK || !incident.active) continue;
            for (UUID member : incident.members) {
                if (level.getEntity(member) instanceof Mob mob) {
                    BlockPos pos = mob.blockPosition();
                    if (Math.abs((pos.getX() >> 4) - centerX) <= radius && Math.abs((pos.getZ() >> 4) - centerZ) <= radius) {
                        result.add(new Snapshot.Marker(Snapshot.PACK, pos.getX(), pos.getZ(), ""));
                    }
                    break;
                }
            }
        }
        return result;
    }

    @SubscribeEvent
    public static void levelTick(LevelTickEvent.Post event) {
        if (event.getLevel() instanceof ServerLevel level && level.getGameTime() % 20 == 0) get(level).second(level);
    }

    private void second(ServerLevel level) {
        long now = level.getGameTime();
        boolean enabled = enabled(level);
        var iterator = incidents.values().iterator();
        while (iterator.hasNext()) {
            Incident incident = iterator.next();
            boolean completed = enabled && tickIncident(level, incident, now);
            if (!enabled || completed) {
                discard(level, incident);
                iterator.remove();
                setDirty();
            }
        }
        if (enabled && now % 200 == 0) schedule(level, now);
        sendHud(level);
    }

    private void schedule(ServerLevel level, long now) {
        impulses.values().removeIf(sound -> sound.at(now) == 0);
        readings.values().removeIf(sound -> now - sound.time > 200);
        if (cooldown.values().removeIf(expiry -> expiry <= now)) setDirty();
        Set<BlockPos> sites = new HashSet<>();
        for (var faction : FactionData.get(level.getServer()).all()) {
            for (var core : faction.cores()) if (core.dimension().equals(level.dimension())) sites.add(core.pos());
        }
        var shelters = com.projectrebirth.shelter.Shelters.find(level);
        if (shelters != null) {
            var units = java.util.Arrays.stream(shelters.unitPositions()).mapToObj(BlockPos::of).toList();
            for (var room : shelters.roomsOf(units)) {
                if (room.isSealed() && !room.units().isEmpty()) sites.add(BlockPos.of(room.units().iterator().nextLong()));
            }
        }
        for (ServerPlayer player : level.players()) {
            if (!Gunnery.fair(player)) continue;
            around(level, player.blockPosition(), 3, block -> {
                if (block instanceof ShelterControlPanelBlockEntity) sites.add(block.getBlockPos());
            });
        }
        if (pressure.keySet().removeIf(pos -> !sites.contains(pos))) setDirty();
        for (BlockPos site : sites) {
            if (!level.isLoaded(site) || !occupied(level, site) || cooldown.containsKey(site)) {
                if (pressure.remove(site) != null) setDirty();
                continue;
            }
            int noise = noise(level, site);
            if (noise < WastelandConfig.EVENT_NOISE_THRESHOLD.get()) {
                if (pressure.remove(site) != null) setDirty();
                continue;
            }
            int count = pressure.merge(site, 1, Integer::sum);
            if (count >= 3 && start(level, Kind.WAVE.id, site, WastelandConfig.EVENT_WARNING_SECONDS.get(), noise / 24.0f)) {
                cooldown.put(site, now + WastelandConfig.EVENT_COOLDOWN.get() * 20L);
                pressure.remove(site);
            } else if (count > 3) pressure.put(site, 3);
            setDirty();
        }
        if (nextRoaming > now || !level.dimensionType().hasSkyLight()) return;
        List<ServerPlayer> candidates = level.players().stream().filter(Gunnery::fair).toList();
        if (candidates.isEmpty()) return;
        nextRoaming = now + WastelandConfig.EVENT_PATROL_INTERVAL.get() * 20L;
        setDirty();
        Kind kind = level.random.nextDouble() < WastelandConfig.EVENT_BEHEMOTH_CHANCE.get() && Wasteland.stage(level) >= 3
                ? Kind.BEHEMOTH : level.random.nextDouble() < WastelandConfig.EVENT_PACK_CHANCE.get() ? Kind.PACK : null;
        if (kind != null) start(level, kind.id, candidates.get(level.random.nextInt(candidates.size())).blockPosition(), 20, 1);
    }

    private boolean tickIncident(ServerLevel level, Incident incident, long now) {
        if (now >= incident.until || incident.kind == Kind.WAVE && !occupied(level, incident.site)) return true;
        if (!incident.active && now >= incident.next) {
            incident.active = true;
            announce(level, incident, true);
            setDirty();
        }
        if (!incident.active) return false;
        if (incident.kind == Kind.TIDE) {
            if (now >= incident.next) {
                if (level.players().stream().anyMatch(player -> Gunnery.fair(player) && nearby(player.blockPosition(), incident.site, HEARING))) {
                    MutantSpawner.trySpawn(level, incident.site, level.random);
                }
                incident.next = now + 400;
                setDirty();
            }
            return false;
        }
        if (incident.remaining > 0 && now >= incident.next && (incident.kind != Kind.WAVE || incident.members.size() < 40)) {
            int before = incident.members.size();
            spawn(level, incident);
            if (incident.members.size() == before) {
                incident.next = now + 100;
                setDirty();
                return ++incident.failures >= 6;
            }
            incident.failures = 0;
            incident.remaining--;
            if (incident.kind == Kind.WAVE) {
                incident.wave++;
                if (incident.wave > 1) announce(level, incident, true);
            }
            incident.next = now + WastelandConfig.EVENT_WAVE_GAP.get() * 20L;
            setDirty();
        }
        if (incident.remaining == 0 && incident.members.isEmpty()) {
            if (incident.kind == Kind.WAVE) reward(level, incident);
            return true;
        }
        Direction direction = APPROACHES[incident.approach()];
        BlockPos destination = incident.kind == Kind.WAVE ? incident.site : incident.site.relative(direction.getOpposite(), 36);
        for (UUID id : List.copyOf(incident.members)) {
            if (!(level.getEntity(id) instanceof Mob mob) || !mob.isAlive()) continue;
            if (incident.kind != Kind.WAVE && nearby(mob.blockPosition(), destination, 6)) {
                mob.discard();
                incident.members.remove(id);
                setDirty();
            } else if (mob.getTarget() == null || incident.kind != Kind.WAVE && mob.distanceToSqr(mob.getTarget()) > 100) {
                if (incident.kind != Kind.WAVE) mob.setTarget(null);
                if (mob.getNavigation().isDone() || now % 60 == 0) guide(level, mob, destination);
            }
        }
        if (incident.kind == Kind.WAVE && !incident.members.isEmpty()) enlistWanderers(level, incident);
        return false;
    }

    private static void guide(ServerLevel level, Mob mob, BlockPos destination) {
        Vec3 start = mob.position();
        Vec3 delta = Vec3.atBottomCenterOf(destination).subtract(start).multiply(1, 0, 1);
        BlockPos waypoint = BlockPos.containing(start.add(delta.scale(Math.min(1, 16 / Math.max(1, delta.length())))));
        BlockPos ground = surface(level, waypoint);
        if (ground != null) mob.getNavigation().moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5, 1.0);
    }

    private static void enlistWanderers(ServerLevel level, Incident incident) {
        var area = new AABB(incident.site).inflate(24, 12, 24);
        for (var wanderer : level.getEntitiesOfClass(com.projectrebirth.wanderers.WandererEntity.class, area,
                entity -> entity.isAlive() && entity.getTarget() == null)) {
            Mob nearest = null;
            double distance = 34 * 34;
            for (UUID id : incident.members) {
                if (level.getEntity(id) instanceof Mob mutant && mutant.isAlive()
                        && wanderer.distanceToSqr(mutant) < distance && wanderer.hasLineOfSight(mutant)) {
                    nearest = mutant;
                    distance = wanderer.distanceToSqr(mutant);
                }
            }
            if (nearest != null) wanderer.setTarget(nearest);
        }
    }

    private void spawn(ServerLevel level, Incident incident) {
        int stage = Wasteland.stage(level);
        Direction side = APPROACHES[incident.approach()];
        Direction across = side.getClockWise();
        for (int i = 0; i < incident.size; i++) {
            for (int attempt = 0; attempt < 5; attempt++) {
                BlockPos outside = incident.site.relative(side, 23 + level.random.nextInt(13))
                        .relative(across, level.random.nextInt(25) - 12);
                BlockPos ground = surface(level, outside);
                if (ground == null) continue;
                EntityType<? extends Mob> type = incident.kind == Kind.BEHEMOTH ? HostileRegistry.BEHEMOTH.get()
                        : waveSpecies(level, stage);
                Mob mob = type.create(level, null, ground, MobSpawnType.EVENT, false, false);
                if (mob == null) continue;
                if (!level.noCollision(mob) || mob.isInLiquid() || !level.getWorldBorder().isWithinBounds(ground)) {
                    mob.discard();
                    continue;
                }
                mob.setPersistenceRequired();
                mob.getPersistentData().putUUID(MEMBERSHIP, incident.id);
                if (!level.addFreshEntity(mob)) continue;
                strengthen(level, mob);
                incident.members.add(mob.getUUID());
                break;
            }
        }
    }

    private static EntityType<? extends Mob> waveSpecies(ServerLevel level, int stage) {
        EntityType<? extends Mob> type = switch (level.random.nextInt(stage >= 3 ? 5 : 3)) {
            case 0 -> HostileRegistry.CRAWLER.get();
            case 1 -> HostileRegistry.GLOWING_GHOUL.get();
            case 3 -> HostileRegistry.HUNTER.get();
            case 4 -> HostileRegistry.SCREAMER.get();
            default -> HostileRegistry.MUTATED_HOUND.get();
        };
        return com.projectrebirth.config.RebirthConfig.mutantEnabled(EntityType.getKey(type).getPath())
                ? type : HostileRegistry.MUTATED_HOUND.get();
    }

    private static BlockPos surface(ServerLevel level, BlockPos column) {
        if (!level.isLoaded(column)) return null;
        BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column);
        if (validGround(level, ground)) return ground;
        for (int offset = 0; offset <= 12; offset++) {
            BlockPos above = column.above(offset);
            if (validGround(level, above)) return above;
            BlockPos below = column.below(offset);
            if (offset > 0 && validGround(level, below)) return below;
        }
        return null;
    }

    private static boolean validGround(ServerLevel level, BlockPos pos) {
        BlockPos below = pos.below();
        var support = level.getBlockState(below);
        return level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())
                && !support.is(net.minecraft.world.level.block.Blocks.BARRIER) && level.getFluidState(below).isEmpty()
                && support.isFaceSturdy(level, below, Direction.UP);
    }

    private static void discard(ServerLevel level, Incident incident) {
        for (UUID member : incident.members) {
            Entity entity = level.getEntity(member);
            if (entity != null) entity.discard();
        }
    }

    private static void reward(ServerLevel level, Incident incident) {
        BlockPos at = surface(level, incident.site);
        for (Direction side : APPROACHES) {
            if (at != null) break;
            at = surface(level, incident.site.relative(side, 2));
        }
        if (at == null) return;
        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(at)).create(LootContextParamSets.CHEST);
        for (var item : level.getServer().reloadableRegistries().getLootTable(REWARD).getRandomItems(params)) {
            var drop = new net.minecraft.world.entity.item.ItemEntity(level, at.getX() + 0.5, at.getY() + 0.3, at.getZ() + 0.5, item);
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
        for (ServerPlayer player : level.players()) {
            if (nearby(player.blockPosition(), at, HEARING)) player.sendSystemMessage(Component.translatable("wasteland.projectrebirth.wave_complete"));
        }
    }

    private static void announce(ServerLevel level, Incident incident, boolean active) {
        Alert alert = alert(level, incident);
        for (ServerPlayer player : level.players()) {
            if (!nearby(player.blockPosition(), incident.site, HEARING)) continue;
            player.sendSystemMessage(alert.message());
            if (!active) player.playNotifySound(com.projectrebirth.core.ModSounds.ENVIRONMENT_SIREN.get(), SoundSource.HOSTILE, 0.7f, 1.0f);
        }
    }

    private void sendHud(ServerLevel level) {
        Set<UUID> current = new HashSet<>();
        for (ServerPlayer player : level.players()) {
            if (!player.connection.hasChannel(LocalEventPayload.TYPE)) continue;
            Alert alert = nearest(level, player.blockPosition(), false);
            if (alert != null) {
                current.add(player.getUUID());
                PacketDistributor.sendToPlayer(player, LocalEventPayload.of(alert));
            } else if (notified.contains(player.getUUID())) {
                PacketDistributor.sendToPlayer(player, LocalEventPayload.CALM);
            }
        }
        notified.clear();
        notified.addAll(current);
    }

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        if (!(event.getEntity().level() instanceof ServerLevel level) || !event.getEntity().getPersistentData().hasUUID(MEMBERSHIP)) return;
        LocalEvents data = get(level);
        Incident incident = data.incidents.get(event.getEntity().getPersistentData().getUUID(MEMBERSHIP));
        if (incident != null && incident.members.remove(event.getEntity().getUUID())) data.setDirty();
    }

    @SubscribeEvent
    public static void joined(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !event.getEntity().getPersistentData().hasUUID(MEMBERSHIP)) return;
        if (!enabled(level) || !get(level).incidents.containsKey(event.getEntity().getPersistentData().getUUID(MEMBERSHIP))) event.setCanceled(true);
    }

    private static boolean occupied(ServerLevel level, BlockPos site) {
        return !WastelandConfig.EVENT_REQUIRE_PLAYERS.get()
                || level.players().stream().anyMatch(player -> Gunnery.fair(player) && nearby(player.blockPosition(), site, HEARING));
    }

    private static boolean nearby(BlockPos a, BlockPos b, int radius) {
        return horizontal(a, b) <= radius * radius && Math.abs(a.getY() - b.getY()) < 40;
    }

    private static double horizontal(BlockPos a, BlockPos b) {
        double dx = (double) a.getX() - b.getX();
        double dz = (double) a.getZ() - b.getZ();
        return dx * dx + dz * dz;
    }
}
