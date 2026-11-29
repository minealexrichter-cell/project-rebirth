package com.projectrebirth.gametest;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.bodies.BodyClass;
import com.projectrebirth.bodies.BodyItems;
import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.garrison.AiCoreItem;
import com.projectrebirth.garrison.AndroidEntity;
import com.projectrebirth.garrison.Androids;
import com.projectrebirth.garrison.ConsoleAlarm;
import com.projectrebirth.garrison.GarrisonRegistry;
import com.projectrebirth.garrison.MachineTask;
import com.projectrebirth.garrison.MineShaft;
import com.projectrebirth.garrison.WorkSites;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.9 (owner's report: miners get stuck and leave blocks): whole 16 × 16 quarries in hilly ground with dirt, gravel, ores, a cave
 * through the wall, a spring and a lava pocket, run by hand only (group projectrebirth_bench):
 * <ul>
 *   <li>REBIRTH_BENCH=quarry: twenty layers, the chest by the quarry;</li>
 *   <li>REBIRTH_BENCH=quarry_deep: sixty layers, the first fifty already dug (as after hours of work), the chest twenty blocks
 *   off, and a gear nearly full of handed-in cargo, so that it climbs out and goes down the stair again and again.</li>
 * </ul>
 * The work speed is raised for the run; the chest stands for a storage (it is emptied); the charge is kept full (no service post).
 * The log gets the miner's state every 1000 ticks and every block left in the quarry at the end; the run fails when it stands
 * still for 12000 ticks or reports the quarry done with blocks left in it.
 */
@GameTestHolder(PlanTests.BENCH)
@PrefixGameTestTemplate(false)
public class QuarryBenchGameTests {
    private static final int MASS = 40;
    private static final int SIZE = 16;

    @GameTest(template = "floor_48x48", timeoutTicks = 200000)
    public static void aMinerDigsOutAWholeQuarryInHillyGround(GameTestHelper helper) {
        if (!"quarry".equals(System.getenv("REBIRTH_BENCH"))) {
            helper.succeed();
            return;
        }
        run(helper, 23, 0, new BlockPos(9, 0, 9), 0);
    }

    @GameTest(template = "floor_48x48", timeoutTicks = 300000)
    public static void aMinerGoesUpAndDownADeepQuarry(GameTestHelper helper) {
        if (!"quarry_deep".equals(System.getenv("REBIRTH_BENCH"))) {
            helper.succeed();
            return;
        }
        run(helper, 63, 50, new BlockPos(38, 0, 38), 26);
    }

    /**
     * The ground with its hills about `height` over the floor, the quarry at (12, 12) of the floor down to 5 over it, `dug` layers
     * of it already dug, the chest at `chestColumn`, and `cargo` slots of its gear full of what it hands in first.
     */
    private static void run(GameTestHelper helper, int height, int dug, BlockPos chestColumn, int cargo) {
        ServerLevel level = helper.getLevel();
        BlockPos a = helper.absolutePos(BlockPos.ZERO), b = helper.absolutePos(new BlockPos(47, 0, 47));
        BlockPos o = new BlockPos(Math.min(a.getX(), b.getX()), a.getY(), Math.min(a.getZ(), b.getZ()));
        ground(level, o, height);

        int[] saved = {RebirthConfig.MINE_DEPTH.get(), RebirthConfig.MINE_SIZE.get(), RebirthConfig.MINE_TORCH_EVERY.get()};
        double speed = RebirthConfig.androidStats(BodyClass.PREMIUM_SYNTHETIC).workSpeed().get();
        int depth = o.getY() + 5;
        RebirthConfig.MINE_DEPTH.set(depth);
        RebirthConfig.MINE_SIZE.set(SIZE);
        RebirthConfig.MINE_TORCH_EVERY.set(4);
        RebirthConfig.androidStats(BodyClass.PREMIUM_SYNTHETIC).workSpeed().set(10.0);
        Runnable restore = () -> {
            RebirthConfig.MINE_DEPTH.set(saved[0]);
            RebirthConfig.MINE_SIZE.set(saved[1]);
            RebirthConfig.MINE_TORCH_EVERY.set(saved[2]);
            RebirthConfig.androidStats(BodyClass.PREMIUM_SYNTHETIC).workSpeed().set(speed);
        };

        BlockPos corner = MineShaft.siteAt(level, o.getX() + 12, o.getZ() + 12, List.of());
        if (corner == null) {
            restore.run();
            helper.fail("No quarry fits the bench ground");
            return;
        }
        // the layers dug before (all but the stair)
        for (int layer = 0; layer < dug; layer++) {
            for (int x = 0; x < SIZE; x++) {
                for (int z = 0; z < SIZE; z++) {
                    BlockPos pos = corner.offset(x, -layer, z);
                    if (!isStep(corner, pos)) {
                        level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                    }
                }
            }
        }
        BlockPos chestAt = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, o.offset(chestColumn.getX(), 0, chestColumn.getZ()));
        level.setBlock(chestAt, Blocks.CHEST.defaultBlockState(), 3);
        if (level.getBlockEntity(chestAt) instanceof Container chest) {
            // spare pickaxes: a worn-out one is fetched again from the chest
            chest.setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
            chest.setItem(1, new ItemStack(Items.DIAMOND_PICKAXE));
        }

        UUID id = UUID.randomUUID();
        ServerPlayer owner = net.neoforged.neoforge.common.util.FakePlayerFactory.get(level,
                new com.mojang.authlib.GameProfile(id, "quarry_" + id.toString().substring(0, 6)));
        owner.setGameMode(GameType.SURVIVAL);
        ItemStack core = new ItemStack(GarrisonRegistry.AI_CORE.get());
        AiCoreItem.bind(core, owner);
        ItemStack body = new ItemStack(BodyItems.item(BodyClass.PREMIUM_SYNTHETIC));
        body.set(GarrisonRegistry.ANDROID_PARTS.get(), new GarrisonRegistry.AndroidParts(core, new ItemStack(GarrisonRegistry.WORK_MODULE.get())));
        AndroidEntity android = Androids.place(level, owner, body, BodyClass.PREMIUM_SYNTHETIC, chestAt.east(), 0.0f);
        helper.assertTrue(android != null, "A work android stands");
        android.gear().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        android.gear().setItem(1, new ItemStack(Items.IRON_SHOVEL));
        android.gear().setItem(2, new ItemStack(Items.COBBLESTONE, 16));
        android.gear().setItem(3, new ItemStack(Items.TORCH, 16));
        WorkSites.get(level.getServer()).set(android.getUUID(), new WorkSites.Site("mine", level.dimension(), corner, Direction.EAST, dug));
        android.machineCore().setTask(new MachineTask(MachineTask.Type.WORK, Optional.empty(), List.of(), Optional.empty(), Optional.empty(),
                Optional.of(chestAt), Optional.empty(), "mine"));
        ProjectRebirth.LOGGER.info("[quarry bench] corner {} depth {} chest {} dug {}", corner, depth, chestAt, dug);

        long[] start = {level.getGameTime()};
        BlockPos[] lastPos = {android.blockPosition()};
        int[] still = {0};
        int[] trips = {0};
        int[] leftNow = {1};
        boolean[] wasUnloading = {false};
        helper.onEachTick(() -> {
            long t = level.getGameTime() - start[0];
            if (t == 5) {
                // a gear nearly full: it goes out to hand in after a few hundred blocks, again and again
                for (int slot = 4; slot < 4 + cargo; slot++) {
                    android.gear().setItem(slot, new ItemStack(Items.STICK, 1));
                }
            }
            // the bench has no service post: its charge is kept full (the work is measured, not the charging)
            if (com.projectrebirth.bodies.power.BodyPower.enabled()) {
                android.setCharge(com.projectrebirth.bodies.power.BodyPower.capacity(android));
            }
            // the sticks come back at the chest while there is work left: they keep the gear nearly full
            for (int slot = 4; slot < 4 + cargo; slot++) {
                if (android.gear().getItem(slot).isEmpty() && t > 5 && leftNow[0] > 0 && android.blockPosition().distSqr(chestAt) < 16) {
                    android.gear().setItem(slot, new ItemStack(Items.STICK, 1));
                }
            }
            boolean unloading = android.workDebug().contains("unloading=true");
            if (unloading && !wasUnloading[0]) {
                trips[0]++;
            }
            wasUnloading[0] = unloading;
            if (t % 200 == 0) {
                leftNow[0] = left(level, corner, depth).size();
                // the chest stands for a storage: what is handed in is taken away (the spare pickaxes stay)
                if (level.getBlockEntity(chestAt) instanceof Container chest) {
                    for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                        if (!chest.getItem(slot).is(Items.DIAMOND_PICKAXE)) {
                            chest.setItem(slot, ItemStack.EMPTY);
                        }
                    }
                }
                if (android.blockPosition().equals(lastPos[0])) {
                    still[0] += 200;
                } else {
                    still[0] = 0;
                    lastPos[0] = android.blockPosition();
                }
            }
            if (t % 1000 == 0 || still[0] >= 2000 && t % 100 == 0 && still[0] < 4000) {
                ProjectRebirth.LOGGER.info("[quarry bench] t={} left={} still={} trips={} {}", t, left(level, corner, depth).size(), still[0], trips[0],
                        android.workDebug());
            }
            boolean stuck = still[0] >= 12000;
            if (stuck) {
                ProjectRebirth.LOGGER.info("[quarry bench] STUCK at t={} {}", t, android.workDebug());
            }
            if (t > 0 && t % 20 == 0 && android.workReported(ConsoleAlarm.WORK_DONE) || !android.isAlive() || stuck) {
                List<BlockPos> left = left(level, corner, depth);
                for (BlockPos pos : left) {
                    ProjectRebirth.LOGGER.info("[quarry bench] left {} (layer {}) {}", pos.subtract(corner), corner.getY() - pos.getY(), level.getBlockState(pos));
                }
                ProjectRebirth.LOGGER.info("[quarry bench] done at t={} alive={} left={} trips={} pickaxe wear={}", t, android.isAlive(), left.size(),
                        trips[0], android.gear().getItem(0).getDamageValue());
                restore.run();
                WorkSites.get(level.getServer()).set(android.getUUID(), null);
                android.discard();
                if (left.isEmpty() && !stuck) {
                    helper.succeed();
                } else {
                    helper.fail((stuck ? "Stuck; " : "") + left.size() + " blocks left in the quarry");
                }
            }
        });
    }

    /** Hills about `height` over the floor: grass, three of dirt, stone with andesite, gravel and ores; a cave, a spring, lava. */
    private static void ground(ServerLevel level, BlockPos o, int height) {
        int low = height - 23;
        for (int x = 0; x < MASS; x++) {
            for (int z = 0; z < MASS; z++) {
                int top = height + (int) Math.round(2.0 * Math.sin(x / 5.0) * Math.cos(z / 7.0));
                for (int y = 2; y <= top; y++) {
                    BlockState state;
                    if (y == top) {
                        state = Blocks.GRASS_BLOCK.defaultBlockState();
                    } else if (y > top - 4) {
                        state = Blocks.DIRT.defaultBlockState();
                    } else if ((x * 31 + y * 17 + z * 7) % 23 == 0) {
                        state = Blocks.IRON_ORE.defaultBlockState();
                    } else if (y >= 14 && y <= 17 && x >= 14 && x <= 20 && z >= 10 && z <= 16) {
                        state = Blocks.GRAVEL.defaultBlockState();
                    } else if ((x / 4 + y / 3 + z / 5) % 5 == 0) {
                        state = Blocks.ANDESITE.defaultBlockState();
                    } else {
                        state = Blocks.STONE.defaultBlockState();
                    }
                    level.setBlock(o.offset(4 + x, y, 4 + z), state, 2);
                }
            }
        }
        // a cave through the east wall of the quarry, a spring and a lava pocket in the lower layers
        BlockPos cave = o.offset(4 + 23, 11, 4 + 18);
        for (BlockPos pos : BlockPos.betweenClosed(cave.offset(-4, -3, -4), cave.offset(4, 3, 4))) {
            if (pos.distSqr(cave) <= 16) {
                level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
            }
        }
        level.setBlock(o.offset(4 + 16, 17, 4 + 10), Blocks.WATER.defaultBlockState(), 3);
        level.setBlock(o.offset(4 + 11, 8, 4 + 11), Blocks.LAVA.defaultBlockState(), 3);
        if (low > 0) {
            // a second cave higher up, through the north wall
            BlockPos upper = o.offset(4 + 14, 11 + low, 4 + 8);
            for (BlockPos pos : BlockPos.betweenClosed(upper.offset(-3, -2, -3), upper.offset(3, 2, 3))) {
                if (pos.distSqr(upper) <= 9) {
                    level.setBlock(pos, Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
    }

    /** The stair of a quarry with that corner (as AndroidWork#isStep: one block a layer along the wall). */
    private static boolean isStep(BlockPos corner, BlockPos pos) {
        int x = pos.getX() - corner.getX(), z = pos.getZ() - corner.getZ();
        int index;
        if (z == 0) {
            index = x;
        } else if (x == SIZE - 1) {
            index = SIZE - 1 + z;
        } else if (z == SIZE - 1) {
            index = 2 * (SIZE - 1) + (SIZE - 1 - x);
        } else if (x == 0) {
            index = 3 * (SIZE - 1) + (SIZE - 1 - z);
        } else {
            return false;
        }
        return index == Math.floorMod(corner.getY() - pos.getY(), 4 * SIZE - 4);
    }

    /** The blocks of the quarry that are not its stair, a torch, air or a fluid. */
    private static List<BlockPos> left(ServerLevel level, BlockPos corner, int depth) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos pos : BlockPos.betweenClosed(corner.offset(0, depth - corner.getY(), 0), corner.offset(SIZE - 1, 0, SIZE - 1))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || state.is(Blocks.TORCH) || state.is(Blocks.WALL_TORCH) || !state.getFluidState().isEmpty() || isStep(corner, pos)) {
                continue;
            }
            out.add(pos.immutable());
        }
        return out;
    }
}
