package com.projectrebirth.machinemind;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.AABB;

import java.util.Optional;
import javax.annotation.Nullable;

/** The base gate closes when the frames have passed; manually opened and powered gates keep vanilla behavior. */
public final class MindGateBlock extends FenceGateBlock {
    private static final int CLOSE_DELAY = 20;

    public MindGateBlock(Properties properties) {
        super(Optional.empty(), properties, Optional.of(net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN),
                Optional.of(net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE));
    }

    static void openFor(ServerLevel level, MindRattlerEntity robot, @Nullable MindNodes.Node home) {
        if (home == null || !home.dimension().equals(level.dimension()) || !level.isLoaded(home.pos())
                || robot.blockPosition().distSqr(home.pos()) > 400
                || !(level.getBlockEntity(home.pos()) instanceof MindComputerBlockEntity computer)) {
            return;
        }
        // 2026-11-29: a gate within a block of its body (a wide machine reaches farther) opens with the whole gateway beside it,
        // so that a wide machine passes (the gates are five blocks wide)
        AABB reach = robot.getBoundingBox().inflate(1.0, 0.0, 1.0).expandTowards(0.0, -1.0, 0.0);
        java.util.Set<BlockPos> gates = null;
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(reach.minX, reach.minY, reach.minZ), BlockPos.containing(reach.maxX, reach.maxY, reach.maxZ))) {
            if (!(level.getBlockState(at).getBlock() instanceof MindGateBlock)) {
                continue;
            }
            if (gates == null) {
                gates = new java.util.HashSet<>(computer.gates(level));
            }
            if (!gates.contains(at)) {
                continue;
            }
            BlockPos pos = at.immutable();
            for (net.minecraft.core.Direction side : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                for (BlockPos next = pos; gates.contains(next); next = next.relative(side)) {
                    BlockState state = level.getBlockState(next);
                    if (state.getBlock() instanceof MindGateBlock gate && !state.getValue(OPEN)) {
                        gate.setOpen(level, next, state, true);
                        level.scheduleTick(next, gate, CLOSE_DELAY);
                    }
                }
            }
            return;
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (!state.getValue(OPEN) || state.getValue(POWERED)) {
            return;
        }
        if (!level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(pos).inflate(0.4)).isEmpty()) {
            level.scheduleTick(pos, this, CLOSE_DELAY);
            return;
        }
        setOpen(level, pos, state, false);
    }

    private void setOpen(Level level, BlockPos pos, BlockState state, boolean open) {
        level.setBlock(pos, state.setValue(OPEN, open), 10);
        level.playSound(null, pos, open ? net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN : net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE,
                net.minecraft.sounds.SoundSource.BLOCKS, 1.0f, 1.0f);
        level.gameEvent(open ? GameEvent.BLOCK_OPEN : GameEvent.BLOCK_CLOSE, pos, GameEvent.Context.of(state));
    }
}
