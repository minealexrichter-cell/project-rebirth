package com.projectrebirth.gametest;

import java.util.UUID;

import com.mojang.authlib.GameProfile;
import com.projectrebirth.bodies.BodyClass;
import com.projectrebirth.bodies.BodyItems;
import com.projectrebirth.garrison.AndroidEntity;
import com.projectrebirth.garrison.Androids;
import com.projectrebirth.garrison.GarrisonRegistry;
import com.projectrebirth.garrison.MachineTask;
import com.projectrebirth.multiblock.MultiblockRegistry;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayerFactory;

/** Repeatable development course, built only by an explicit command at an unused site. */
final class AndroidRouteCourse {
    private enum Lane {
        WALL, BRIDGE, STEP, DETOUR, PROTECTED, NO_SUPPLIES, WORK, PICKUP, TRAP;

        BlockPos start(BlockPos origin) {
            return origin.south(ordinal() * 6);
        }

        String tag() {
            return "route_course_" + name().toLowerCase(java.util.Locale.ROOT);
        }
    }

    private AndroidRouteCourse() {}

    static int build(ServerPlayer owner, BlockPos origin) {
        ServerLevel level = owner.serverLevel();
        int depth = (Lane.values().length - 1) * 6 + 5;
        for (BlockPos pos : BlockPos.betweenClosed(origin.offset(0, 1, 0), origin.offset(17, 5, depth - 1))) {
            if (!level.isLoaded(pos) || !level.isEmptyBlock(pos)) {
                owner.sendSystemMessage(Component.literal("Choose empty loaded ground. The course is 18 × " + depth + " blocks."));
                return 0;
            }
        }
        for (Lane lane : Lane.values()) {
            buildLane(owner, lane.start(origin), lane);
        }
        owner.sendSystemMessage(Component.literal(Lane.values().length + " route lanes ready at " + origin.toShortString()));
        return Lane.values().length;
    }

