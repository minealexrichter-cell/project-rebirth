package com.projectrebirth.gametest;

import java.util.UUID;

import com.projectrebirth.bodies.BodyClass;
import com.projectrebirth.bodies.BodyItems;
import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.garrison.AiCoreItem;
import com.projectrebirth.garrison.AndroidEntity;
import com.projectrebirth.garrison.Androids;
import com.projectrebirth.garrison.ConsoleAlarm;
import com.projectrebirth.garrison.GarrisonRegistry;
import com.projectrebirth.garrison.MachineTask;
import com.projectrebirth.multiblock.MultiblockControllerBlockEntity;
import com.projectrebirth.multiblock.MultiblockRegistry;
import com.projectrebirth.multiblock.MultiblockTracker;
import com.projectrebirth.shelter.ShelterRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SweetBerryBushBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The work android (1.7.0, block F): the miner takes its area layer by layer and leaves a stair, keeps only ores when told,
 * plugs water, leaves containers and shelter blocks, fetches a pickaxe from its chest or reports it has none; the lumberjack fells
 * a whole tree, plants a sapling and leaves the logs of a building; the farmer takes only what is ripe and replants; all hand in
 * at the chest; attacked, a worker does not fight; the order and its state are saved.
 */
@GameTestHolder(PlanTests.GARRISON)
@PrefixGameTestTemplate(false)
public class AndroidWorkGameTests {
    private static final String TEMPLATE = "floor_9x9";

    private static ServerPlayer player(GameTestHelper helper) {
        UUID id = UUID.randomUUID();
        ServerPlayer player = net.neoforged.neoforge.common.util.FakePlayerFactory.get(helper.getLevel(),
                new com.mojang.authlib.GameProfile(id, "work_test_" + id.toString().substring(0, 6)));
        player.setGameMode(GameType.SURVIVAL);
        player.getInventory().clearContent();
        player.setShiftKeyDown(false);
        return player;
    }

    /** A premium work android of the owner (the fastest worker), standing at that place. */
    private static AndroidEntity worker(GameTestHelper helper, BlockPos at) {
        ServerPlayer owner = player(helper);
        ItemStack core = new ItemStack(GarrisonRegistry.AI_CORE.get());
        AiCoreItem.bind(core, owner);
        ItemStack stack = new ItemStack(BodyItems.item(BodyClass.PREMIUM_SYNTHETIC));
        stack.set(GarrisonRegistry.ANDROID_PARTS.get(), new GarrisonRegistry.AndroidParts(core, new ItemStack(GarrisonRegistry.WORK_MODULE.get())));
        AndroidEntity android = Androids.place(helper.getLevel(), owner, stack, BodyClass.PREMIUM_SYNTHETIC, helper.absolutePos(at), 0.0f);
        helper.assertTrue(android != null && android.isWorker(), "A work android stands");
        return android;
    }

    private static void order(GameTestHelper helper, AndroidEntity android, String work, BlockPos from, BlockPos to, BlockPos chest) {
        android.machineCore().setTask(MachineTask.work(work, helper.absolutePos(from), helper.absolutePos(to), helper.absolutePos(chest)));
    }

    private static Container chest(GameTestHelper helper, BlockPos at) {
        helper.setBlock(at, Blocks.CHEST);
        return (Container) helper.getBlockEntity(at);
    }

    private static int count(Container container, Item item) {
        int total = 0;
        for (int i = 0; i < container.getContainerSize(); i++) {
            if (container.getItem(i).is(item)) {
                total += container.getItem(i).getCount();
            }
        }
        return total;
    }

