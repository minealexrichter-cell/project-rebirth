package com.projectrebirth.gametest;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.hostile.HostileRegistry;
import com.projectrebirth.powerarmor.ArmorAbility;
import com.projectrebirth.powerarmor.ArmorVariant;
import com.projectrebirth.powerarmor.PowerArmorEntity;
import com.projectrebirth.powerarmor.PowerArmorRegistry;
import com.projectrebirth.weapons.WeaponRegistry;
import com.projectrebirth.weapons.Weapons;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.10.0, block C: the load of 4 pilots with flamethrowers and grenade launchers against a wave of mutants, measured with
 * spark (only by hand, group projectrebirth_bench, environment variable REBIRTH_BENCH=arsenal). The pilots stand in the middle
 * of the 48 × 48 floor on a thick platform; hounds, ghouls and brutes come from the edges, about 15 at a time. Each pilot
 * turns to the nearest mutant within 24 blocks and fires: the flamethrowers hold the trigger, the grenade launchers press it.
 * Their armor and rounds are refilled each second. After 100 ticks spark profiles 6000 ticks; the log gets the time per tick,
 * how many mutants fell, fires burning and remains lying at the end. The experience and loot of the fallen are taken away each
 * second, as a player would pick them up. REBIRTH_BENCH=arsenal_idle: the same without firing, to compare.
 */
@GameTestHolder(PlanTests.BENCH)
@PrefixGameTestTemplate(false)
public class ArsenalBenchGameTests {
    private static final int START = 100;
    private static final int TICKS = 6000;
    private static final int MUTANTS = 15;

