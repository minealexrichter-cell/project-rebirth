package com.projectrebirth.machinemind;

import java.util.Comparator;
import java.util.HashSet;
import java.util.Set;

import javax.annotation.Nullable;

import com.projectrebirth.config.WastelandConfig;
import com.projectrebirth.factions.FactionData;
import com.projectrebirth.hostile.Gunnery;
import com.projectrebirth.wanderers.WandererEntity;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.npc.Villager;
import net.minecraft.world.phys.AABB;

/** Chooses the nearest occupied target (faction core, sealed shelter, wanderer camp, village) without loading terrain or sending a raid to an empty player base. */
public final class MindRaids {
    static final int OCCUPANCY = 40;

    private MindRaids() {}

    static boolean occupied(ServerLevel level, BlockPos pos) {
        return level.players().stream().anyMatch(player -> Gunnery.fair(player) && pos.distToCenterSqr(player.position()) <= OCCUPANCY * OCCUPANCY);
    }

    @Nullable
    static BlockPos destination(ServerLevel level, BlockPos origin, int radius) {
        Set<BlockPos> sites = new HashSet<>();
        for (var faction : FactionData.get(level.getServer()).all()) {
            for (var core : faction.cores()) {
                if (core.dimension().equals(level.dimension())) {
                    sites.add(core.pos().above());
                }
            }
        }
        // a shelter: a sealed room with an air filtration unit, as for a mutant wave
        var shelters = com.projectrebirth.shelter.Shelters.find(level);
        if (shelters != null) {
            var units = java.util.Arrays.stream(shelters.unitPositions()).mapToObj(BlockPos::of)
                    .filter(pos -> pos.distSqr(origin) <= radius * (double) radius).toList();
            for (var room : shelters.roomsOf(units)) {
                if (room.isSealed() && !room.units().isEmpty()) {
                    sites.add(BlockPos.of(room.units().iterator().nextLong()));
                }
            }
        }
        for (ServerPlayer player : level.players()) {
            if (!Gunnery.fair(player) || origin.distToCenterSqr(player.position()) > (radius + OCCUPANCY) * (double) (radius + OCCUPANCY)) {
                continue;
            }
            var area = player.getBoundingBox().inflate(OCCUPANCY, 16, OCCUPANCY);
            for (WandererEntity head : level.getEntitiesOfClass(WandererEntity.class, area,
                    entity -> entity.isAlive() && entity.isLeader() && entity.campfire() != null)) {
                sites.add(head.campfire().above());
            }
            level.getPoiManager().find(type -> type.is(net.minecraft.world.entity.ai.village.poi.PoiTypes.MEETING),
                    pos -> level.isLoaded(pos) && !level.getEntitiesOfClass(Villager.class, new AABB(pos).inflate(24), Villager::isAlive).isEmpty(),
                    player.blockPosition(), OCCUPANCY, net.minecraft.world.entity.ai.village.poi.PoiManager.Occupancy.ANY)
                    .map(BlockPos::above).ifPresent(sites::add);
        }
        return sites.stream().filter(pos -> level.isLoaded(pos) && pos.distSqr(origin) <= radius * (double) radius && occupied(level, pos))
                .min(Comparator.<BlockPos>comparingDouble(origin::distSqr).thenComparingLong(BlockPos::asLong)).orElse(null);
    }

    public static int warning(ServerLevel level, BlockPos station) {
        if (!WastelandConfig.MIND_RAIDS.get() || !MindComputerBlockEntity.enabled(level)) {
            return 0;
        }
        int radius = WastelandConfig.MIND_RAID_RADIUS.get() + OCCUPANCY;
        MindNodes nodes = MindNodes.get(level.getServer());
        for (MindNodes.Node node : nodes.near(level, station.getX(), station.getZ(), radius)) {
            MindNodes.Raid raid = nodes.raid(node.id());
            if (raid == null || level.getGameTime() >= raid.until() || raid.target().distSqr(station) > OCCUPANCY * OCCUPANCY
                    || !occupied(level, raid.target())) {
                continue;
            }
            int dx = node.pos().getX() - station.getX();
            int dz = node.pos().getZ() - station.getZ();
            return Math.abs(dx) > Math.abs(dz) ? (dx > 0 ? 2 : 4) : (dz > 0 ? 3 : 1);
        }
        return 0;
    }

    public static Component warningText(int direction) {
        String name = switch (direction) {
            case 1 -> "north";
            case 2 -> "east";
            case 3 -> "south";
            case 4 -> "west";
            default -> null;
        };
        return name == null ? Component.empty() : Component.translatable("message.projectrebirth.mind_raid." + name);
    }
}
