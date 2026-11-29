package com.projectrebirth.machinemind;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import javax.annotation.Nullable;

import com.projectrebirth.ProjectRebirth;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * 1.9.0, block F: the nodes of the machine mind that woke in the world, alive and destroyed (a destroyed one keeps its number).
 * Owner's change: maxNodes is how many live at once; while that many live no new base is generated, and a destroyed one frees
 * its place (a base generated in a race sleeps and asks again). Kept with the Overworld.
 */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID)
public final class MindNodes extends SavedData {
    private static final String NAME = ProjectRebirth.MOD_ID + "_mind_nodes";

    /** @param number its short name in commands and on maps */
    public record Node(UUID id, int number, ResourceKey<Level> dimension, BlockPos pos, int stage, boolean alive) {
    }

    public record Raid(BlockPos target, long until) {}

    private final Map<UUID, Node> nodes = new LinkedHashMap<>();
    private final Map<UUID, Raid> raids = new LinkedHashMap<>();
    private final Map<UUID, UUID> calamities = new LinkedHashMap<>();

    /**
     * The living nodes of the running server, for the world generation threads (they may not read the list itself); -1 before it
     * is known. Only the list of the world publishes it, never one a test makes.
     */
    private static volatile int published = -1;
    private boolean shared;

    public static MindNodes get(MinecraftServer server) {
        return of(server.overworld());
    }

    private static MindNodes of(ServerLevel overworld) {
        MindNodes data = overworld.getDataStorage().computeIfAbsent(new Factory<>(MindNodes::new, MindNodes::load), NAME);
        if (!data.shared) {
            data.shared = true;
            data.publish();
        }
        return data;
    }

    /** Whether the world has as many living nodes as may be at once: then no new base is generated. */
    public static boolean full(int max) {
        int living = published;
        return living >= 0 && living >= max;
    }

    /** The Overworld loads, before its first chunks are generated: its count is told to the world generation. */
    @SubscribeEvent
    static void onLevelLoad(LevelEvent.Load event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD) {
            of(level);
        }
    }

    /** The server stopped: the next world tells its own. */
    @SubscribeEvent
    static void onServerStopped(ServerStoppedEvent event) {
        published = -1;
    }

    private void publish() {
        if (shared) {
            published = living();
        }
    }

    public static MindNodes load(CompoundTag tag, HolderLookup.Provider registries) {
        MindNodes out = new MindNodes();
        for (Tag entry : tag.getList("nodes", Tag.TAG_COMPOUND)) {
            CompoundTag node = (CompoundTag) entry;
            ResourceLocation dimension = ResourceLocation.tryParse(node.getString("dimension"));
            if (dimension != null && node.hasUUID("id")) {
                UUID id = node.getUUID("id");
                out.nodes.put(id, new Node(id, node.getInt("number"), ResourceKey.create(Registries.DIMENSION, dimension),
                        BlockPos.of(node.getLong("pos")), node.getInt("stage"), node.getBoolean("alive")));
                if (node.getBoolean("alive") && node.hasUUID("calamity")) {
                    out.calamities.put(id, node.getUUID("calamity"));
                }
                if (node.getBoolean("alive") && node.contains("raid_target")) {
                    out.raids.put(id, new Raid(BlockPos.of(node.getLong("raid_target")), node.getLong("raid_until")));
                }
            }
        }
        return out;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        for (Node node : nodes.values()) {
            CompoundTag entry = new CompoundTag();
            entry.putUUID("id", node.id());
            entry.putInt("number", node.number());
            entry.putString("dimension", node.dimension().location().toString());
            entry.putLong("pos", node.pos().asLong());
            entry.putInt("stage", node.stage());
            entry.putBoolean("alive", node.alive());
            UUID calamity = calamities.get(node.id());
            if (calamity != null) entry.putUUID("calamity", calamity);
            Raid raid = raids.get(node.id());
            if (raid != null) {
                entry.putLong("raid_target", raid.target().asLong());
                entry.putLong("raid_until", raid.until());
            }
            list.add(entry);
        }
        tag.put("nodes", list);
        return tag;
    }

    /**
     * A node wakes: enters it, or says no (and stays out of the list) while the world has as many living ones as it may; a
     * destroyed one frees its place. A forced one (a command) always enters.
     */
    public boolean wake(UUID id, ServerLevel level, BlockPos pos, int stage, int max, boolean forced) {
        if (nodes.containsKey(id)) {
            return nodes.get(id).alive();
        }
        if (!forced && living() >= max) {
            return false;
        }
        int number = nodes.values().stream().mapToInt(Node::number).max().orElse(0) + 1;
        nodes.put(id, new Node(id, number, level.dimension(), pos.immutable(), stage, true));
        setDirty();
        publish();
        return true;
    }

    public void update(UUID id, int stage, boolean alive) {
        Node node = nodes.get(id);
        if (!alive) {
            clearRaid(id);
        }
        if (node != null && (node.stage() != stage || node.alive() != alive)) {
            nodes.put(id, new Node(id, node.number(), node.dimension(), node.pos(), stage, alive));
            setDirty();
            publish();
        }
    }

    @Nullable
    public Node byId(UUID id) {
        return nodes.get(id);
    }

    @Nullable
    public Node byNumber(int number) {
        return nodes.values().stream().filter(node -> node.number() == number).findFirst().orElse(null);
    }

    public boolean alive(UUID id) {
        Node node = nodes.get(id);
        return node != null && node.alive();
    }

    public int living() {
        return (int) nodes.values().stream().filter(Node::alive).count();
    }

    public Collection<Node> all() {
        return nodes.values();
    }

    @Nullable
    Raid raid(UUID id) {
        return raids.get(id);
    }

    void recordRaid(UUID id, BlockPos target, long until) {
        raids.put(id, new Raid(target.immutable(), until));
        setDirty();
    }

    void clearRaid(UUID id) {
        if (raids.remove(id) != null) {
            setDirty();
        }
    }

    boolean hasCalamity(UUID node) {
        return calamities.containsKey(node);
    }

    void recordCalamity(UUID node, UUID unit) {
        calamities.put(node, unit);
        setDirty();
    }

    void clearCalamity(UUID node, UUID unit) {
        if (calamities.remove(node, unit)) setDirty();
    }

    /** Forgets a node (tests). */
    public void forget(UUID id) {
        calamities.remove(id);
        clearRaid(id);
        if (nodes.remove(id) != null) {
            setDirty();
            publish();
        }
    }

    /** The living nodes of a dimension within a square of blocks around a place. */
    public List<Node> near(Level level, int x, int z, int range) {
        List<Node> out = new ArrayList<>();
        for (Node node : nodes.values()) {
            if (node.alive() && node.dimension() == level.dimension() && Math.abs(node.pos().getX() - x) <= range && Math.abs(node.pos().getZ() - z) <= range) {
                out.add(node);
            }
        }
        return out;
    }
}
