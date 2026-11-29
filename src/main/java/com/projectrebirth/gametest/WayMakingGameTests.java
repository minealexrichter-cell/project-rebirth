package com.projectrebirth.gametest;

import java.util.List;

import com.projectrebirth.hostile.BlockBreaker;
import com.projectrebirth.hostile.HostileRegistry;
import com.projectrebirth.machinemind.MindComputerBlockEntity;
import com.projectrebirth.machinemind.MindRattlerEntity;
import com.projectrebirth.machinemind.MindRegistry;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.9.0, owner's changes of 2026-11-29: mutants break their way to a target (the weak ones only weak blocks, the brute and the
 * behemoth almost all), Rattlers of the machine mind break and put plating to make a way, and a raid of a node takes every
 * fighting kind of its machines.
 */
@GameTestHolder(PlanTests.WASTELAND)
@PrefixGameTestTemplate(false)
public class WayMakingGameTests {
    private static final String WIDE = "floor_24x24";
    private static final String SMALL = "floor_9x9";

    @GameTest(template = SMALL)
    public static void whatBreakersMayBreakIsInTheData(GameTestHelper helper) {
        var level = helper.getLevel();
        Object[][] cases = {
                {Blocks.GLASS, true, true}, {Blocks.GLASS_PANE, true, true}, {Blocks.OAK_DOOR, true, true}, {Blocks.OAK_LEAVES, true, true},
                {Blocks.STONE, false, true}, {Blocks.OAK_PLANKS, false, true}, {Blocks.COBBLESTONE, false, true},
                {Blocks.OBSIDIAN, false, false}, {Blocks.IRON_BLOCK, false, false}, {Blocks.REINFORCED_DEEPSLATE, false, false},
                {Blocks.BEDROCK, false, false}, {MindRegistry.PLATING.get(), false, false}, {MindRegistry.FENCE.get(), false, false},
                {MindRegistry.GATE.get(), false, false}, {com.projectrebirth.shelter.ShelterRegistry.AIRLOCK_DOOR.get(), false, false},
        };
        BlockPos at = new BlockPos(4, 2, 4);
        for (Object[] each : cases) {
            Block block = (Block) each[0];
            helper.setBlock(at, block);
            BlockPos pos = helper.absolutePos(at);
            helper.assertTrue(BlockBreaker.breakable(level, pos, BlockBreaker.Strength.WEAK) == (boolean) each[1],
                    "A weak breaker and " + block + ": " + each[1]);
            helper.assertTrue(BlockBreaker.breakable(level, pos, BlockBreaker.Strength.STRONG) == (boolean) each[2],
                    "A strong breaker and " + block + ": " + each[2]);
            helper.assertFalse(BlockBreaker.breakable(level, pos, BlockBreaker.Strength.NONE), "A creature that does not break: " + block);
        }
        helper.setBlock(at, Blocks.AIR);
        helper.assertTrue(BlockBreaker.strength(HostileRegistry.BRUTE.get()) == BlockBreaker.Strength.STRONG, "The brute is a strong breaker");
        helper.assertTrue(BlockBreaker.strength(HostileRegistry.BEHEMOTH.get()) == BlockBreaker.Strength.STRONG, "The behemoth is a strong breaker");
        helper.assertTrue(BlockBreaker.strength(HostileRegistry.GLOWING_GHOUL.get()) == BlockBreaker.Strength.WEAK, "The ghoul breaks weak blocks");
        helper.assertTrue(BlockBreaker.strength(HostileRegistry.RAT.get()) == BlockBreaker.Strength.NONE, "A rat breaks nothing");
        helper.assertTrue(BlockBreaker.strength(MindRegistry.RATTLER.get()) == BlockBreaker.Strength.STRONG, "The Rattler is a strong breaker");
        helper.succeed();
    }

