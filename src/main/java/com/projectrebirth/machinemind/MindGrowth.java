package com.projectrebirth.machinemind;

import javax.annotation.Nullable;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.config.WastelandConfig;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * 1.9.0, owner's change: a node grows by points, not by days. A creature or a player killed by a machine of a node (its
 * shot, arrow or rocket counts as the machine) gives that node points; mining by its drones is counted in
 * {@link MindDroneEntity}, losses in the module, generator and drone. Machines of the mind give nothing for one another.
 */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID)
public final class MindGrowth {
    private MindGrowth() {}

    @SubscribeEvent
    public static void died(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel server) || victim instanceof MindUnit || victim instanceof ArmorStand) {
            return;
        }
        Entity killer = event.getSource().getEntity();
        if (!(killer instanceof MindUnit unit) || unit.node() == null) {
            return;
        }
        if (victim instanceof ServerPlayer player && (player.isCreative() || player.isSpectator())) {
            return;
        }
        MindComputerBlockEntity computer = computer(server, unit);
        if (computer != null && computer.active()) {
            computer.addPoints(victim instanceof ServerPlayer ? WastelandConfig.MIND_POINTS_PLAYER.get() : WastelandConfig.MIND_POINTS_MOB.get());
        }
    }

    /** The computer of a machine's node, if its land is loaded. */
    @Nullable
    static MindComputerBlockEntity computer(ServerLevel server, MindUnit unit) {
        MindNodes.Node node = MindNodes.get(server.getServer()).byId(unit.node());
        if (node == null || !node.dimension().equals(server.dimension()) || !server.isLoaded(node.pos())) {
            return null;
        }
        return server.getBlockEntity(node.pos()) instanceof MindComputerBlockEntity computer && computer.nodeId().equals(unit.node())
                ? computer : null;
    }
}