    private static void loadMiner(AndroidEntity android) {
        android.gear().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        for (int slot = 1; slot < 36; slot++) {
            android.gear().setItem(slot, new ItemStack(Items.RAW_IRON));
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void aMinerThatStartsFullHandsInBeforeMining(GameTestHelper helper) {
        BlockPos supplies = new BlockPos(1, 2, 4);
        BlockPos ore = new BlockPos(7, 2, 4);
        Container chest = chest(helper, supplies);
        helper.setBlock(ore, Blocks.IRON_ORE);
        AndroidEntity android = worker(helper, new BlockPos(4, 2, 4));
        loadMiner(android);
        order(helper, android, "mine", ore, ore, supplies);

        helper.succeedWhen(() -> {
            helper.assertTrue(count(chest, Items.RAW_IRON) == 35, "The miner handed in all its starting cargo");
            helper.assertBlockPresent(Blocks.IRON_ORE, ore);
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 600)
    public static void aMinerWithNoCargoSpaceWaitsAndRetriesAFullChest(GameTestHelper helper) {
        BlockPos supplies = new BlockPos(1, 2, 4);
        BlockPos ore = new BlockPos(7, 2, 4);
        Container chest = chest(helper, supplies);
        for (int slot = 0; slot < chest.getContainerSize(); slot++) {
            chest.setItem(slot, new ItemStack(Items.STICK, 64));
        }
        helper.setBlock(ore, Blocks.IRON_ORE);
        AndroidEntity android = worker(helper, new BlockPos(3, 2, 4));
        loadMiner(android);
        order(helper, android, "mine", ore, ore, supplies);

        helper.runAfterDelay(100, () -> {
            helper.assertTrue(android.workReported(ConsoleAlarm.CHEST_FULL), "The miner reports the full chest");
            helper.assertTrue(count(android.gear(), Items.RAW_IRON) == 35, "It keeps its cargo while waiting");
            helper.assertBlockPresent(Blocks.IRON_ORE, ore);
            chest.setItem(0, ItemStack.EMPTY);
        });
        helper.succeedWhen(() -> helper.assertTrue(count(chest, Items.RAW_IRON) == 35, "The miner retries once space is available"));
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 1000)
    public static void theMinerFetchesFillerAndSealsBothLiquidsBeforeOpeningTheWall(GameTestHelper helper) {
        BlockPos ore = new BlockPos(4, 2, 4);
        BlockPos water = ore.north();
        BlockPos lava = ore.south();
        helper.setBlock(ore, Blocks.IRON_ORE);
        for (BlockPos source : new BlockPos[] {water, lava}) {
            helper.setBlock(source.below(), Blocks.BEDROCK);
            helper.setBlock(source.east(), Blocks.BEDROCK);
            helper.setBlock(source.west(), Blocks.BEDROCK);
        }
        helper.setBlock(water.north(), Blocks.BEDROCK);
        helper.setBlock(lava.south(), Blocks.BEDROCK);
        helper.setBlock(water, Blocks.WATER);
        helper.setBlock(lava, Blocks.LAVA);
        BlockPos supplies = new BlockPos(1, 2, 4);
        Container chest = chest(helper, supplies);
        AndroidEntity android = worker(helper, new BlockPos(2, 2, 4));
        android.gear().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        order(helper, android, "mine_ore", ore, ore, supplies);

        helper.runAfterDelay(40, () -> {
            helper.assertBlockPresent(Blocks.IRON_ORE, ore);
            helper.assertBlockPresent(Blocks.WATER, water);
            helper.assertBlockPresent(Blocks.LAVA, lava);
            chest.setItem(0, new ItemStack(Items.COBBLESTONE, 4));
        });
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.COBBLESTONE, water);
            helper.assertBlockPresent(Blocks.COBBLESTONE, lava);
            helper.assertBlockPresent(Blocks.AIR, ore);
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 360)
    public static void theMinerLeavesAnIncompleteMultiblockAndKeepsWorking(GameTestHelper helper) {
        BlockPos controller = new BlockPos(4, 2, 5);
        BlockPos member = new BlockPos(3, 2, 3);
        BlockPos ore = new BlockPos(2, 2, 3);
        helper.setBlock(controller, MultiblockRegistry.CONTROLLER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        helper.setBlock(member, Blocks.IRON_BLOCK);
        helper.setBlock(ore, Blocks.IRON_ORE);
        MultiblockControllerBlockEntity entity = (MultiblockControllerBlockEntity) helper.getBlockEntity(controller);
        entity.setSchema(ProjectRebirth.id("test_frame"));
        helper.assertTrue(MultiblockTracker.contains(helper.getLevel(), helper.absolutePos(member)), "The build is protected before it is complete");

        BlockPos supplies = new BlockPos(1, 2, 2);
        chest(helper, supplies);
        AndroidEntity android = worker(helper, new BlockPos(2, 2, 2));
        android.gear().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        order(helper, android, "mine", ore, member, supplies);

        helper.runAfterDelay(220, () -> {
            helper.assertBlockPresent(Blocks.IRON_BLOCK, member);
            helper.assertBlockPresent(Blocks.AIR, ore);
            helper.succeed();
        });
    }

    private static void corridor(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 1, 3), new BlockPos(8, 4, 5))) {
            if (pos.getZ() != 4 || pos.getX() == 0 || pos.getX() == 8) {
                helper.setBlock(pos, Blocks.BEDROCK);
            } else if (pos.getY() == 1 && pos.getX() != 4 && pos.getX() != 5) {
                helper.setBlock(pos, Blocks.STONE);
            } else {
                helper.setBlock(pos, Blocks.AIR);
            }
        }
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 240)
    public static void theWorkerEscapesASealedPitAndGetsItsTool(GameTestHelper helper) {
        BlockPos pit = new BlockPos(3, 3, 4);
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(1, 6, 3), new BlockPos(8, 6, 5))) {
            helper.setBlock(pos, Blocks.BEDROCK);
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(2, 2, 3), new BlockPos(4, 6, 5))) {
            if (pos.getY() == 2 || pos.getX() != pit.getX() || pos.getZ() != pit.getZ()) {
                helper.setBlock(pos, Blocks.BEDROCK);
            } else {
                helper.setBlock(pos, Blocks.AIR);
            }
        }
        BlockPos supplies = new BlockPos(7, 7, 4);
        Container chest = chest(helper, supplies);
        chest.setItem(0, new ItemStack(Items.IRON_HOE));
        AndroidEntity android = worker(helper, pit);
        order(helper, android, "farm", new BlockPos(6, 7, 4), new BlockPos(6, 7, 4), supplies);

        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.BEDROCK, pit.east());
            helper.assertTrue(android.gear().getItem(0).is(Items.IRON_HOE), "The escaped worker continued to the chest");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 450)
    public static void theFarmerWillNotCutAPathThroughAMultiblock(GameTestHelper helper) {
        corridor(helper);
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(0, 0, 3), new BlockPos(8, 0, 5))) {
            helper.setBlock(pos, Blocks.BEDROCK);
            helper.setBlock(pos.above(4), Blocks.BEDROCK);
        }
        BlockPos controller = new BlockPos(4, 2, 5);
        BlockPos wall = new BlockPos(3, 2, 4);
        helper.setBlock(controller, MultiblockRegistry.CONTROLLER.get().defaultBlockState().setValue(HorizontalDirectionalBlock.FACING, Direction.SOUTH));
        ((MultiblockControllerBlockEntity) helper.getBlockEntity(controller)).setSchema(ProjectRebirth.id("test_frame"));
        helper.setBlock(wall, Blocks.IRON_BLOCK);
        helper.setBlock(wall.above(), Blocks.IRON_BLOCK);
        helper.setBlock(wall.above(2), Blocks.BEDROCK);
        BlockPos supplies = new BlockPos(7, 2, 4);
        Container chest = chest(helper, supplies);
        chest.setItem(0, new ItemStack(Items.IRON_HOE));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 4));
        android.gear().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        android.gear().setItem(1, new ItemStack(Items.COBBLESTONE, 2));
        BlockPos crop = new BlockPos(2, 2, 4);
        helper.setBlock(crop.below(), Blocks.FARMLAND);
        helper.setBlock(crop, Blocks.WHEAT.defaultBlockState().setValue(CropBlock.AGE, 7));
        order(helper, android, "farm", crop, crop, supplies);

        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.IRON_BLOCK, wall);
            helper.assertBlockPresent(Blocks.IRON_BLOCK, wall.above());
            helper.assertFalse(android.gear().getItem(0).is(Items.IRON_HOE), "The worker could not reach supplies through the protected wall");
            helper.assertTrue(count(android.gear(), Items.WHEAT) > 0, "The worker left the blocked chest and harvested nearby wheat");
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 700)
    public static void theFarmerClearsAPathAndBridgesAGapToItsSupplies(GameTestHelper helper) {
        corridor(helper);
        BlockPos obstacle = new BlockPos(3, 2, 4);
        helper.setBlock(new BlockPos(4, 0, 4), Blocks.AIR);
        helper.setBlock(new BlockPos(5, 0, 4), Blocks.AIR);
        helper.setBlock(obstacle, Blocks.DIRT);
        helper.setBlock(obstacle.above(), Blocks.DIRT);
        helper.setBlock(obstacle.above(2), Blocks.BEDROCK);
        BlockPos supplies = new BlockPos(7, 2, 4);
        Container chest = chest(helper, supplies);
        chest.setItem(0, new ItemStack(Items.IRON_HOE));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 4));
        android.gear().setItem(1, new ItemStack(Items.COBBLESTONE, 2));
        order(helper, android, "farm", new BlockPos(6, 2, 4), new BlockPos(6, 2, 4), supplies);

        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, obstacle);
            helper.assertBlockPresent(Blocks.BEDROCK, obstacle.above(2));
            helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(4, 1, 4));
            helper.assertBlockPresent(Blocks.COBBLESTONE, new BlockPos(5, 1, 4));
            helper.assertTrue(android.gear().getItem(0).is(Items.IRON_HOE), "The worker reached the supply chest");
            helper.assertTrue(count(android.gear(), Items.COBBLESTONE) == 0, "The bridge used blocks from its gear");
        });
    }

    /** Stone from (2, 2, 2) to (5, 3, 5) with an iron ore, a barrel and a shelter hatch in it. */
    private static void quarry(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(2, 2, 2), new BlockPos(5, 3, 5))) {
            helper.setBlock(pos, Blocks.STONE);
        }
        helper.setBlock(new BlockPos(4, 3, 4), Blocks.IRON_ORE);
        helper.setBlock(new BlockPos(5, 3, 3), Blocks.BARREL);
        helper.setBlock(new BlockPos(5, 2, 3), ShelterRegistry.SEALED_HATCH.get());
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 1600)
    public static void theMinerTakesItsAreaLayerByLayerAndLeavesAStair(GameTestHelper helper) {
        quarry(helper);
        Container chest = chest(helper, new BlockPos(7, 2, 7));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 1));
        android.gear().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        order(helper, android, "mine", new BlockPos(2, 2, 2), new BlockPos(5, 3, 5), new BlockPos(7, 2, 7));
        // the stair of a 4 by 4 mine: the first cell of the wall on the top layer, the second one a layer lower
        helper.assertTrue(android.isMineStep(helper.absolutePos(new BlockPos(2, 3, 2))) && android.isMineStep(helper.absolutePos(new BlockPos(3, 2, 2)))
                && !android.isMineStep(helper.absolutePos(new BlockPos(3, 3, 2))) && !android.isMineStep(helper.absolutePos(new BlockPos(3, 3, 3))),
                "A spiral stair along the wall");
        helper.succeedWhen(() -> {
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(2, 2, 2), new BlockPos(5, 3, 5))) {
                BlockState state = helper.getBlockState(pos);
                boolean step = pos.equals(new BlockPos(2, 3, 2)) || pos.equals(new BlockPos(3, 2, 2));
                boolean kept = pos.equals(new BlockPos(5, 3, 3)) || pos.equals(new BlockPos(5, 2, 3));
                helper.assertTrue(step || kept ? !state.isAir() : state.isAir(), "Mined, but the stair, the barrel and the hatch stay: " + pos + " " + state);
            }
            helper.assertBlockPresent(Blocks.BARREL, new BlockPos(5, 3, 3));
            helper.assertBlockPresent(ShelterRegistry.SEALED_HATCH.get(), new BlockPos(5, 2, 3));
            helper.assertTrue(count(chest, Items.RAW_IRON) >= 1 && count(chest, Items.COBBLESTONE) > 0,
                    "The ore and the stone are in the chest: " + count(chest, Items.RAW_IRON) + " / " + count(chest, Items.COBBLESTONE));
            helper.assertTrue(android.workReported(ConsoleAlarm.WORK_DONE), "It reports the area done");
            helper.assertTrue(android.gear().getItem(0).is(Items.DIAMOND_PICKAXE) && android.gear().getItem(0).getDamageValue() > 0, "Its pickaxe wears");
            android.discard();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 1600)
    public static void oresOnlyMinesEverythingButKeepsOnlyOres(GameTestHelper helper) {
        quarry(helper);
        Container chest = chest(helper, new BlockPos(7, 2, 7));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 1));
        android.gear().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        order(helper, android, "mine_ore", new BlockPos(2, 2, 2), new BlockPos(5, 3, 5), new BlockPos(7, 2, 7));
        helper.succeedWhen(() -> {
            helper.assertTrue(helper.getBlockState(new BlockPos(4, 3, 4)).isAir() && helper.getBlockState(new BlockPos(3, 3, 3)).isAir(),
                    "The whole area is mined");
            helper.assertTrue(count(chest, Items.RAW_IRON) >= 1, "The ore is in the chest");
            // 1.9: only a few fillers stay in its gear (to plug water and lava with), none are handed in
            int kept = count(android.gear(), Items.COBBLESTONE);
            helper.assertTrue(count(chest, Items.COBBLESTONE) == 0 && kept <= com.projectrebirth.config.RebirthConfig.WORK_KEEP_SEEDS.get(),
                    "No stone handed in, at most a few fillers kept: " + kept);
            android.discard();
        });
    }

    private static Boolean recoveryWas;

    /** The pillar test runs without the last-resort escape (it would carry the android out of the pit instead). */
    @net.minecraft.gametest.framework.BeforeBatch(batch = "work_pillar")
    public static void noEscape(net.minecraft.server.level.ServerLevel level) {
        recoveryWas = com.projectrebirth.config.RebirthConfig.WORK_RECOVERY.get();
        com.projectrebirth.config.RebirthConfig.WORK_RECOVERY.set(false);
    }

    @net.minecraft.gametest.framework.AfterBatch(batch = "work_pillar")
    public static void escapeAgain(net.minecraft.server.level.ServerLevel level) {
        if (recoveryWas != null) {
            com.projectrebirth.config.RebirthConfig.WORK_RECOVERY.set(recoveryWas);
            recoveryWas = null;
        }
    }

    /**
     * 1.9 (owner: a miner fell into a cave and stood there): at the bottom of a pit with sheer walls, its ore high in the wall,
     * it builds a pillar of the cobblestone in its gear under itself and mines the ore from its top.
     */
    @GameTest(template = TEMPLATE, timeoutTicks = 600, batch = "work_pillar")
    public static void aMinerInAPitBuildsAPillarUpToItsOre(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(2, 2, 2), new BlockPos(6, 8, 6))) {
            boolean inside = pos.getX() > 2 && pos.getX() < 6 && pos.getZ() > 2 && pos.getZ() < 6;
            helper.setBlock(pos, inside ? Blocks.AIR : Blocks.BEDROCK);
        }
        BlockPos ore = new BlockPos(2, 8, 4);
        helper.setBlock(ore, Blocks.IRON_ORE);
        chest(helper, new BlockPos(5, 2, 5));
        AndroidEntity android = worker(helper, new BlockPos(4, 2, 4));
        android.gear().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        android.gear().setItem(1, new ItemStack(Items.COBBLESTONE, 8));
        order(helper, android, "mine", ore, ore, new BlockPos(5, 2, 5));
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, ore);
            helper.assertTrue(count(android.gear(), Items.COBBLESTONE) < 8, "It built with its cobblestone");
            boolean pillar = false;
            for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(3, 2, 3), new BlockPos(5, 4, 5))) {
                pillar |= helper.getBlockState(pos).is(Blocks.COBBLESTONE);
            }
            helper.assertTrue(pillar, "A pillar of cobblestone stands in the pit");
            android.discard();
        });
    }

    /** 1.9 (owner): a miner standing on the block it breaks, over a drop deeper than it takes, steps off it first. */
    @GameTest(template = TEMPLATE, timeoutTicks = 400)
    public static void aMinerStepsOffABlockOverADropBeforeBreakingIt(GameTestHelper helper) {
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(2, 6, 2), new BlockPos(6, 6, 6))) {
            helper.setBlock(pos, Blocks.STONE);
        }
        BlockPos block = new BlockPos(4, 6, 4);
        chest(helper, new BlockPos(2, 7, 2));
        AndroidEntity android = worker(helper, new BlockPos(4, 7, 4));
        android.gear().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        order(helper, android, "mine", block, block, new BlockPos(2, 7, 2));
        double floor = helper.absolutePos(new BlockPos(0, 7, 0)).getY() - 0.1;
        helper.onEachTick(() -> helper.assertTrue(android.getY() >= floor, "It never falls through: y " + android.getY() + " at tick "
                + helper.getTick() + ", block " + helper.getBlockState(block) + ", at " + helper.relativePos(android.blockPosition()) + " " + android.workDebug()));
        helper.succeedWhen(() -> {
            helper.assertBlockPresent(Blocks.AIR, block);
            helper.assertTrue(android.onGround() && android.getY() >= floor, "It stands on the platform");
            android.discard();
        });
    }

    /** 1.9 (owner): a worker's tool wears slower than a player's ([garrison.work] toolWear, a third by default). */
    @GameTest(template = TEMPLATE, timeoutTicks = 600)
    public static void aWorkersPickaxeWearsSlowerThanAPlayers(GameTestHelper helper) {
        int blocks = 6;
        for (int x = 2; x < 2 + blocks; x++) {
            helper.setBlock(new BlockPos(x, 2, 4), Blocks.STONE);
        }
        chest(helper, new BlockPos(1, 2, 6));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 2));
        android.gear().setItem(0, new ItemStack(Items.IRON_PICKAXE));
        order(helper, android, "mine", new BlockPos(2, 2, 4), new BlockPos(1 + blocks, 2, 4), new BlockPos(1, 2, 6));
        double share = com.projectrebirth.config.RebirthConfig.WORK_TOOL_WEAR.get();
        helper.succeedWhen(() -> {
            for (int x = 2; x < 2 + blocks; x++) {
                helper.assertBlockPresent(Blocks.AIR, new BlockPos(x, 2, 4));
            }
            int worn = android.gear().getItem(0).getDamageValue();
            helper.assertTrue(worn <= Math.ceil(blocks * share) && worn < blocks,
                    "Six blocks wear the pickaxe by " + worn + ", a player's would be " + blocks + " (share " + share + ")");
            android.discard();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 600)
    public static void theMinerPlugsWaterWithStoneFromItsGear(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 0, 3), Blocks.STONE);
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.WATER);
        chest(helper, new BlockPos(7, 2, 7));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 3));
        android.gear().setItem(0, new ItemStack(Items.DIAMOND_PICKAXE));
        android.gear().setItem(3, new ItemStack(Items.COBBLESTONE, 4));
        order(helper, android, "mine", new BlockPos(3, 1, 3), new BlockPos(3, 1, 3), new BlockPos(7, 2, 7));
        helper.succeedWhen(() -> {
            // 1.8.0: the water filled with its cobblestone, then dug out with the rest of the area: dry
            helper.assertTrue(helper.getLevel().getFluidState(helper.absolutePos(new BlockPos(3, 1, 3))).isEmpty()
                    && !helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(3, 1, 3))).is(Blocks.WATER), "The water is gone");
            helper.assertTrue(android.workReported(ConsoleAlarm.WORK_DONE), "The area is done");
            android.discard();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 600)
    public static void aMinerWithoutAPickaxeTakesOneFromTheChest(GameTestHelper helper) {
        quarry(helper);
        Container chest = chest(helper, new BlockPos(1, 2, 7));
        chest.setItem(4, new ItemStack(Items.IRON_PICKAXE));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 5));
        order(helper, android, "mine", new BlockPos(2, 2, 2), new BlockPos(5, 3, 5), new BlockPos(1, 2, 7));
        helper.succeedWhen(() -> {
            helper.assertTrue(android.gear().getItem(0).is(Items.IRON_PICKAXE) && count(chest, Items.IRON_PICKAXE) == 0, "It took the pickaxe");
            helper.assertFalse(android.workReported(ConsoleAlarm.NO_TOOL), "And has a tool");
            android.discard();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 600)
    public static void aMinerWithNoPickaxeAnywhereReportsIt(GameTestHelper helper) {
        quarry(helper);
        chest(helper, new BlockPos(1, 2, 7));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 5));
        order(helper, android, "mine", new BlockPos(2, 2, 2), new BlockPos(5, 3, 5), new BlockPos(1, 2, 7));
        helper.succeedWhen(() -> {
            helper.assertTrue(android.workReported(ConsoleAlarm.NO_TOOL), "No tool is reported");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(4, 3, 3));
            android.discard();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 1600)
    public static void theLumberjackFellsATreeAndPlantsASaplingButLeavesABuilding(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, 3), Blocks.DIRT);
        for (int y = 2; y <= 5; y++) {
            helper.setBlock(new BlockPos(3, y, 3), Blocks.OAK_LOG);
        }
        for (BlockPos pos : BlockPos.betweenClosed(new BlockPos(2, 4, 2), new BlockPos(4, 6, 4))) {
            if (helper.getBlockState(pos).isAir()) {
                helper.setBlock(pos, Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.DISTANCE, 1));
            }
        }
        // a building: logs with leaves set by hand (persistent)
        helper.setBlock(new BlockPos(7, 2, 5), Blocks.OAK_LOG);
        helper.setBlock(new BlockPos(7, 3, 5), Blocks.OAK_LOG);
        helper.setBlock(new BlockPos(7, 4, 5), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        Container chest = chest(helper, new BlockPos(7, 2, 1));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 1));
        android.gear().setItem(0, new ItemStack(Items.IRON_AXE));
        android.gear().setItem(5, new ItemStack(Items.OAK_SAPLING));
        order(helper, android, "lumber", new BlockPos(1, 2, 1), new BlockPos(7, 2, 7), new BlockPos(7, 2, 1));
        helper.succeedWhen(() -> {
            for (int y = 2; y <= 5; y++) {
                helper.assertFalse(helper.getBlockState(new BlockPos(3, y, 3)).is(Blocks.OAK_LOG), "The trunk is felled");
            }
            helper.assertBlockPresent(Blocks.OAK_SAPLING, new BlockPos(3, 2, 3));
            helper.assertTrue(helper.getBlockState(new BlockPos(3, 6, 3)).isAir(), "Its leaves are cut");
            helper.assertBlockPresent(Blocks.OAK_LOG, new BlockPos(7, 2, 5));
            helper.assertBlockPresent(Blocks.OAK_LOG, new BlockPos(7, 3, 5));
            helper.assertTrue(count(chest, Items.OAK_LOG) == 4, "The four logs are in the chest: " + count(chest, Items.OAK_LOG));
            android.discard();
        });
    }

    @GameTest(template = TEMPLATE, timeoutTicks = 1200)
    public static void theFarmerTakesOnlyWhatIsRipeAndReplants(GameTestHelper helper) {
        for (int x = 2; x <= 4; x++) {
            helper.setBlock(new BlockPos(x, 1, 2), Blocks.FARMLAND);
        }
        helper.setBlock(new BlockPos(2, 2, 2), ((CropBlock) Blocks.WHEAT).getStateForAge(7));
        helper.setBlock(new BlockPos(3, 2, 2), ((CropBlock) Blocks.WHEAT).getStateForAge(3));
        helper.setBlock(new BlockPos(4, 2, 2), ((CropBlock) Blocks.CARROTS).getStateForAge(7));
        helper.setBlock(new BlockPos(6, 1, 2), Blocks.GRASS_BLOCK);
        helper.setBlock(new BlockPos(6, 2, 2), Blocks.SWEET_BERRY_BUSH.defaultBlockState().setValue(SweetBerryBushBlock.AGE, 3));
        // a pumpkin set by hand, not grown from a stem
        helper.setBlock(new BlockPos(6, 2, 6), Blocks.PUMPKIN);
        Container chest = chest(helper, new BlockPos(7, 2, 7));
        AndroidEntity android = worker(helper, new BlockPos(1, 2, 4));
        order(helper, android, "farm", new BlockPos(1, 2, 1), new BlockPos(7, 2, 7), new BlockPos(7, 2, 7));
        helper.succeedWhen(() -> {
            BlockState wheat = helper.getBlockState(new BlockPos(2, 2, 2));
            helper.assertTrue(wheat.is(Blocks.WHEAT) && wheat.getValue(CropBlock.AGE) == 0, "Ripe wheat harvested and replanted: " + wheat);
            BlockState young = helper.getBlockState(new BlockPos(3, 2, 2));
            helper.assertTrue(young.is(Blocks.WHEAT) && young.getValue(CropBlock.AGE) >= 3, "Young wheat left");
            BlockState carrots = helper.getBlockState(new BlockPos(4, 2, 2));
            helper.assertTrue(carrots.is(Blocks.CARROTS) && carrots.getValue(CropBlock.AGE) == 0, "Carrots harvested and replanted");
            helper.assertTrue(helper.getBlockState(new BlockPos(6, 2, 2)).getValue(SweetBerryBushBlock.AGE) == 1, "Berries picked");
            helper.assertBlockPresent(Blocks.PUMPKIN, new BlockPos(6, 2, 6));
            for (int x = 2; x <= 4; x++) {
                helper.assertBlockPresent(Blocks.FARMLAND, new BlockPos(x, 1, 2));
            }
            helper.assertTrue(count(chest, Items.WHEAT) == 1 && count(chest, Items.SWEET_BERRIES) > 0,
                    "The harvest is in the chest: " + count(chest, Items.WHEAT) + " / " + count(chest, Items.SWEET_BERRIES));
            android.discard();
        });
    }

    @GameTest(template = TEMPLATE)
    public static void anAttackedWorkerDoesNotFightAndItsOrderIsSaved(GameTestHelper helper) {
        AndroidEntity android = worker(helper, new BlockPos(2, 2, 2));
        android.gear().setItem(0, new ItemStack(Items.IRON_SWORD));
        chest(helper, new BlockPos(7, 2, 7));
        order(helper, android, "lumber", new BlockPos(1, 2, 1), new BlockPos(7, 2, 7), new BlockPos(7, 2, 7));
        Zombie zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(4, 2, 2));
        android.hurt(helper.getLevel().damageSources().mobAttack(zombie), 2.0f);
        helper.assertTrue(android.getTarget() == null && android.machineCore().fighting(), "It does not fight back; the console hears of the fight");
        helper.assertTrue(android.getName().getString().contains("Work") || android.getName().getString().contains("рабоч"),
                "Named a work android: " + android.getName().getString());

        CompoundTag tag = new CompoundTag();
        android.saveWithoutId(tag);
        AndroidEntity again = Androids.type(BodyClass.PREMIUM_SYNTHETIC).create(helper.getLevel());
        again.load(tag);
        helper.assertTrue(again.isWorker() && again.machineCore().task().equals(android.machineCore().task())
                        && tag.getCompound("Work").contains("Task"), "The work module and the order are saved");
        again.discard();
        zombie.discard();
        android.discard();
        helper.succeed();
    }
}
