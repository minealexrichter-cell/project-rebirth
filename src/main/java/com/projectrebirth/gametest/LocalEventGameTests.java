package com.projectrebirth.gametest;

import com.projectrebirth.config.WastelandConfig;
import com.projectrebirth.core.RebirthGameRules;
import com.projectrebirth.environment.Catastrophes;
import com.projectrebirth.environment.Environment;
import com.projectrebirth.environment.EnvironmentState;
import com.projectrebirth.environment.LocalEvents;
import com.projectrebirth.garrison.ConsoleBlockEntity;
import com.projectrebirth.garrison.ConsoleMenu;
import com.projectrebirth.garrison.GarrisonRegistry;
import com.projectrebirth.garrison.MachineTask;
import com.projectrebirth.hostile.HostileRegistry;
import com.projectrebirth.hostile.MutantEntity;
import com.projectrebirth.monitoring.Snapshot;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(PlanTests.WASTELAND)
@PrefixGameTestTemplate(false)
public final class LocalEventGameTests {
    private static final String ARENA = "mutant_event_arena";
    private static final BlockPos CENTER = new BlockPos(40, 2, 40);

    private static Runnable enableEvents(GameTestHelper helper) {
        var level = helper.getLevel();
        var server = level.getServer();
        var spawning = level.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING);
        var events = level.getGameRules().getRule(RebirthGameRules.MUTANT_EVENTS);
        var difficulty = level.getDifficulty();
        boolean previousSpawning = spawning.get();
        boolean previousEvents = events.get();
        spawning.set(true, server);
        events.set(true, server);
        server.setDifficulty(Difficulty.NORMAL, true);
        return () -> {
            spawning.set(previousSpawning, server);
            events.set(previousEvents, server);
            server.setDifficulty(difficulty, true);
        };
    }

    @GameTest(template = ARENA, batch = "local_wave", timeoutTicks = 160)
    public static void waveWarnsAndLeavesAnEmptyBaseAlone(GameTestHelper helper) {
        var level = helper.getLevel();
        Runnable restore = enableEvents(helper);
        BlockPos site = helper.absolutePos(CENTER);
        var events = LocalEvents.get(level);
        var player = GuardTurretGameTests.player(helper, GameType.SPECTATOR);
        player.teleportTo(site.getX() + 0.5, site.getY(), site.getZ() + 0.5);
        helper.setBlock(CENTER.east(), Blocks.OAK_PLANKS);
        LocalEvents.sound(level, site, 50);
        helper.assertTrue(LocalEvents.noise(level, site) >= 50, "A loud local impulse is visible immediately");
        helper.assertFalse(events.start(level, "mutant_wave", site, 1, 1), "An occupied survival base is required");
        player.setGameMode(GameType.SURVIVAL);
        helper.assertTrue(events.start(level, "mutant_wave", site, 1, 1), "The wave was scheduled");
        var alert = LocalEvents.alert(level, site);
        helper.assertTrue(alert != null && !alert.active() && alert.seconds() > 0 && alert.direction() < 4, "A directional warning precedes the wave");
        helper.assertTrue(LocalEvents.alert(level, site.offset(56, 0, 0)) == null, "The alert is local");
        helper.startSequence().thenWaitUntil(() -> {
            var mobs = level.getEntitiesOfClass(MutantEntity.class, new AABB(site).inflate(40, 10, 40),
                    entity -> entity.getPersistentData().hasUUID("RebirthLocalEvent"));
            helper.assertTrue(mobs.size() >= 3, "The first wave appears from outside the base");
            helper.assertTrue(LocalEvents.alert(level, site).active(), "The alert changes to active");
            helper.assertBlockPresent(Blocks.OAK_PLANKS, CENTER.east());
        }).thenExecute(() -> {
            player.setGameMode(GameType.SPECTATOR);
        }).thenWaitUntil(() -> {
            helper.assertTrue(LocalEvents.alert(level, site) == null, "The wave withdraws after the base empties");
        }).thenExecute(() -> {
            level.getServer().getPlayerList().remove(player);
            restore.run();
        }).thenSucceed();
    }

    @GameTest(template = ARENA, batch = "local_pack_and_tide", timeoutTicks = 180)
    public static void radiationTideBoostsMigratingMutantsAndTheyAppearOnTheMap(GameTestHelper helper) {
        var level = helper.getLevel();
        Runnable restore = enableEvents(helper);
        BlockPos site = helper.absolutePos(CENTER);
        var player = GuardTurretGameTests.player(helper, GameType.SURVIVAL);
        player.teleportTo(site.getX() + 0.5, site.getY(), site.getZ() + 0.5);
        var events = LocalEvents.get(level);
        events.clear(level, site);
        var state = new EnvironmentState();
        state.startActive(Environment.RADIATION_BURST, 1, 60);
        Catastrophes.onSecond(level, state, EnvironmentState.Change.AFTERMATH, Environment.RADIATION_BURST);
        helper.runAfterDelay(125, () -> {
            helper.assertTrue(LocalEvents.tide(level, site) > 1, "The aftermath begins the local tide");
            helper.assertTrue(LocalEvents.tide(level, site.offset(100, 0, 0)) == 1, "Distant areas retain their normal population");
            // the aftermath also raises tides around the players other tests left behind; they must not fill the limit
            events.clearElsewhere(level, site);
            helper.assertTrue(events.start(level, "pack_migration", site, 0, 1), "A pack begins to pass through the area");
            helper.succeedWhen(() -> {
                var markers = LocalEvents.markers(level, site.getX() >> 4, site.getZ() >> 4, 3);
                helper.assertTrue(markers.stream().anyMatch(marker -> marker.kind() == Snapshot.PACK), "Monitoring marks the live pack");
                var mutants = level.getEntitiesOfClass(MutantEntity.class, new AABB(site).inflate(42, 10, 42),
                        entity -> entity.getPersistentData().hasUUID("RebirthLocalEvent"));
                helper.assertTrue(mutants.stream().anyMatch(mutant -> mutant.hasEffect(MobEffects.GLOWING)), "The tide makes the new mutants glow");
                events.clear(level, site);
                level.getServer().getPlayerList().remove(player);
                restore.run();
            });
        });
    }

    @GameTest(template = ARENA, batch = "local_wave_reward", timeoutTicks = 4400)
    public static void successiveWavesChangeDirectionAndTheConsoleRestoresItsOrders(GameTestHelper helper) {
        var level = helper.getLevel();
        Runnable restore = enableEvents(helper);
        int previousGap = WastelandConfig.EVENT_WAVE_GAP.get();
        WastelandConfig.EVENT_WAVE_GAP.set(5);
        BlockPos site = helper.absolutePos(CENTER);
        var events = LocalEvents.get(level);
        events.clear(level, site);
        var player = GuardTurretGameTests.player(helper, GameType.SURVIVAL);
        player.setInvulnerable(true);
        player.teleportTo(site.getX() + 0.5, site.getY(), site.getZ() + 1.5);
        helper.setBlock(CENTER, GarrisonRegistry.CONSOLE.get());
        var console = (ConsoleBlockEntity) level.getBlockEntity(site);
        console.setOwner(player.getUUID());
        var robot = helper.spawn(GarrisonRegistry.SMALL_ROBOT.get(), CENTER.offset(3, 0, 0));
        robot.setNoAi(true);
        helper.assertTrue(console.link(robot, robot.machineCore()), "The console knows the garrison unit");
        MachineTask original = MachineTask.at(MachineTask.Type.HOLD, site.offset(3, 0, 0));
        console.order(robot.getUUID(), original);
        var menu = new ConsoleMenu(1, player.getInventory(), site);
        for (int attempt = 0; attempt < 3 && console.waveOrder() != WastelandConfig.WaveOrder.GUARD; attempt++) {
            helper.assertTrue(menu.clickMenuButton(player, ConsoleMenu.BUTTON_WAVE_ORDER), "The owner can cycle the auto-order");
        }
        helper.assertTrue(console.waveOrder() == WastelandConfig.WaveOrder.GUARD, "The mode is Guard");
        var reloaded = new ConsoleBlockEntity(site, console.getBlockState());
        reloaded.loadWithComponents(console.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        helper.assertTrue(reloaded.waveOrder() == WastelandConfig.WaveOrder.GUARD, "The auto-order persists across load");
        player.teleportTo(site.getX() + 0.5, site.getY(), site.getZ() + 6.5);
        helper.assertTrue(events.start(level, "mutant_wave", site, 2, 0.1f), "A wave is scheduled");
        var directions = new java.util.HashSet<Integer>();
        helper.startSequence().thenWaitUntil(() -> {
            console.energy().receiveEnergy(Integer.MAX_VALUE, false);
            helper.assertTrue(console.taskFor(robot.getUUID()).type() == MachineTask.Type.GUARD, "Guard overrides the order during the warning");
        }).thenWaitUntil(() -> {
            console.energy().receiveEnergy(Integer.MAX_VALUE, false);
            var alert = LocalEvents.alert(level, site);
            var area = new AABB(site).inflate(44, 64, 44);
            var arriving = level.getEntitiesOfClass(MutantEntity.class, area,
                    mutant -> mutant.isAlive() && mutant.getPersistentData().hasUUID("RebirthLocalEvent"));
            if (alert != null && alert.active() && !arriving.isEmpty()) {
                directions.add(alert.direction());
                for (MutantEntity mutant : arriving) {
                    mutant.hurt(level.damageSources().genericKill(), 10000);
                }
            }
            helper.assertTrue(alert == null && directions.size() >= 2,
                    "The waves were defeated from different sides. Directions: " + directions + ", alert: " + alert
                            + ", player: " + player.blockPosition() + ", site: " + site);
        }).thenWaitUntil(() -> {
            console.energy().receiveEnergy(Integer.MAX_VALUE, false);
            helper.assertTrue(console.taskFor(robot.getUUID()).equals(original), "The previous order is restored after the alarm");
            helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(site).inflate(3)).stream()
                    .anyMatch(item -> item.getItem().is(HostileRegistry.MUTAGEN.get())), "The wave reward is left at the base");
        }).thenExecute(() -> {
            WastelandConfig.EVENT_WAVE_GAP.set(previousGap);
            restore.run();
            robot.discard();
            level.getServer().getPlayerList().remove(player);
        }).thenSucceed();
    }

    @GameTest(template = "floor_24x24", batch = "local_behemoth_tree")
    public static void behemothFellsARootedTreeAndLeavesATimberWall(GameTestHelper helper) {
        var level = helper.getLevel();
        BlockPos tree = new BlockPos(7, 7, 7);
        BlockPos wall = tree.offset(7, 0, 0);
        helper.setBlock(tree.below(), Blocks.DIRT);
        helper.setBlock(wall.below(), Blocks.DIRT);
        for (int height = 0; height < 4; height++) {
            helper.setBlock(tree.above(height), Blocks.OAK_LOG);
            helper.setBlock(wall.above(height), Blocks.OAK_LOG);
            helper.setBlock(wall.above(height).east(), Blocks.OAK_PLANKS);
        }
        helper.setBlock(tree.above(4), Blocks.OAK_LEAVES);
        helper.assertTrue(com.projectrebirth.hostile.BehemothEntity.fellTree(level, helper.absolutePos(tree)), "A rooted trunk with natural leaves can fall");
        helper.assertFalse(com.projectrebirth.hostile.BehemothEntity.fellTree(level, helper.absolutePos(wall)), "A timber wall has no natural canopy");
        helper.assertBlockNotPresent(Blocks.OAK_LOG, tree);
        helper.assertBlockPresent(Blocks.OAK_LOG, wall);
        helper.succeed();
    }

    @GameTest(template = "floor_24x24", batch = "local_noise", timeoutTicks = 900)
    public static void sustainedShelterNoiseSchedulesAWave(GameTestHelper helper) {
        var level = helper.getLevel();
        Runnable restore = enableEvents(helper);
        var center = new BlockPos(12, 7, 12);
        var site = helper.absolutePos(center);
        var player = GuardTurretGameTests.player(helper, GameType.SURVIVAL);
        player.teleportTo(site.getX() + 0.5, site.getY(), site.getZ() + 5.5);
        player.setInvulnerable(true);
        helper.setBlock(center, com.projectrebirth.shelter.ShelterRegistry.SHELTER_CONTROL_PANEL.get());
        var events = LocalEvents.get(level);
        events.clear(level, site);
        LocalEvents.sound(level, site, 60);
        helper.assertTrue(LocalEvents.alert(level, site) == null, "A single loud burst does not trigger an immediate wave");
        helper.startSequence().thenWaitUntil(() -> {
            if (level.getGameTime() % 20 == 0) LocalEvents.sound(level, site, 40);
            var alert = LocalEvents.alert(level, site);
            helper.assertTrue(alert != null && !alert.active(), "Sustained shelter noise triggers a local warning by itself");
        }).thenExecute(() -> {
            events.clear(level, site);
            restore.run();
            level.getServer().getPlayerList().remove(player);
        }).thenSucceed();
    }
}