    private static ServerPlayer prey(GameTestHelper helper, BlockPos at) {
        ServerPlayer player = GuardTurretGameTests.player(helper, GameType.SURVIVAL);
        var pos = helper.absoluteVec(net.minecraft.world.phys.Vec3.atBottomCenterOf(at));
        player.moveTo(pos.x, pos.y, pos.z);
        // not invulnerable: creatures do not take an invulnerable player for a target; resistance keeps it alive
        player.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, 100000, 4, false, false));
        player.setHealth(player.getMaxHealth());
        return player;
    }

    private static boolean opened(GameTestHelper helper, int x, int fromZ, int toZ) {
        for (int z = fromZ; z <= toZ; z++) {
            for (int y = 7; y <= 9; y++) {
                if (helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, y, z))).isAir()) {
                    return true;
                }
            }
        }
        return false;
    }

    /** A closed box 5x5x5 at x 16..20, z 10..14, from the floor up, with the player inside (no way round it). */
    private static ServerPlayer boxed(GameTestHelper helper, Block block) {
        for (int x = 16; x <= 20; x++) {
            for (int y = 7; y <= 11; y++) {
                for (int z = 10; z <= 14; z++) {
                    boolean shell = x == 16 || x == 20 || y == 11 || z == 10 || z == 14;
                    helper.setBlock(new BlockPos(x, y, z), shell ? block : Blocks.AIR);
                }
            }
        }
        return prey(helper, new BlockPos(18, 7, 12));
    }

    /** Whether any wall of the box of {@link #boxed} has a hole (from the floor up to three blocks). */
    private static boolean breached(GameTestHelper helper) {
        return opened(helper, 16, 10, 14) || opened(helper, 20, 10, 14) || openedZ(helper, 10) || openedZ(helper, 14);
    }

    private static boolean openedZ(GameTestHelper helper, int z) {
        for (int x = 16; x <= 20; x++) {
            for (int y = 7; y <= 9; y++) {
                if (helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, y, z))).isAir()) {
                    return true;
                }
            }
        }
        return false;
    }

    @GameTest(template = WIDE, batch = "way_brute", timeoutTicks = 500)
    public static void aBruteBreaksThroughAStoneWall(GameTestHelper helper) {
        ServerPlayer player = boxed(helper, Blocks.COBBLESTONE);
        var brute = helper.spawn(HostileRegistry.BRUTE.get(), new BlockPos(8, 7, 12));
        brute.setTarget(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(breached(helper), "The brute breaks through the stone wall: at " + brute.position()
                    + ", target " + brute.getTarget());
            // a smash of 3 x 3 at once (cobblestone, hardness 2: one blow), not block by block
            helper.assertTrue(holes(helper) >= 6, "Many blocks go at once: " + holes(helper));
            helper.getLevel().getServer().getPlayerList().remove(player);
            brute.discard();
        });
    }

    /** The cells of the walls of the box of {@link #boxed} that are gone. */
    private static int holes(GameTestHelper helper) {
        int holes = 0;
        for (int x = 16; x <= 20; x++) {
            for (int y = 7; y <= 11; y++) {
                for (int z = 10; z <= 14; z++) {
                    boolean shell = x == 16 || x == 20 || y == 11 || z == 10 || z == 14;
                    if (shell && helper.getLevel().getBlockState(helper.absolutePos(new BlockPos(x, y, z))).isAir()) {
                        holes++;
                    }
                }
            }
        }
        return holes;
    }

    @GameTest(template = WIDE, batch = "way_behemoth", timeoutTicks = 500)
    public static void theButcherBringsDownAWallInOneBlow(GameTestHelper helper) {
        ServerPlayer player = boxed(helper, Blocks.DEEPSLATE);
        var butcher = helper.spawn(HostileRegistry.BEHEMOTH.get(), new BlockPos(6, 7, 12));
        butcher.setTarget(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(breached(helper), "The butcher breaks into the deepslate box: at " + butcher.position());
            // the face before its body, as high as the box, at the first and only blow
            helper.assertTrue(holes(helper) >= 12, "The whole wall before it goes at once: " + holes(helper));
            helper.getLevel().getServer().getPlayerList().remove(player);
            butcher.discard();
        });
    }

    @GameTest(template = WIDE, batch = "way_hear_mutant", timeoutTicks = 200)
    public static void aMutantHearsAPlayerBehindAWall(GameTestHelper helper) {
        ServerPlayer player = boxed(helper, Blocks.STONE);
        var ghoul = helper.spawn(HostileRegistry.GLOWING_GHOUL.get(), new BlockPos(9, 7, 12));
        helper.succeedWhen(() -> {
            helper.assertTrue(ghoul.getTarget() == player, "The ghoul goes for the player it hears through the stone: " + ghoul.getTarget());
            helper.getLevel().getServer().getPlayerList().remove(player);
            ghoul.discard();
        });
    }

    @GameTest(template = WIDE, batch = "way_hear_machine", timeoutTicks = 200)
    public static void aMachineHearsAPlayerBehindAWall(GameTestHelper helper) {
        ServerPlayer player = boxed(helper, Blocks.STONE);
        var archer = helper.spawn(MindRegistry.RANGED.get(0).entity().get(), new BlockPos(9, 7, 12));
        helper.succeedWhen(() -> {
            helper.assertTrue(archer.getTarget() == player, "The robot goes for the player it hears through the stone: " + archer.getTarget());
            helper.getLevel().getServer().getPlayerList().remove(player);
            archer.discard();
        });
    }

    @GameTest(template = WIDE, batch = "way_brute_iron", timeoutTicks = 260)
    public static void aBruteLeavesAnIronWall(GameTestHelper helper) {
        ServerPlayer player = boxed(helper, Blocks.IRON_BLOCK);
        var brute = helper.spawn(HostileRegistry.BRUTE.get(), new BlockPos(8, 7, 12));
        brute.setTarget(player);
        helper.runAtTickTime(240, () -> {
            helper.assertFalse(breached(helper), "The iron wall stands");
            helper.getLevel().getServer().getPlayerList().remove(player);
            brute.discard();
            helper.succeed();
        });
    }

    @GameTest(template = WIDE, batch = "way_ghoul", timeoutTicks = 400)
    public static void aGhoulBreaksGlassButNotStone(GameTestHelper helper) {
        // a stone box with a glass window in the wall towards the ghoul
        ServerPlayer player = boxed(helper, Blocks.STONE);
        for (int y = 7; y <= 10; y++) {
            for (int z = 11; z <= 13; z++) {
                helper.setBlock(new BlockPos(16, y, z), Blocks.GLASS);
            }
        }
        var ghoul = helper.spawn(HostileRegistry.GLOWING_GHOUL.get(), new BlockPos(8, 7, 12));
        ghoul.setTarget(player);
        helper.succeedWhen(() -> {
            helper.assertTrue(opened(helper, 16, 11, 13), "The ghoul breaks the glass");
            helper.assertFalse(opened(helper, 20, 10, 14) || opened(helper, 16, 10, 10) || opened(helper, 16, 14, 14), "It leaves the stone");
            helper.getLevel().getServer().getPlayerList().remove(player);
            ghoul.discard();
        });
    }

    @GameTest(template = WIDE, batch = "way_rattler_wall", timeoutTicks = 500)
    public static void aRattlerBreaksIntoAClosedBox(GameTestHelper helper) {
        // a closed stone box 5x5x5 with the player inside: the Rattler cannot see the player and still makes its way in
        for (int x = 16; x <= 20; x++) {
            for (int y = 7; y <= 11; y++) {
                for (int z = 10; z <= 14; z++) {
                    boolean shell = x == 16 || x == 20 || y == 11 || z == 10 || z == 14;
                    helper.setBlock(new BlockPos(x, y, z), shell ? Blocks.STONE : Blocks.AIR);
                }
            }
        }
        ServerPlayer player = prey(helper, new BlockPos(18, 7, 12));
        var rattler = helper.spawn(MindRegistry.RATTLER.get(), new BlockPos(8, 7, 12));
        helper.succeedWhen(() -> {
            helper.assertTrue(breached(helper), "The Rattler breaks into the box");
            helper.getLevel().getServer().getPlayerList().remove(player);
            rattler.discard();
        });
    }

    @GameTest(template = WIDE, batch = "way_rattler_up", timeoutTicks = 900)
    public static void aRattlerBuildsItsWayUpToAPlayer(GameTestHelper helper) {
        // an obsidian platform three blocks high: steps of plating, then a pillar where it cannot dig on
        for (int x = 15; x <= 20; x++) {
            for (int z = 9; z <= 15; z++) {
                for (int y = 7; y <= 9; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.OBSIDIAN);
                }
            }
        }
        ServerPlayer player = prey(helper, new BlockPos(18, 10, 12));
        var rattler = helper.spawn(MindRegistry.RATTLER.get(), new BlockPos(8, 7, 12));
        int floor = helper.absolutePos(new BlockPos(0, 7, 0)).getY();
        helper.succeedWhen(() -> {
            helper.assertTrue(rattler.wayBlocks() > 0, "The Rattler puts plating");
            helper.assertTrue(rattler.getY() >= floor + 3 - 0.01, "It is up on the platform: " + rattler.position() + ", blocks " + rattler.wayBlocks());
            helper.assertTrue(rattler.distanceTo(player) < 4.0, "It is at the player");
            helper.getLevel().getServer().getPlayerList().remove(player);
            rattler.discard();
        });
    }

    @GameTest(template = SMALL, batch = "way_raid_squad")
    public static void aRaidSquadTakesEveryFightingKind(GameTestHelper helper) {
        var rattlers = List.of(helper.spawnWithNoFreeWill(MindRegistry.RATTLER.get(), new BlockPos(2, 2, 2)),
                helper.spawnWithNoFreeWill(MindRegistry.RATTLER.get(), new BlockPos(3, 2, 2)),
                helper.spawnWithNoFreeWill(MindRegistry.RATTLER.get(), new BlockPos(4, 2, 2)));
        MindRattlerEntity reaper = helper.spawnWithNoFreeWill(MindRegistry.REAPER.get(), new BlockPos(7, 2, 7));
        var robots = new java.util.ArrayList<MindRattlerEntity>(rattlers);
        robots.add(reaper);
        var squad = MindComputerBlockEntity.raidSquad(robots, helper.absolutePos(new BlockPos(2, 2, 2)), 3);
        helper.assertTrue(squad.size() == 3, "A squad of three");
        helper.assertTrue(squad.contains(reaper), "The far Reaper goes too: kinds are taken in turn");
        helper.assertTrue(squad.contains(rattlers.get(0)) && squad.contains(rattlers.get(1)), "The nearest Rattlers go");
        robots.forEach(MindRattlerEntity::discard);
        helper.succeed();
    }
}