    private static void buildLane(ServerPlayer owner, BlockPos at, Lane lane) {
        ServerLevel level = owner.serverLevel();
        for (BlockPos floor : BlockPos.betweenClosed(at, at.offset(17, 0, 4))) {
            level.setBlockAndUpdate(floor, floor.getZ() == at.getZ() + 2 ? Blocks.LIGHT_GRAY_CONCRETE.defaultBlockState()
                    : Blocks.SMOOTH_STONE.defaultBlockState());
        }
        for (BlockPos pos : BlockPos.betweenClosed(at.above(), at.offset(17, 5, 4))) {
            int x = pos.getX() - at.getX();
            int z = pos.getZ() - at.getZ();
            if (x == 0 || x == 17 || z != 2 && (lane != Lane.DETOUR || z == 0 || z == 4)) {
                level.setBlockAndUpdate(pos, Blocks.BARRIER.defaultBlockState());
            }
        }
        int top = lane == Lane.STEP ? 3 : 1;
        switch (lane) {
            case WALL, WORK, PICKUP -> {
                put(level, at, 7, 1, Blocks.DIRT);
                put(level, at, 7, 2, Blocks.DIRT);
                put(level, at, 7, 3, Blocks.BEDROCK);
            }
            case BRIDGE, NO_SUPPLIES -> {
                for (int x = 6; x <= 8; x++) {
                    for (int y = -4; y <= 0; y++) {
                        put(level, at, x, y, Blocks.AIR);
                    }
                }
            }
            case STEP -> {
                for (int x = 8; x <= 16; x++) {
                    put(level, at, x, 1, Blocks.STONE);
                    put(level, at, x, 2, Blocks.STONE);
                }
            }
            case DETOUR -> {
                put(level, at, 7, 1, Blocks.GOLD_BLOCK);
                put(level, at, 7, 2, Blocks.GOLD_BLOCK);
            }
            case PROTECTED -> {
                level.setBlockAndUpdate(at.offset(7, 1, 4), MultiblockRegistry.WORKSHOP_CONTROLLER.get().defaultBlockState()
                        .setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
                put(level, at, 7, 1, Blocks.IRON_BLOCK);
                put(level, at, 7, 2, Blocks.IRON_BLOCK);
                put(level, at, 7, 3, Blocks.BEDROCK);
            }
            case TRAP -> {
                for (BlockPos pos : BlockPos.betweenClosed(at.offset(2, -4, 1), at.offset(4, 0, 3))) {
                    boolean shaft = pos.getX() == at.getX() + 3 && pos.getZ() == at.getZ() + 2 && pos.getY() > at.getY() - 4;
                    level.setBlockAndUpdate(pos, shaft ? Blocks.AIR.defaultBlockState() : Blocks.BEDROCK.defaultBlockState());
                }
            }
        }

        BlockPos chest = at.offset(lane == Lane.WORK || lane == Lane.PICKUP ? 2 : 15, top, 2);
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        if (level.getBlockEntity(chest) instanceof Container container && lane != Lane.WORK && lane != Lane.PICKUP) {
            container.setItem(0, new ItemStack(Items.IRON_HOE));
        }
        BodyClass body = lane == Lane.STEP || lane == Lane.WORK ? BodyClass.BASIC_ROBOT : BodyClass.PREMIUM_SYNTHETIC;
        ItemStack packed = new ItemStack(BodyItems.item(body));
        packed.set(GarrisonRegistry.ANDROID_PARTS.get(), new GarrisonRegistry.AndroidParts(new ItemStack(GarrisonRegistry.AI_CORE.get()),
                new ItemStack(GarrisonRegistry.WORK_MODULE.get())));
        // A separate test owner per lane keeps the course independent of the observer's existing machines and limits.
        ServerPlayer operator = FakePlayerFactory.get(level, new GameProfile(UUID.randomUUID(), "RouteTest_" + lane.ordinal()));
        AndroidEntity android = Androids.place(level, operator, packed, body, at.offset(3, 1, 2), -90);
        if (android == null) {
            owner.sendSystemMessage(Component.literal("Worker could not be placed in " + lane));
            return;
        }
        android.setCustomName(Component.literal(lane.name()));
        android.setCustomNameVisible(true);
        android.addTag(lane.tag());
        if (lane != Lane.NO_SUPPLIES) {
            android.gear().setItem(1, new ItemStack(Items.COBBLESTONE, 8));
        }
        BlockPos task = at.offset(13, top, 2);
        String kind = "farm";
        if (lane == Lane.WORK) {
            kind = "mine";
            android.gear().setItem(0, new ItemStack(Items.IRON_PICKAXE));
            put(level, at, 13, 1, Blocks.IRON_ORE);
        }
        if (lane == Lane.PICKUP) {
            android.gear().setItem(0, new ItemStack(Items.IRON_HOE));
            var item = new net.minecraft.world.entity.item.ItemEntity(level, task.getX() + 0.5, task.getY() + 0.2,
                    task.getZ() + 0.5, new ItemStack(Items.WHEAT, 7));
            item.setDeltaMovement(0, 0, 0);
            level.addFreshEntity(item);
        }
        android.machineCore().setTask(MachineTask.work(kind, task, task, chest));
    }

    private static void put(ServerLevel level, BlockPos at, int x, int y, Block block) {
        level.setBlockAndUpdate(at.offset(x, y, 2), block.defaultBlockState());
    }

    static int status(CommandSourceStack source, BlockPos origin) {
        ServerLevel level = source.getLevel();
        int found = 0;
        for (Lane lane : Lane.values()) {
            BlockPos at = lane.start(origin);
            var workers = level.getEntitiesOfClass(AndroidEntity.class, new AABB(
                    Vec3.atLowerCornerOf(at.offset(-1, -5, -1)), Vec3.atLowerCornerOf(at.offset(19, 8, 6))),
                    android -> android.getTags().contains(lane.tag()));
            if (workers.isEmpty()) {
                source.sendSuccess(() -> Component.literal(lane + " missing"), false);
                continue;
            }
            found++;
            AndroidEntity worker = workers.getFirst();
            int cobble = 0;
            int wheat = 0;
            for (int i = 1; i < 36; i++) {
                ItemStack stack = worker.gear().getItem(i);
                cobble += stack.is(Items.COBBLESTONE) ? stack.getCount() : 0;
                wheat += stack.is(Items.WHEAT) ? stack.getCount() : 0;
            }
            if (lane == Lane.PICKUP && level.getBlockEntity(at.offset(2, 1, 2)) instanceof Container chest) {
                for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                    ItemStack stack = chest.getItem(slot);
                    wheat += stack.is(Items.WHEAT) ? stack.getCount() : 0;
                }
            }
            String line = "%s at %s, hand %s, cobble %d, wheat %d, obstacle %s, target %s".formatted(lane,
                    worker.blockPosition().subtract(at).toShortString(), worker.gear().getItem(0).getItem(), cobble, wheat,
                    level.getBlockState(at.offset(7, 1, 2)).getBlock(), level.getBlockState(at.offset(13, lane == Lane.STEP ? 3 : 1, 2)).getBlock());
            source.sendSuccess(() -> Component.literal(line), false);
        }
        return found;
    }
}
