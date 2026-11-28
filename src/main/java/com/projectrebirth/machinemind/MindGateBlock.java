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
                || robot.blockPosition().distSqr(home.pos()) > 225
                || !(level.getBlockEntity(home.pos()) instanceof MindComputerBlockEntity computer)) {
            return;
        }
        for (BlockPos pos : BlockPos.betweenClosed(robot.blockPosition().offset(-1, -1, -1), robot.blockPosition().offset(1, 1, 1))) {
            BlockState state = level.getBlockState(pos);
            if (state.getBlock() instanceof MindGateBlock gate && !state.getValue(OPEN)
                    && computer.plan(level).stream().anyMatch(cell -> cell.pos().equals(pos) && cell.state().is(gate))) {
                gate.setOpen(level, pos, state, true);
                level.scheduleTick(pos, gate, CLOSE_DELAY);
            }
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