    @GameTest(template = "floor_48x48", timeoutTicks = START + TICKS + 100000)
    public static void fourPilotsWithExplosivesAndFireAgainstAWave(GameTestHelper helper) {
        String bench = System.getenv("REBIRTH_BENCH");
        if (bench == null || !bench.startsWith("arsenal")) {
            helper.succeed();
            return;
        }
        // the same with the pilots not firing: what is left is the cost of the mutants and the armors themselves
        // arsenal_kill: no firing, but the nearest mutant falls every 26 ticks, as many as the weapons kill
        boolean kill = "arsenal_kill".equals(bench);
        // 1.10.0, block F: arsenal_arc: four arc emitters against a squad of machines of the mind (Rattlers and Reapers);
        // arsenal_arc_idle: the same squad, nobody fires
        boolean arc = bench.startsWith("arsenal_arc");
        boolean idle = "arsenal_idle".equals(bench) || "arsenal_arc_idle".equals(bench) || kill;
        // arsenal_noblocks: firing, but the bursts break no blocks (the cost of the broken blocks and their drops)
        boolean noBlocks = "arsenal_noblocks".equals(bench);
        if (noBlocks) {
            com.projectrebirth.config.RebirthConfig.WEAPON_EXPLOSIONS_BREAK_BLOCKS.set(false);
        }
        // a platform three blocks thick, so that the grenades do not dig the pilots out of the floor
        for (int x = 20; x <= 28; x++) {
            for (int z = 20; z <= 28; z++) {
                for (int y = 0; y <= 2; y++) {
                    helper.setBlock(new BlockPos(x, y, z), Blocks.STONE);
                }
            }
        }
        List<ServerPlayer> pilots = new ArrayList<>();
        int[][] seats = {{22, 22}, {26, 22}, {22, 26}, {26, 26}};
        for (int i = 0; i < 4; i++) {
            ServerPlayer pilot = helper.makeMockServerPlayerInLevel();
            pilot.setGameMode(GameType.SURVIVAL);
            PowerArmorEntity armor = helper.spawn(PowerArmorRegistry.POWER_ARMOR.get(), new BlockPos(seats[i][0], 3, seats[i][1]));
            armor.setVariant(ArmorVariant.COMBAT);
            pilot.startRiding(armor, true);
            ArmorAbility.sync(pilot);
            // arsenal_flame / arsenal_grenade: all four with the one weapon
            boolean flame = "arsenal_flame".equals(bench) || !"arsenal_grenade".equals(bench) && i % 2 == 0;
            Item weapon = arc ? WeaponRegistry.ARC_EMITTER.get() : flame ? WeaponRegistry.FLAMETHROWER.get() : WeaponRegistry.GRENADE_LAUNCHER.get();
            ItemStack stack = new ItemStack(weapon);
            Weapons.setAmmo(stack, 60);
            pilot.getInventory().selected = 0;
            pilot.getInventory().setItem(0, stack);
            pilots.add(pilot);
        }
        List<Mob> mutants = new ArrayList<>();
        int[] fallen = new int[1];
        // the time of the weapon calls themselves (aiming, firing, the projectiles' own ticks are not in it)
        long[] weaponNanos = new long[1];
        MinecraftServer server = helper.getLevel().getServer();
        helper.onEachTick(() -> {
            mutants.removeIf(m -> {
                if (!m.isAlive()) {
                    fallen[0]++;
                    return true;
                }
                return false;
            });
            long tick = helper.getLevel().getGameTime();
            if (mutants.size() < MUTANTS && tick % 10 == 0) {
                int side = helper.getLevel().random.nextInt(4);
                int along = 2 + helper.getLevel().random.nextInt(44);
                BlockPos at = switch (side) {
                    case 0 -> new BlockPos(along, 2, 1);
                    case 1 -> new BlockPos(along, 2, 46);
                    case 2 -> new BlockPos(1, 2, along);
                    default -> new BlockPos(46, 2, along);
                };
                EntityType<? extends Mob> type = arc ? (helper.getLevel().random.nextBoolean() ? com.projectrebirth.machinemind.MindRegistry.RATTLER.get()
                        : com.projectrebirth.machinemind.MindRegistry.REAPER.get()) : switch (helper.getLevel().random.nextInt(3)) {
                    case 0 -> HostileRegistry.MUTATED_HOUND.get();
                    case 1 -> HostileRegistry.GLOWING_GHOUL.get();
                    default -> HostileRegistry.BRUTE.get();
                };
                Mob mutant = helper.spawn(type, at);
                mutant.setPersistenceRequired();
                mutants.add(mutant);
            }
            if (kill && tick % 26 == 0) {
                BlockPos middle = helper.absolutePos(new BlockPos(24, 3, 24));
                mutants.stream().filter(m -> m.distanceToSqr(middle.getX(), middle.getY(), middle.getZ()) < 24 * 24)
                        .min(Comparator.comparingDouble(m -> m.distanceToSqr(middle.getX(), middle.getY(), middle.getZ())))
                        .ifPresent(m -> m.hurt(helper.getLevel().damageSources().generic(), 1000.0f));
            }
            // the experience and the loot of the fallen are picked up, as a player would do (otherwise hundreds of orbs and
            // items pile up and their collisions are most of the load; the remains of the mutants stay, as in the game)
            if (tick % 20 == 0) {
                net.minecraft.world.phys.AABB area = new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(64.0);
                helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.ExperienceOrb.class, area, e -> true).forEach(e -> e.discard());
                helper.getLevel().getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class, area, e -> true).forEach(e -> e.discard());
            }
            long weaponStart = System.nanoTime();
            for (ServerPlayer pilot : pilots) {
                if (!(pilot.getVehicle() instanceof PowerArmorEntity armor)) {
                    continue;
                }
                Mob nearest = mutants.stream().filter(m -> m.distanceToSqr(pilot) < 24 * 24)
                        .min(Comparator.comparingDouble(m -> m.distanceToSqr(pilot))).orElse(null);
                if (nearest == null || idle) {
                    Weapons.releaseTrigger(pilot);
                } else {
                    pilot.lookAt(EntityAnchorArgument.Anchor.EYES, nearest.getBoundingBox().getCenter());
                    // the automatic weapons hold the trigger
                    boolean flamer = pilot.getMainHandItem().is(WeaponRegistry.FLAMETHROWER.get()) || pilot.getMainHandItem().is(WeaponRegistry.ARC_EMITTER.get());
                    if (flamer || tick % 16 == 0) {
                        Weapons.pressTrigger(pilot);
                    }
                    if (!flamer) {
                        Weapons.releaseTrigger(pilot);
                    }
                }
                Weapons.tick(pilot);
                if (tick % 20 == 0) {
                    armor.setIntegrity(armor.getMaxStructural(), armor.getMaxCritical());
                    Weapons.setAmmo(pilot.getMainHandItem(), 60);
                }
            }
            weaponNanos[0] += System.nanoTime() - weaponStart;
        });
        long[] startedAt = new long[1];
        long[] stoppedAt = new long[1];
        int[] fallenAtStart = new int[1];
        helper.runAfterDelay(START, () -> {
            startedAt[0] = System.nanoTime();
            fallenAtStart[0] = fallen[0];
            weaponNanos[0] = 0L;
            com.projectrebirth.weapons.WeaponProjectile.bursts = 0L;
            com.projectrebirth.weapons.WeaponProjectile.burstNanos = 0L;
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "spark profiler start --timeout 3600");
        });
        helper.runAfterDelay(START + TICKS, () -> {
            server.getCommands().performPrefixedCommand(server.createCommandSourceStack(), "spark profiler stop --save-to-file");
            double seconds = (System.nanoTime() - startedAt[0]) / 1.0e9;
            if (noBlocks) {
                com.projectrebirth.config.RebirthConfig.WEAPON_EXPLOSIONS_BREAK_BLOCKS.set(true);
            }
            int items = helper.getLevel().getEntitiesOfClass(com.projectrebirth.hostile.RemainsEntity.class,
                    new net.minecraft.world.phys.AABB(helper.absolutePos(BlockPos.ZERO)).inflate(64.0)).size();
            int fires = 0;
            for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(0, 0, 0)), helper.absolutePos(new BlockPos(47, 7, 47)))) {
                fires += helper.getLevel().getBlockState(pos).is(Blocks.FIRE) ? 1 : 0;
            }
            ProjectRebirth.LOGGER.info("BENCH {}: {} ticks in {} s = {} ms per tick, mutants fallen {}, fires at the end {}, remains lying {}, weapon calls {} ms per tick, bursts {} taking {} ms per tick", bench, TICKS,
                    String.format("%.1f", seconds), String.format("%.3f", seconds * 1000.0 / TICKS), fallen[0] - fallenAtStart[0], fires, items, String.format("%.3f", weaponNanos[0] / 1.0e6 / TICKS),
                    com.projectrebirth.weapons.WeaponProjectile.bursts, String.format("%.3f", com.projectrebirth.weapons.WeaponProjectile.burstNanos / 1.0e6 / TICKS));
            pilots.forEach(p -> {
                if (p.getVehicle() != null) {
                    p.getVehicle().discard();
                }
            });
            mutants.forEach(Mob::discard);
            stoppedAt[0] = System.nanoTime();
        });
        helper.succeedWhen(() -> helper.assertTrue(stoppedAt[0] != 0 && System.nanoTime() - stoppedAt[0] > 5_000_000_000L, "spark saves"));
    }
}
