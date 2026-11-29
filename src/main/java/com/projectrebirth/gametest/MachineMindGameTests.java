package com.projectrebirth.gametest;

import java.util.List;
import java.util.UUID;

import com.projectrebirth.config.WastelandConfig;
import com.projectrebirth.core.RebirthGameRules;
import com.projectrebirth.environment.Wasteland;
import com.projectrebirth.garrison.GarrisonRegistry;
import com.projectrebirth.hostile.Gunnery;
import com.projectrebirth.hostile.RemainsEntity;
import com.projectrebirth.machinemind.MindBase;
import com.projectrebirth.machinemind.MindComputerBlockEntity;
import com.projectrebirth.machinemind.MindDamage;
import com.projectrebirth.machinemind.MindDroneEntity;
import com.projectrebirth.machinemind.MindModule;
import com.projectrebirth.machinemind.MindModuleBlockEntity;
import com.projectrebirth.machinemind.MindNodes;
import com.projectrebirth.machinemind.MindPartBlock;
import com.projectrebirth.machinemind.MindRangedEntity;
import com.projectrebirth.machinemind.MindRangedKind;
import com.projectrebirth.machinemind.MindRattlerEntity;
import com.projectrebirth.machinemind.MindRegistry;
import com.projectrebirth.machinemind.MindStage;
import com.projectrebirth.monitoring.Snapshot;
import com.projectrebirth.structures.StructureSwitches;
import com.projectrebirth.technology.Metal;
import com.projectrebirth.technology.TechItems;

import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.9.0, block F: the machine mind. A node wakes within the limit of the world, has a base by the data of its stages that its
 * drones build and put back, grows with time (made up for after a gap), is set back by damage, and ends with its computer. Each
 * test runs in a batch of its own: a node works on the land about it.
 */
@GameTestHolder(PlanTests.WASTELAND)
@PrefixGameTestTemplate(false)
public class MachineMindGameTests {
    private static final String WIDE = "floor_24x24";
    private static final String SMALL = "floor_9x9";
    private static final long DAY = 24000L;

    @GameTest(template = "calamity_arena", batch = "mind_wrecks")
    public static void everyMindFrameLeavesItsOwnSalvageableWreck(GameTestHelper helper) {
        var level = helper.getLevel();
        var position = new BlockPos(12, 7, 12);
        var types = new java.util.ArrayList<EntityType<? extends net.minecraft.world.entity.LivingEntity>>(List.of(
                MindRegistry.DRONE.get(), MindRegistry.RATTLER.get(), MindRegistry.REAPER.get(),
                MindRegistry.SIEGE_CRAB.get(), MindRegistry.CALAMITY.get()));
        MindRegistry.RANGED.forEach(variant -> types.add(variant.entity().get()));
        for (var type : types) {
            var robot = helper.spawn(type, position);
            robot.kill();
            var wrecks = level.getEntitiesOfClass(RemainsEntity.class, robot.getBoundingBox().inflate(1));
            helper.assertTrue(wrecks.size() == 1 && robot.isRemoved(), "One wreck replaces " + EntityType.getKey(type));
            var wreck = wrecks.getFirst();
            helper.assertTrue(wreck.kind().id.equals(EntityType.getKey(type).getPath()), "The wreck retains the correct frame");
            helper.assertTrue(wreck.isPickable() && !wreck.canBeHitByProjectile(), "The wreck can be dismantled but does not stop arrows");
            wreck.dismantle(level, null);
            helper.assertTrue(wreck.isRemoved(), "The wreck can be dismantled");
        }
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(position)).inflate(3)).stream()
                .anyMatch(item -> item.getItem().is(TechItems.INGOTS.get(Metal.TITANIUM).get())),
                "Dismantling the siege frames yields titanium");
        helper.succeed();
    }

    @GameTest(template = WIDE, batch = "mind_ignores_wrecks")
    public static void combatDropsWrecksAndShotsPassThroughThem(GameTestHelper helper) {
        var shooter = helper.spawn(MindRegistry.RANGED.get(2).entity().get(), new BlockPos(5, 7, 10));
        var machine = helper.spawn(GarrisonRegistry.SMALL_ROBOT.get(), new BlockPos(10, 7, 10));
        var android = helper.spawn(com.projectrebirth.garrison.Androids.type(com.projectrebirth.bodies.BodyClass.BASIC_ROBOT), new BlockPos(10, 7, 15));
        var armor = helper.spawn(com.projectrebirth.powerarmor.PowerArmorRegistry.POWER_ARMOR.get(), new BlockPos(10, 7, 17));
        var victim = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(16, 7, 10));
        var zombie = helper.spawn(EntityType.ZOMBIE, new BlockPos(9, 7, 14));
        var looseWreck = RemainsEntity.leave(machine, RemainsEntity.Kind.MIND_GATLING);
        looseWreck.setPos(looseWreck.getX() + 3, looseWreck.getY(), looseWreck.getZ());
        shooter.setTarget(machine);
        zombie.setTarget(machine);
        helper.assertTrue(shooter.canAttack(machine), "The active machine is a target");
        machine.machineCore().setIntegrity(0, 0);
        helper.assertTrue(!shooter.canAttack(machine) && !machine.canBeHitByProjectile(), "Vanilla AI and projectiles ignore the wreck");
        android.machineCore().setIntegrity(0, 0);
        armor.hurt(armor.damageSources().explosion(null, null), 1000);
        helper.assertTrue(armor.isWrecked() && !shooter.canAttack(armor) && !shooter.canAttack(android),
                "Destroyed androids and armor are also ignored");
        boolean hit = Gunnery.fire(shooter, shooter.position().add(0, 0.65, 0), victim, 0, 2, 24, 1);
        helper.assertTrue(hit && victim.getHealth() < victim.getMaxHealth(), "A shot can hit a target behind both kinds of wreck");
        helper.runAfterDelay(12, () -> {
            helper.assertTrue(shooter.getTarget() != machine, "The rifleman breaks off combat with its former target");
            helper.assertTrue(zombie.getTarget() != machine, "A vanilla mob also drops its old wrecked target");
            shooter.discard();
            zombie.discard();
            machine.discard();
            android.discard();
            armor.discard();
            victim.discard();
            looseWreck.discard();
            helper.succeed();
        });
    }

    private static MindComputerBlockEntity node(GameTestHelper helper, BlockPos at) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(at);
        level.setBlockAndUpdate(pos, MindRegistry.COMPUTER.get().defaultBlockState());
        MindComputerBlockEntity computer = (MindComputerBlockEntity) level.getBlockEntity(pos);
        computer.forceAwake();
        // its first second: it wakes
        while (Math.floorMod(level.getGameTime() + pos.asLong(), 20L) != 0L) {
            return wakeNow(level, computer);
        }
        computer.serverTick(level, pos);
        return computer;
    }

    private static MindComputerBlockEntity wakeNow(ServerLevel level, MindComputerBlockEntity computer) {
        CompoundTag tag = computer.saveWithoutMetadata(level.registryAccess());
        MindNodes.get(level.getServer()).wake(computer.nodeId(), level, computer.getBlockPos(), 1, 0, true);
        tag.putBoolean("awake", true);
        tag.putBoolean("asked", true);
        tag.putLong("last_time", level.getGameTime());
        computer.loadWithComponents(tag, level.registryAccess());
        return computer;
    }

    private static void end(GameTestHelper helper, MindComputerBlockEntity computer) {
        ServerLevel level = helper.getLevel();
        AABB box = new AABB(computer.getBlockPos()).inflate(48);
        level.removeBlock(computer.getBlockPos(), false);
        MindNodes.get(level.getServer()).forget(computer.nodeId());
        level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, box,
                mob -> mob instanceof com.projectrebirth.machinemind.MindUnit unit && computer.nodeId().equals(unit.node())).forEach(net.minecraft.world.entity.Mob::discard);
        level.getEntitiesOfClass(ItemEntity.class, box).forEach(ItemEntity::discard);
        for (BlockPos pos : BlockPos.betweenClosed(computer.getBlockPos().offset(-11, -1, -11), computer.getBlockPos().offset(11, 7, 11))) {
            if (level.getBlockState(pos).is(MindBase.MIND_BLOCKS) || level.getBlockState(pos).is(MindRegistry.PART.get())
                    || level.getBlockEntity(pos) instanceof MindModuleBlockEntity) {
                level.removeBlock(pos, false);
            }
        }
    }

    @GameTest(template = SMALL, batch = "mind_rattler", timeoutTicks = 100)
    public static void rattlerStrikesOutsidersAndIgnoresMindUnits(GameTestHelper helper) {
        var rattler = helper.spawn(MindRegistry.RATTLER.get(), new BlockPos(4, 2, 4));
        var ally = helper.spawnWithNoFreeWill(MindRegistry.DRONE.get(), new BlockPos(5, 2, 4));
        var outsider = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(4, 2, 6));
        float allyHealth = ally.getHealth();
        float outsiderHealth = outsider.getHealth();
        helper.succeedWhen(() -> {
            helper.assertTrue(outsider.getHealth() < outsiderHealth, "The Rattler strikes an outsider");
            helper.assertTrue(ally.getHealth() == allyHealth, "The closer mind drone is unharmed");
            rattler.discard();
            ally.discard();
            outsider.discard();
        });
    }

    @GameTest(template = WIDE, batch = "mind_archer", timeoutTicks = 160)
    public static void theArcherHitsWithAnArrow(GameTestHelper helper) {
        testRanged(helper, 0, 0);
    }

    @GameTest(template = WIDE, batch = "mind_crossbow", timeoutTicks = 160)
    public static void theCrossbowHitsWithABolt(GameTestHelper helper) {
        testRanged(helper, 1, 0);
    }

    @GameTest(template = WIDE, batch = "mind_rifleman", timeoutTicks = 160)
    public static void theRiflemanHitsWithABullet(GameTestHelper helper) {
        testRanged(helper, 2, 0);
    }

    @GameTest(template = WIDE, batch = "mind_automatic", timeoutTicks = 160)
    public static void theAutomaticRiflemanHitsWithABurst(GameTestHelper helper) {
        testRanged(helper, 3, 0);
    }

    @GameTest(template = WIDE, batch = "mind_gatling", timeoutTicks = 160)
    public static void theGatlingSpinsUpBeforeFiring(GameTestHelper helper) {
        testRanged(helper, 4, 26);
    }

    private static void testRanged(GameTestHelper helper, int type, int warmup) {
        var robot = helper.spawn(MindRegistry.RANGED.get(type).entity().get(), new BlockPos(8, 7, 10));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(14, 7, 10));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(50);
        target.setHealth(50);
        var health = target.getHealth();
        // Old worlds saved these frames before their held items were synchronized.
        if (type == 0 || type == 1) {
            robot.setItemSlot(type == 0 ? net.minecraft.world.entity.EquipmentSlot.OFFHAND : net.minecraft.world.entity.EquipmentSlot.MAINHAND,
                    net.minecraft.world.item.ItemStack.EMPTY);
        }
        robot.setTarget(target);
        helper.runAfterDelay(warmup, () -> {
            helper.assertTrue(warmup == 0 || (target.getLastDamageSource() == null || target.getLastDamageSource().getEntity() != robot), "Warmup before the first shot");
            helper.succeedWhen(() -> {
                helper.assertTrue(target.getHealth() < health && target.getLastDamageSource() != null && target.getLastDamageSource().getEntity() == robot,
                        "The ranged unit hit its target: health " + target.getHealth() + ", source " + target.getLastDamageSource()
                                + ", robot " + robot.position() + ", victim " + target.position() + ", target " + robot.getTarget() + ", alive " + robot.isAlive());
                helper.assertTrue(type != 3 || target.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SLOWDOWN),
                        "Incoming bursts suppress the target");
                robot.discard();
                target.discard();
            });
        });
    }

    @GameTest(template = WIDE, batch = "mind_rifle_retreat", timeoutTicks = 120)
    public static void theRiflemanBackpedalsAndKeepsFiring(GameTestHelper helper) {
        assertRangedMovement(helper, 2, 4, true);
    }

    @GameTest(template = WIDE, batch = "mind_gatling_advance", timeoutTicks = 120)
    public static void theGatlingClosesTheGapWhileFiring(GameTestHelper helper) {
        assertRangedMovement(helper, 4, 10, false);
    }

    private static void assertRangedMovement(GameTestHelper helper, int variant, int separation, boolean retreat) {
        var robot = helper.spawn(MindRegistry.RANGED.get(variant).entity().get(), new BlockPos(8, 7, 10));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(8 + separation, 7, 10));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE).setBaseValue(1);
        var origin = robot.position();
        var direction = target.position().subtract(origin).normalize();
        robot.setTarget(target);
        helper.succeedWhen(() -> {
            double travelled = robot.position().subtract(origin).dot(direction);
            helper.assertTrue(retreat ? travelled < -0.4 : travelled > 0.8, "Robot moves in the expected direction: " + travelled);
            var damage = target.getLastDamageSource();
            helper.assertTrue(damage != null && damage.getEntity() == robot, "The moving robot hit its target");
            robot.discard();
            target.discard();
        });
    }

    @GameTest(template = WIDE, batch = "mind_crab_flight", timeoutTicks = 180)
    public static void theSiegeCrabCrossesABlockedCorridorAndLands(GameTestHelper helper) {
        for (int x = 3; x <= 22; x++) {
            for (int y = 7; y <= 15; y++) {
                helper.setBlock(new BlockPos(x, y, 8), Blocks.BEDROCK);
                helper.setBlock(new BlockPos(x, y, 14), Blocks.BEDROCK);
            }
        }
        for (int z = 9; z <= 13; z++) {
            for (int y = 7; y <= 15; y++) helper.setBlock(new BlockPos(3, y, z), Blocks.BEDROCK);
            for (int y = 7; y <= 10; y++) helper.setBlock(new BlockPos(10, y, z), Blocks.BEDROCK);
        }
        var crab = helper.spawn(MindRegistry.SIEGE_CRAB.get(), new BlockPos(6, 7, 11));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(22, 7, 11));
        target.setInvulnerable(true);
        var origin = crab.position();
        var forward = target.position().subtract(origin).normalize();
        var flew = new java.util.concurrent.atomic.AtomicBoolean();
        crab.setTarget(target);
        helper.succeedWhen(() -> {
            if (crab.isNoGravity()) flew.set(true);
            helper.assertTrue(flew.get() && !crab.isNoGravity() && crab.onGround()
                    && crab.position().subtract(origin).dot(forward) > 4, "The Crab crossed the obstacle and landed: " + crab.position());
            crab.discard();
            target.discard();
        });
    }

    @GameTest(template = WIDE, batch = "mind_crab_walk", timeoutTicks = 90)
    public static void siegeCrabWalksOnOpenGroundAndItsFlanksAreOutsideTheHitbox(GameTestHelper helper) {
        checkGroundApproach(helper, MindRegistry.SIEGE_CRAB.get(), 21);
    }

    private static void checkGroundApproach(GameTestHelper helper,
            EntityType<com.projectrebirth.machinemind.MindSiegeEntity> type, int targetX) {
        boolean boss = false;
        var mech = helper.spawn(type, new BlockPos(3, 7, 11));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(targetX, 7, 11));
        target.setInvulnerable(true);
        var origin = mech.position();
        if (!boss) {
            var bounds = mech.getBoundingBox();
            helper.assertTrue(bounds.getXsize() < 3.3 && bounds.getYsize() < 2.7, "The Crab's hitbox fits its chassis");
            helper.assertTrue(bounds.clip(origin.add(2.6, 1, -4), origin.add(2.6, 1, 4)).isEmpty(),
                    "A strike through empty space at the flank misses");
        }
        mech.setTarget(target);
        for (int tick = 1; tick <= 75; tick++) {
            helper.runAtTickTime(tick, () -> helper.assertFalse(mech.isNoGravity(), "Open ground does not trigger flight"));
        }
        helper.runAfterDelay(76, () -> {
            if (!boss) helper.assertTrue(mech.position().distanceToSqr(origin) > 1, "The Crab walked toward the target");
            mech.discard();
            target.discard();
            helper.succeed();
        });
    }

    @GameTest(template = WIDE, batch = "mind_crab_flame", timeoutTicks = 80)
    public static void theSiegeCrabSetsItsCloseTargetOnFire(GameTestHelper helper) {
        var crab = helper.spawn(MindRegistry.SIEGE_CRAB.get(), new BlockPos(8, 7, 10));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(13, 7, 10));
        crab.setTarget(target);
        helper.succeedWhen(() -> {
            helper.assertTrue(target.isOnFire() && target.getHealth() < target.getMaxHealth(), "The flamethrower struck");
            helper.assertBlockPresent(Blocks.FIRE, new BlockPos(13, 7, 10));
            crab.discard();
            target.discard();
        });
    }

    // 2026-11-29, owner's change: the flamethrower is one stream. It lights first (no burn during the igniter's ten
    // ticks), keeps burning while the target stays close and shuts off once the target is gone.
    @GameTest(template = WIDE, batch = "mind_crab_flame_stream", timeoutTicks = 120)
    public static void theSiegeCrabStreamLightsThenStopsWithoutATarget(GameTestHelper helper) {
        var crab = helper.spawn(MindRegistry.SIEGE_CRAB.get(), new BlockPos(8, 7, 10));
        var target = helper.spawnWithNoFreeWill(EntityType.IRON_GOLEM, new BlockPos(13, 7, 10));
        crab.setTarget(target);
        int[] lit = {-1};
        helper.onEachTick(() -> {
            if (lit[0] < 0 && crab.flaming()) lit[0] = (int) helper.getTick();
            if (lit[0] >= 0 && helper.getTick() < lit[0] + 9 && target.isAlive()) {
                helper.assertTrue(target.getHealth() == target.getMaxHealth(), "Nothing burns while the igniter lights");
            }
        });
        helper.runAfterDelay(40, () -> {
            helper.assertTrue(lit[0] >= 0 && crab.flaming(), "The stream is running");
            helper.assertTrue(target.getHealth() < target.getMaxHealth(), "The stream burns the target");
            target.discard();
        });
        helper.runAfterDelay(50, () -> {
            helper.assertFalse(crab.flaming(), "The stream shuts off without a target");
            crab.discard();
            helper.succeed();
        });
    }

    @GameTest(template = WIDE, batch = "mind_siege_demolition", timeoutTicks = 90)
    public static void siegeOrdnanceCanDestroyBlocks(GameTestHelper helper) {
        var level = helper.getLevel();
        var crab = helper.spawnWithNoFreeWill(MindRegistry.SIEGE_CRAB.get(), new BlockPos(5, 7, 11));
        BlockPos glass = new BlockPos(17, 7, 11);
        helper.setBlock(glass, Blocks.GLASS);
        var target = net.minecraft.world.phys.Vec3.atCenterOf(helper.absolutePos(glass));
        level.addFreshEntity(new com.projectrebirth.hostile.MechRocketEntity(level, crab, crab.position().add(0, 4, 0),
                target, 25, 4f, true, false));
        helper.succeedWhen(() -> {
            helper.assertBlockNotPresent(Blocks.GLASS, glass);
            crab.discard();
        });
    }

    @GameTest(template = WIDE, batch = "mind_crab_mortar", timeoutTicks = 110)
    public static void theSiegeCrabLaunchesOverABarricade(GameTestHelper helper) {
        var crab = helper.spawn(MindRegistry.SIEGE_CRAB.get(), new BlockPos(5, 7, 10));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(17, 7, 10));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(100);
        target.setHealth(100);
        for (int z = 8; z <= 12; z++) {
            for (int y = 7; y <= 9; y++) helper.setBlock(new BlockPos(10, y, z), Blocks.STONE);
        }
        crab.setTarget(target);
        helper.succeedWhen(() -> {
            helper.assertTrue(target.getHealth() < 100, "The mortar hit the target behind a wall");
            helper.assertBlockPresent(Blocks.STONE, new BlockPos(10, 7, 10));
            crab.discard();
            target.discard();
        });
    }

    /** Owner's change (2026-11-29): wrecks go away after a while, and no body or wreck burns. */
    @GameTest(template = WIDE, batch = "mind_wreck_lifetime", timeoutTicks = 40)
    public static void wrecksGoAwayAndNothingDeadBurns(GameTestHelper helper) {
        var level = helper.getLevel();
        var marker = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(10, 7, 10));
        var wreck = com.projectrebirth.hostile.RemainsEntity.leave(marker, com.projectrebirth.hostile.RemainsEntity.Kind.MIND_RATTLER);
        marker.moveTo(helper.absoluteVec(new net.minecraft.world.phys.Vec3(16, 7, 10)));
        var body = com.projectrebirth.hostile.RemainsEntity.leave(marker, com.projectrebirth.hostile.RemainsEntity.Kind.BEHEMOTH);
        marker.discard();
        wreck.igniteForSeconds(5);
        body.igniteForSeconds(5);
        helper.assertFalse(wreck.isOnFire() || body.isOnFire(), "A wreck and the Butcher's body do not burn");
        int lifetime = com.projectrebirth.config.RebirthConfig.WRECK_LIFETIME.get();
        wreck.setAgeForTest(lifetime - 2);
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(lifetime == 0 || wreck.isRemoved(), "The wreck went away after " + lifetime + " ticks");
            body.discard();
            helper.succeed();
        });
    }

    // 2026-11-29, owner's change: the Calamity is a two-legged giant that walks and fights with a sword
    @GameTest(template = "calamity_arena", batch = "mind_calamity_walk", timeoutTicks = 120)
    public static void calamityWalksWithoutFlying(GameTestHelper helper) {
        var boss = helper.spawn(MindRegistry.CALAMITY.get(), new BlockPos(6, 7, 12));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(30, 7, 12));
        target.setInvulnerable(true);
        var origin = boss.position();
        boss.setTarget(target);
        for (int tick = 1; tick <= 100; tick++) {
            helper.runAtTickTime(tick, () -> helper.assertFalse(boss.isNoGravity(), "It never flies"));
        }
        helper.runAfterDelay(101, () -> {
            helper.assertTrue(boss.position().distanceToSqr(origin) > 1, "It walked toward the target: " + boss.position());
            boss.discard();
            target.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "calamity_arena", batch = "mind_calamity_beam", timeoutTicks = 140)
    public static void calamitysMainCannonWarnsBeforeItsHit(GameTestHelper helper) {
        var boss = helper.spawn(MindRegistry.CALAMITY.get(), new BlockPos(9, 7, 12));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(21, 7, 12));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(300);
        target.setHealth(300);
        boss.setTarget(target);
        helper.runAfterDelay(2, () -> boss.beginForTest("charge", target));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(boss.move().equals("charge"), "Charging with the aiming beam: " + boss.move());
            helper.succeedWhen(() -> {
                var hit = target.getLastDamageSource();
                helper.assertTrue(target.getHealth() <= 300 - 30 && hit != null && !hit.is(com.projectrebirth.weapons.WeaponRegistry.BULLET),
                        "The main cannon hit on its marked line: " + target.getHealth());
                boss.discard();
                target.discard();
            });
        });
    }

    /** Owner's change, 2026-11-29: the shot of the main cannon is a ball you can see fly toward the target before it hits. */
    @GameTest(template = "calamity_arena", batch = "mind_calamity_orb", timeoutTicks = 140)
    public static void calamitysCannonShotIsAFlyingBall(GameTestHelper helper) {
        var boss = helper.spawn(MindRegistry.CALAMITY.get(), new BlockPos(9, 7, 12));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(21, 7, 12));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(300);
        target.setHealth(300);
        boss.setTarget(target);
        helper.runAfterDelay(2, () -> boss.beginForTest("charge", target));
        helper.succeedWhen(() -> {
            var orbs = helper.getLevel().getEntitiesOfClass(com.projectrebirth.machinemind.CalamityOrbEntity.class, boss.getBoundingBox().inflate(30));
            helper.assertTrue(!orbs.isEmpty(), "No ball in flight yet");
            var orb = orbs.get(0);
            helper.assertTrue(target.getHealth() == 300, "The target was hurt before the ball reached it: " + target.getHealth());
            net.minecraft.world.phys.Vec3 toTarget = target.position().subtract(orb.position()).multiply(1, 0, 1).normalize();
            helper.assertTrue(orb.direction().multiply(1, 0, 1).normalize().dot(toTarget) > 0.9, "The ball flies toward the target: " + orb.direction());
            orbs.forEach(net.minecraft.world.entity.Entity::discard);
            boss.discard();
            target.discard();
        });
    }

    @GameTest(template = "calamity_arena", batch = "mind_calamity_guns", timeoutTicks = 100)
    public static void calamitysShoulderGatlingsHit(GameTestHelper helper) {
        var boss = helper.spawn(MindRegistry.CALAMITY.get(), new BlockPos(9, 7, 12));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(21, 7, 12));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(300);
        target.setHealth(300);
        boss.setTarget(target);
        helper.succeedWhen(() -> {
            var damage = target.getLastDamageSource();
            helper.assertTrue(damage != null && damage.is(com.projectrebirth.weapons.WeaponRegistry.BULLET) && damage.getEntity() == boss,
                    "The shoulder gatlings hit: move " + boss.move() + ", yaw " + boss.getYRot() + ", health " + target.getHealth()
                            + ", last " + (damage == null ? "none" : damage.getMsgId() + " by " + damage.getEntity()) + ", target " + boss.getTarget()
                            + ", aim " + boss.displayedAim(com.projectrebirth.machinemind.MindCalamityEntity.Mount.GATLING_LEFT, 1));
            var muzzle = boss.muzzle(com.projectrebirth.machinemind.MindCalamityEntity.Mount.GATLING_LEFT);
            helper.assertTrue(muzzle.y > boss.getY() + 3.5, "They fire from the shoulders: " + muzzle);
            boss.discard();
            target.discard();
        });
    }

    @GameTest(template = "calamity_arena", batch = "mind_calamity_sword", timeoutTicks = 120)
    public static void theSweepHitsInFrontAndTheBlowFromAboveLeavesItOpen(GameTestHelper helper) {
        var boss = helper.spawnWithNoFreeWill(MindRegistry.CALAMITY.get(), new BlockPos(9, 7, 12));
        boss.setYRot(-90);
        boss.yBodyRot = -90;
        var front = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(12, 7, 12));
        var behind = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(5, 7, 12));
        front.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        front.setHealth(200);
        boss.beginForTest("sweep", front);
        for (int i = 0; i < 18; i++) boss.stepForTest();
        helper.runAfterDelay(1, () -> {
            helper.assertTrue(front.getHealth() < 200, "The sweep hit what was before it");
            helper.assertTrue(behind.getHealth() == behind.getMaxHealth(), "Not what was behind it");
            double thrown = front.getDeltaMovement().horizontalDistance();
            helper.assertTrue(thrown > 0.2 && thrown < 1.0, "Thrown back, but not far: " + thrown);
            boss.beginForTest("overhead", front);
            for (int i = 0; i <= 22; i++) boss.stepForTest();
            helper.assertTrue(boss.stuck(), "The blade stuck in the ground: " + boss.move());
            float before = boss.getHealth();
            boss.hurt(boss.damageSources().fellOutOfWorld(), 10);
            helper.assertTrue(Math.abs(before - boss.getHealth() - 15) < 0.01, "Open while stuck: " + (before - boss.getHealth()));
            boss.discard();
            front.discard();
            behind.discard();
            helper.succeed();
        });
    }

    @GameTest(template = "calamity_arena", batch = "mind_calamity_stomp", timeoutTicks = 60)
    public static void theStompThrowsBackWhatIsNear(GameTestHelper helper) {
        var boss = helper.spawnWithNoFreeWill(MindRegistry.CALAMITY.get(), new BlockPos(9, 7, 12));
        var near = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(12, 7, 12));
        near.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200);
        near.setHealth(200);
        boss.beginForTest("stomp", near);
        for (int i = 0; i <= 16; i++) boss.stepForTest();
        helper.assertTrue(near.getHealth() < 200 && near.getDeltaMovement().y > 0.2, "Hurt and thrown: " + near.getDeltaMovement());
        boss.discard();
        near.discard();
        helper.succeed();
    }

    @GameTest(template = "calamity_arena", batch = "mind_calamity_rockets", timeoutTicks = 60)
    public static void theSalvoComesDownOnTheMarks(GameTestHelper helper) {
        var level = helper.getLevel();
        var boss = helper.spawnWithNoFreeWill(MindRegistry.CALAMITY.get(), new BlockPos(9, 7, 12));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(22, 7, 12));
        target.setInvulnerable(true);
        boss.beginForTest("rockets", target);
        for (int i = 0; i <= 10; i++) boss.stepForTest();
        var rockets = level.getEntitiesOfClass(com.projectrebirth.hostile.MechRocketEntity.class, boss.getBoundingBox().inflate(32),
                projectile -> boss.getUUID().equals(projectile.owner()));
        helper.assertTrue(rockets.size() >= 3, "A salvo, a rocket for each mark: " + rockets.size());
        rockets.forEach(com.projectrebirth.hostile.MechRocketEntity::discard);
        boss.discard();
        target.discard();
        helper.succeed();
    }

    @GameTest(template = "calamity_arena", batch = "mind_calamity_phases", timeoutTicks = 80)
    public static void itLetsOutMachinesAndRaisesItsShieldByPhase(GameTestHelper helper) {
        var level = helper.getLevel();
        var boss = helper.spawn(MindRegistry.CALAMITY.get(), new BlockPos(9, 7, 12));
        // after its first tick, when its health is the configured one
        helper.runAfterDelay(2, () -> boss.setHealth(boss.getMaxHealth() * 0.6f));
        helper.runAfterDelay(22, () -> {
            var out = level.getEntitiesOfClass(com.projectrebirth.machinemind.MindRattlerEntity.class, boss.getBoundingBox().inflate(8),
                    unit -> unit != boss);
            helper.assertTrue(out.size() >= WastelandConfig.MIND_CALAMITY_DEPLOY.get(), "Phase II lets Rattlers out: " + out.size());
            // 2026-11-29, owner's change: one random machine instead of the drone, never a crab or a drone
            var machines = level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, boss.getBoundingBox().inflate(8),
                    unit -> unit != boss && com.projectrebirth.machinemind.MindCalamityEntity.deployPool().contains(unit.getType()));
            helper.assertTrue(machines.size() >= WastelandConfig.MIND_CALAMITY_DEPLOY.get() + 1, "Rattlers and a random machine: " + machines.size());
            helper.assertTrue(level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, boss.getBoundingBox().inflate(8),
                    unit -> unit.getType() == MindRegistry.DRONE.get() || unit.getType() == MindRegistry.SIEGE_CRAB.get()).isEmpty(),
                    "No drone and no crab from the hatch");
            machines.forEach(net.minecraft.world.entity.Entity::discard);
            boss.setHealth(boss.getMaxHealth() * 0.3f);
            helper.runAfterDelay(3, () -> {
                helper.assertTrue(boss.shielded(), "Phase III raises the shield");
                float before = boss.getHealth();
                boss.hurt(boss.damageSources().fellOutOfWorld(), 10);
                double taken = before - boss.getHealth();
                helper.assertTrue(Math.abs(taken - 10 * (1 - WastelandConfig.MIND_CALAMITY_SHIELD_BLOCK.get())) < 0.01, "The shield takes most of a blow: " + taken);
                level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class, boss.getBoundingBox().inflate(10)).forEach(net.minecraft.world.entity.Entity::discard);
                helper.succeed();
            });
        });
    }


    @GameTest(template = WIDE, batch = "mind_strider", timeoutTicks = 120)
    public static void theStriderFiresWhileFlanking(GameTestHelper helper) {
        var type = MindRegistry.RANGED.get(5).entity().get();
        var strider = helper.spawn(type, new BlockPos(8, 7, 11));
        var victim = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(18, 7, 11));
        victim.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(160);
        victim.setHealth(160);
        var origin = strider.position();
        var towards = victim.position().subtract(origin).normalize();
        strider.setTarget(victim);
        helper.succeedWhen(() -> {
            var hit = victim.getLastDamageSource();
            helper.assertTrue(hit != null && hit.getEntity() == strider, "The Strider fired");
            double offset = Math.abs(strider.position().subtract(origin).cross(towards).y);
            helper.assertTrue(offset > 0.6, "The Strider moved across the line to the target");
            strider.discard();
            victim.discard();
        });
    }

    @GameTest(template = WIDE, batch = "mind_gatling_sword", timeoutTicks = 80)
    public static void theGatlingUsesItsSwordAtCloseRange(GameTestHelper helper) {
        var heavy = helper.spawn(MindRegistry.RANGED.get(4).entity().get(), new BlockPos(10, 7, 10));
        var victim = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(12, 7, 10));
        heavy.setTarget(victim);
        helper.succeedWhen(() -> {
            var hit = victim.getLastDamageSource();
            helper.assertTrue(hit != null && hit.is(net.minecraft.world.damagesource.DamageTypes.MOB_ATTACK)
                    && hit.getEntity() == heavy, "The heavy uses its sword instead of a shot");
            heavy.discard();
            victim.discard();
        });
    }

    @GameTest(template = WIDE, batch = "mind_reaper_charge", timeoutTicks = 60)
    public static void theReaperTurnsAndChargesFromAcrossTheRoom(GameTestHelper helper) {
        var robot = helper.spawn(MindRegistry.REAPER.get(), new BlockPos(6, 7, 10));
        var target = helper.spawnWithNoFreeWill(EntityType.COW, new BlockPos(17, 7, 10));
        robot.setYRot(90);
        robot.yBodyRot = 90;
        robot.yHeadRot = 90;
        var origin = robot.position();
        robot.setTarget(target);
        helper.succeedWhen(() -> {
            var hit = target.getLastDamageSource();
            helper.assertTrue(hit != null && hit.getEntity() == robot, "The charge struck the target");
            helper.assertTrue(robot.position().distanceTo(origin) > 8 && robot.tickCount < 28, "The Reaper closed the gap quickly");
            helper.assertTrue(robot.getForward().dot(target.position().subtract(robot.position()).normalize()) > 0.5,
                    "The Reaper turned to face the target");
            robot.discard();
            target.discard();
        });
    }

    @GameTest(template = SMALL, batch = "mind_reaper", timeoutTicks = 100)
    public static void theReaperSweepsEnemiesOnBothSides(GameTestHelper helper) {
        var robot = helper.spawn(MindRegistry.REAPER.get(), new BlockPos(4, 2, 4));
        var left = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(2, 2, 4));
        var right = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(6, 2, 4));
        var health = left.getHealth();
        helper.succeedWhen(() -> {
            helper.assertTrue(left.getHealth() < health && right.getHealth() < health, "Both enemies were in the sweep");
            robot.discard();
            left.discard();
            right.discard();
        });
    }

    @GameTest(template = WIDE, batch = "mind_raid", timeoutTicks = 300)
    public static void raidersWaitForAnOccupiedBase(GameTestHelper helper) {
        var level = helper.getLevel();
        var computer = node(helper, new BlockPos(4, 7, 11));
        computer.setStage(level, 3);
        var one = helper.spawn(MindRegistry.RATTLER.get(), new BlockPos(8, 7, 10));
        var two = helper.spawn(MindRegistry.RATTLER.get(), new BlockPos(8, 7, 12));
        one.setNode(computer.nodeId());
        two.setNode(computer.nodeId());
        one.setNoAi(true);
        two.setNoAi(true);

        String faction = "Mind Raid Test";
        var server = level.getServer();
        var owner = GuardTurretGameTests.player(helper, net.minecraft.world.level.GameType.SPECTATOR);
        var base = helper.absolutePos(new BlockPos(20, 7, 11));
        owner.moveTo(base.getX() + 0.5, base.getY() + 1, base.getZ() + 0.5);
        com.projectrebirth.factions.FactionService.adminDisband(server, faction);
        helper.assertTrue(com.projectrebirth.factions.FactionService.create(owner, faction, net.minecraft.ChatFormatting.RED).success(),
                "Created a target faction");
        com.projectrebirth.factions.FactionService.addCore(owner, level, base);
        owner.setGameMode(net.minecraft.world.level.GameType.SPECTATOR);

        helper.runAfterDelay(35, () -> {
            helper.assertFalse(one.onRaid() || two.onRaid(), "The empty base never attracts the squad");
            owner.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
            helper.succeedWhen(() -> {
                helper.assertTrue(one.onRaid() && two.onRaid(), "A squad leaves for the occupied base: stage " + computer.stage() + ", active " + computer.active()
                        + ", player " + owner.position() + ", alive " + owner.isAlive() + ", creative " + owner.isCreative()
                        + ", base " + base + ", units " + computer.units(level, MindRegistry.RATTLER.get()));
                helper.assertTrue(com.projectrebirth.machinemind.MindRaids.warning(level, base) != 0, "The destination receives a warning");
                helper.assertTrue(level.getBlockState(base).isAir(), "The raid leaves the target blocks alone");
                com.projectrebirth.factions.FactionService.adminDisband(server, faction);
                server.getPlayerList().remove(owner);
                one.discard();
                two.discard();
                end(helper, computer);
            });
        });
    }

    @GameTest(template = WIDE, batch = "mind_raid_shelter", timeoutTicks = 300)
    public static void raidersGoToAnOccupiedShelter(GameTestHelper helper) {
        var level = helper.getLevel();
        var computer = node(helper, new BlockPos(4, 7, 11));
        computer.setStage(level, 3);
        var one = helper.spawn(MindRegistry.RATTLER.get(), new BlockPos(8, 7, 10));
        var two = helper.spawn(MindRegistry.RATTLER.get(), new BlockPos(8, 7, 12));
        one.setNode(computer.nodeId());
        two.setNode(computer.nodeId());
        one.setNoAi(true);
        two.setNoAi(true);
        // a sealed stone box of 5x5x5 with an air filtration unit in its middle
        for (int x = 18; x <= 22; x++) {
            for (int y = 7; y <= 11; y++) {
                for (int z = 9; z <= 13; z++) {
                    boolean shell = x == 18 || x == 22 || y == 7 || y == 11 || z == 9 || z == 13;
                    helper.setBlock(new BlockPos(x, y, z), shell ? net.minecraft.world.level.block.Blocks.STONE : net.minecraft.world.level.block.Blocks.AIR);
                }
            }
        }
        BlockPos unit = new BlockPos(20, 8, 11);
        helper.setBlock(unit, com.projectrebirth.shelter.ShelterRegistry.AIR_FILTRATION_UNIT.get());
        var server = level.getServer();
        var owner = GuardTurretGameTests.player(helper, net.minecraft.world.level.GameType.SURVIVAL);
        var shelter = helper.absolutePos(unit);
        owner.moveTo(shelter.getX() + 0.5, shelter.getY() + 4, shelter.getZ() + 0.5);
        owner.setInvulnerable(true);
        helper.runAfterDelay(2, () -> {
            var room = com.projectrebirth.shelter.Shelters.of(level).scanNow(shelter);
            helper.assertTrue(room != null && room.isSealed(), "The shelter is sealed");
            helper.succeedWhen(() -> {
                helper.assertTrue(one.onRaid() && two.onRaid(), "A squad leaves for the occupied shelter");
                helper.assertTrue(com.projectrebirth.machinemind.MindRaids.warning(level, shelter) != 0, "The shelter receives a warning");
                server.getPlayerList().remove(owner);
                one.discard();
                two.discard();
                end(helper, computer);
            });
        });
    }

    @GameTest(template = WIDE, batch = "mind_gate", timeoutTicks = 90)
    public static void aRobotOnlyOpensItsNodesGate(GameTestHelper helper) {
        var level = helper.getLevel();
        var computer = node(helper, new BlockPos(12, 7, 12));
        computer.setStage(level, 2);
        var gate = computer.plan(level).stream().filter(cell -> cell.state().is(MindRegistry.GATE.get())).findFirst().orElseThrow();
        var state = gate.state();
        level.setBlockAndUpdate(gate.pos(), state);
        BlockPos out = gate.pos().relative(net.minecraft.core.Direction.NORTH);
        var own = helper.spawn(MindRegistry.RATTLER.get(), helper.relativePos(out));
        own.setNode(computer.nodeId());
        own.setNoGravity(true);
        own.moveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
        own.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                .addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        com.projectrebirth.ProjectRebirth.id("gate_test_still"), -1,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        var extra = gate.pos().relative(net.minecraft.core.Direction.NORTH, 2);
        level.setBlockAndUpdate(extra, state);
        helper.succeedWhen(() -> {
            helper.assertTrue(level.getBlockState(gate.pos()).getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN), "The node gate opens: robot " + own.blockPosition() + ", gate " + gate.pos()
                            + ", node " + computer.getBlockPos() + ", robot alive " + own.isAlive());
            helper.assertFalse(level.getBlockState(extra).getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN), "The extra gate stays shut");
            own.discard();
            end(helper, computer);
        });
    }

    /** 2026-11-29, owner's change: the gateways are five gates wide, the one of the wall open above; a robot opens a whole gateway. */
    @GameTest(template = WIDE, batch = "mind_wide_gate", timeoutTicks = 90)
    public static void aRobotOpensTheWholeWideGateway(GameTestHelper helper) {
        var level = helper.getLevel();
        var computer = node(helper, new BlockPos(12, 7, 12));
        computer.setStage(level, 3);
        var gates = computer.gates(level);
        BlockPos center = computer.getBlockPos();
        int outer = gates.stream().mapToInt(pos -> Math.max(Math.abs(pos.getX() - center.getX()), Math.abs(pos.getZ() - center.getZ()))).max().orElse(0);
        var plan = computer.plan(level);
        for (BlockPos gate : gates) {
            int ring = Math.max(Math.abs(gate.getX() - center.getX()), Math.abs(gate.getZ() - center.getZ()));
            if (ring == outer) {
                for (int up = 1; up <= 6; up++) {
                    BlockPos above = gate.above(up);
                    helper.assertFalse(plan.stream().anyMatch(cell -> cell.pos().equals(above)), "Nothing over the gate of the wall: " + above);
                }
            }
        }
        // one gateway of the wall, laid in the world
        BlockPos first = gates.stream().filter(pos -> Math.max(Math.abs(pos.getX() - center.getX()), Math.abs(pos.getZ() - center.getZ())) == outer)
                .min(java.util.Comparator.comparingLong(BlockPos::asLong)).orElseThrow();
        var row = gates.stream().filter(pos -> pos.getY() == first.getY()
                && Math.max(Math.abs(pos.getX() - center.getX()), Math.abs(pos.getZ() - center.getZ())) == outer
                && (pos.getZ() == first.getZ() && Math.abs(pos.getX() - first.getX()) <= 4 || pos.getX() == first.getX() && Math.abs(pos.getZ() - first.getZ()) <= 4)).toList();
        helper.assertTrue(row.size() == 5, "A gateway is five gates wide: " + row.size());
        // wide machines are let out before these (two gateways of the wall)
        helper.assertTrue(computer.outerGates(level).size() == 10, "Ten gates of the wall: " + computer.outerGates(level).size());
        var state = plan.stream().filter(cell -> cell.pos().equals(first)).findFirst().orElseThrow().state();
        row.forEach(pos -> level.setBlockAndUpdate(pos, state));
        boolean alongX = row.stream().allMatch(pos -> pos.getZ() == first.getZ());
        BlockPos end = row.stream().min(java.util.Comparator.comparingInt(pos -> alongX ? pos.getX() : pos.getZ())).orElseThrow();
        // the robot stands on the inner side: the wall lies past the edge of the floor, and outside it the robot may be in a chunk
        // where entities do not tick (it failed so on CI when the floor began at a chunk border)
        net.minecraft.core.Direction inward = alongX
                ? (center.getZ() > end.getZ() ? net.minecraft.core.Direction.SOUTH : net.minecraft.core.Direction.NORTH)
                : (center.getX() > end.getX() ? net.minecraft.core.Direction.EAST : net.minecraft.core.Direction.WEST);
        BlockPos out = end.relative(inward);
        if (level.getBlockState(out).isSolid()) {
            out = end.relative(inward.getOpposite());
        }
        var own = helper.spawn(MindRegistry.RATTLER.get(), helper.relativePos(out));
        own.setNode(computer.nodeId());
        own.setNoAi(false);
        own.moveTo(out.getX() + 0.5, out.getY(), out.getZ() + 0.5);
        own.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)
                .addPermanentModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                        com.projectrebirth.ProjectRebirth.id("wide_gate_test_still"), -1,
                        net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        helper.succeedWhen(() -> {
            for (BlockPos pos : row) {
                helper.assertTrue(level.getBlockState(pos).getValue(net.minecraft.world.level.block.FenceGateBlock.OPEN), "Every gate of the gateway opens: " + pos);
            }
            own.discard();
            end(helper, computer);
        });
    }

    @GameTest(template = SMALL)
    public static void theFiveStagesComeFromData(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        List<MindStage> stages = MindStage.upTo(level.registryAccess(), 5);
        helper.assertTrue(stages.size() == 5, "Five stages: " + stages.size());
        BlockPos at = helper.absolutePos(new BlockPos(4, 2, 4));
        int last = 0;
        for (int stage = 1; stage <= 5; stage++) {
            List<MindBase.Cell> plan = MindBase.plan(level, at, net.minecraft.core.Direction.NORTH, stage);
            helper.assertTrue(plan.size() > last, "The base grows with stage " + stage + ": " + plan.size());
            last = plan.size();
            // nothing of the plan lies in the box of a module but its own block, or the box would never fill
            for (MindBase.Cell cell : plan) {
                for (BlockPos part : MindModule.COMPUTER.box(at, MindModule.tier(stage))) {
                    helper.assertFalse(part.equals(cell.pos()), "The box of the computer is free at stage " + stage);
                }
                if (cell.state().getBlock() instanceof com.projectrebirth.machinemind.MindModuleBlock module) {
                    for (BlockPos part : module.module().box(cell.pos(), 1)) {
                        helper.assertTrue(part.equals(cell.pos()) || plan.stream().noneMatch(other -> other.pos().equals(part)),
                                "The box of " + module.module().getSerializedName() + " is free at stage " + stage);
                    }
                }
            }
            helper.assertTrue(MindBase.plan(level, at, net.minecraft.core.Direction.EAST, stage).size() == plan.size(), "Turned with the computer");
        }
        helper.succeed();
    }

    @GameTest(template = SMALL)
    public static void nodesWakeWithinTheLimitOfLivingAndAreKept(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MindNodes nodes = new MindNodes();
        UUID a = UUID.randomUUID(), b = UUID.randomUUID(), c = UUID.randomUUID();
        helper.assertTrue(nodes.wake(a, level, BlockPos.ZERO, 1, 2, false) && nodes.wake(b, level, new BlockPos(500, 64, 0), 1, 2, false), "Two wake");
        helper.assertFalse(nodes.wake(c, level, BlockPos.ZERO, 1, 2, false), "The third does not");
        helper.assertTrue(nodes.byId(c) == null, "A sleeping one is not in the list");
        nodes.update(a, 3, false);
        helper.assertTrue(nodes.living() == 1, "A destroyed one frees its place");
        helper.assertTrue(nodes.wake(c, level, BlockPos.ZERO, 1, 2, false), "One wakes in the place of a destroyed one");
        helper.assertFalse(nodes.wake(a, level, BlockPos.ZERO, 1, 2, false), "A destroyed one does not wake again");
        UUID d = UUID.randomUUID();
        helper.assertFalse(nodes.wake(d, level, BlockPos.ZERO, 1, 2, false), "Two living: a fourth sleeps");
        helper.assertTrue(nodes.wake(d, level, BlockPos.ZERO, 1, 2, true), "Over the limit only by the command");
        nodes.forget(d);
        // the list of the world: with as many living as may be, no base of a node is generated
        MindNodes world = MindNodes.get(level.getServer());
        List<UUID> extra = new java.util.ArrayList<>();
        for (int i = 0; i < WastelandConfig.MIND_MAX_NODES.get(); i++) {
            UUID id = UUID.randomUUID();
            extra.add(id);
            world.wake(id, level, BlockPos.ZERO, 1, 0, true);
        }
        boolean room = StructureSwitches.room(StructureSwitches.MIND);
        extra.forEach(world::forget);
        helper.assertFalse(room, "No new base while as many nodes live as may");
        helper.assertTrue(StructureSwitches.room(StructureSwitches.LAB), "Other structures are not held back");
        MindNodes copy = MindNodes.load(nodes.save(new CompoundTag(), level.registryAccess()), level.registryAccess());
        helper.assertTrue(copy.all().size() == 3 && !copy.alive(a) && copy.byId(a).stage() == 3 && copy.byNumber(2).id().equals(b), "Kept with the world");
        helper.assertTrue(copy.near(level, 490, 0, 32).size() == 1 && copy.near(level, 0, 0, 32).size() == 1, "Only the living are seen, within range");
        // owner's change: no distance of its own, only the safe area of every structure
        int radius = com.projectrebirth.config.RebirthConfig.STRUCTURES_SAFE_RADIUS.get();
        helper.assertFalse(StructureSwitches.outsideSafeArea(StructureSwitches.MIND, 0, 0), "No node at the middle of the world");
        helper.assertTrue(StructureSwitches.outsideSafeArea(StructureSwitches.MIND, radius / 16 + 1, 0), "Just beyond the safe area there may be");
        helper.succeed();
    }

    @GameTest(template = WIDE, batch = "mind_rule")
    public static void theGameRuleAndTheStageOfTheWastelandHoldItBack(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        var server = level.getServer();
        var on = server.getGameRules().getRule(RebirthGameRules.MACHINE_MIND);
        var max = server.getGameRules().getRule(RebirthGameRules.MACHINE_MIND_MAX_STAGE);
        boolean before = on.get();
        int maxBefore = max.get();
        MindComputerBlockEntity computer = node(helper, new BlockPos(12, 7, 12));
        try {
            on.set(true, server);
            helper.assertTrue(computer.active(), "A node wakes");
            helper.assertTrue(MindComputerBlockEntity.cap(level) == Math.min(Wasteland.stage(level) + WastelandConfig.MIND_AHEAD.get(), maxBefore), "A stage above the Wasteland");
            max.set(1, server);
            helper.assertTrue(MindComputerBlockEntity.cap(level) == 1, "And no higher than the rule");
            computer.catchUp(level, 30L * DAY);
            helper.assertTrue(computer.stage() == 1, "It stays at its cap");
            on.set(false, server);
            helper.assertFalse(computer.active(), "The rule puts it to sleep");
            helper.assertFalse(MindDamage.hit(level, computer.getBlockPos(), 10.0f), "A sleeping one is an ordinary block");
        } finally {
            on.set(before, server);
            max.set(maxBefore, server);
            end(helper, computer);
        }
        helper.succeed();
    }

    @GameTest(template = WIDE, batch = "mind_catch_up")
    public static void theTimeWithoutPlayersIsMadeUpFor(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MindComputerBlockEntity computer = node(helper, new BlockPos(12, 7, 12));
        int all = computer.lookAll(level);
        helper.assertTrue(all > 10, "The base is missing at first: " + all);
        computer.catchUp(level, 60L * 5L);
        helper.assertTrue(computer.missing() == all - 5, "A short time builds a few blocks: " + computer.missing());
        // the line stands at the least: its module is the node's
        computer.catchUp(level, DAY);
        helper.assertTrue(computer.lookAll(level) == 0, "A day builds the rest: " + computer.missing());
        MindModuleBlockEntity line = (MindModuleBlockEntity) level.getBlockEntity(computer.getBlockPos().offset(0, 0, 6));
        helper.assertTrue(line != null && line.active() && line.computer() == computer, "The assembly line belongs to the node");
        int drones = computer.units(level, MindRegistry.DRONE.get());
        int droneCap = computer.productions(level).stream().filter(p -> p.entity() == MindRegistry.DRONE.get())
                .mapToInt(MindStage.Production::cap).findFirst().orElse(-1);
        helper.assertTrue(drones == droneCap, "Its drones, no more than the cap: " + drones + " of " + droneCap);
        // owner's change: it grows by points; the blocks its drones would have mined count, the rest comes from kills
        // (a day of mining may already be enough for stage II, whose threshold is set in the config)
        int minedPerDay = (int) (DAY / 100L) / Math.max(1, WastelandConfig.MIND_BLOCK_WORTH.get()) * WastelandConfig.MIND_POINTS_BLOCK.get();
        int expected = minedPerDay >= MindComputerBlockEntity.needed(1) ? Math.min(2, MindComputerBlockEntity.cap(level)) : 1;
        helper.assertTrue(computer.stage() == expected && (computer.stage() > 1 || computer.points() > 0),
                "Mining counted: stage " + computer.stage() + ", points " + computer.points());
        if (computer.stage() == 1) {
            computer.addPoints(computer.needed());
            computer.catchUp(level, 60L);
        }
        helper.assertTrue(computer.stage() == Math.min(2, MindComputerBlockEntity.cap(level)), "Then it is stage II");
        helper.assertTrue(MindNodes.get(level.getServer()).byId(computer.nodeId()).stage() == computer.stage(), "The list knows");
        end(helper, computer);
        helper.succeed();
    }

    @GameTest(template = WIDE, batch = "mind_build", timeoutTicks = 900)
    public static void dronesBuildAndPutBackWhatIsBroken(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MindComputerBlockEntity computer = node(helper, new BlockPos(12, 7, 12));
        computer.catchUp(level, DAY / 2);
        helper.assertTrue(computer.lookAll(level) == 0, "The base stands: " + computer.missing());
        BlockPos cable = computer.getBlockPos().offset(0, 0, 3);
        helper.assertTrue(level.getBlockState(cable).is(MindRegistry.CABLE.get()), "Its cables");
        level.removeBlock(cable, false);
        int before = computer.resources();
        boolean[] done = {false};
        helper.onEachTick(() -> {
            if (!done[0] && level.getBlockState(cable).is(MindRegistry.CABLE.get())) {
                done[0] = true;
                helper.assertTrue(computer.units(level, MindRegistry.DRONE.get()) > 0, "By a drone");
                end(helper, computer);
                helper.succeed();
            }
        });
        helper.runAfterDelay(880, () -> {
            if (!done[0]) {
                String state = "drones " + computer.units(level, MindRegistry.DRONE.get()) + ", missing " + computer.missing() + ", resources " + before + " to " + computer.resources();
                end(helper, computer);
                helper.fail("The cable was not put back: " + state);
            }
        });
    }

    @GameTest(template = WIDE, batch = "mind_land")
    public static void nothingOfPlayersIsBuiltOver(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MindComputerBlockEntity computer = node(helper, new BlockPos(12, 7, 12));
        BlockPos wall = computer.getBlockPos().offset(0, 0, 3), chest = computer.getBlockPos().offset(0, 0, 4);
        level.setBlockAndUpdate(wall, Blocks.OAK_PLANKS.defaultBlockState());
        level.setBlockAndUpdate(chest, Blocks.CHEST.defaultBlockState());
        computer.catchUp(level, DAY);
        helper.assertTrue(level.getBlockState(wall).is(Blocks.OAK_PLANKS) && level.getBlockState(chest).is(Blocks.CHEST), "Planks and a chest stay");
        // what drones take: a natural tree and flat stone, not a house
        BlockPos floor = helper.absolutePos(new BlockPos(19, 7, 14));
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-1, 0, -1), floor.offset(1, 2, 1))) {
            level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
        }
        helper.assertTrue(MindDroneEntity.isResource(level, floor.above(2)), "Stone in the ground");
        helper.assertFalse(MindDroneEntity.isResource(level, floor.offset(1, 2, 0)), "Not the edge of a wall");
        BlockPos log = helper.absolutePos(new BlockPos(3, 7, 12));
        level.setBlockAndUpdate(log, Blocks.OAK_LOG.defaultBlockState());
        helper.assertFalse(MindDroneEntity.isResource(level, log), "Not a log without leaves (a house)");
        level.setBlockAndUpdate(log.above(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true));
        helper.assertFalse(MindDroneEntity.isResource(level, log), "Nor with leaves a player put");
        level.setBlockAndUpdate(log.above(), Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, false));
        helper.assertTrue(MindDroneEntity.isResource(level, log), "A natural tree");
        for (BlockPos pos : BlockPos.betweenClosed(floor.offset(-1, 0, -1), floor.offset(1, 2, 1))) {
            level.removeBlock(pos, false);
        }
        level.removeBlock(log.above(), false);
        level.removeBlock(log, false);
        level.removeBlock(wall, false);
        level.removeBlock(chest, false);
        end(helper, computer);
        helper.succeed();
    }

    /** Owner's change: a kill by a machine of a node earns that node points; machines of the mind earn nothing for one another. */
    @GameTest(template = WIDE, batch = "mind_points")
    public static void killsEarnTheNodePoints(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MindComputerBlockEntity computer = node(helper, new BlockPos(12, 7, 12));
        BlockPos pos = computer.getBlockPos();
        int before = computer.points();
        MindRattlerEntity rattler = MindRegistry.RATTLER.get().spawn(level, pos.offset(4, 1, 0), MobSpawnType.EVENT);
        rattler.setNode(computer.nodeId());
        var pig = EntityType.PIG.spawn(level, pos.offset(6, 1, 0), MobSpawnType.EVENT);
        pig.hurt(level.damageSources().mobAttack(rattler), 1000.0f);
        helper.assertTrue(computer.points() == before + WastelandConfig.MIND_POINTS_MOB.get(), "A creature killed by its machine: " + computer.points());
        MindDroneEntity drone = MindRegistry.DRONE.get().spawn(level, pos.offset(-4, 3, 0), MobSpawnType.EVENT);
        drone.hurt(level.damageSources().mobAttack(rattler), 1000.0f);
        helper.assertTrue(computer.points() == before + WastelandConfig.MIND_POINTS_MOB.get(), "Nothing for a machine of the mind");
        var cow = EntityType.COW.spawn(level, pos.offset(6, 1, 2), MobSpawnType.EVENT);
        cow.hurt(level.damageSources().generic(), 1000.0f);
        helper.assertTrue(computer.points() == before + WastelandConfig.MIND_POINTS_MOB.get(), "Nothing for a death it had no part in");
        rattler.discard();
        end(helper, computer);
        helper.succeed();
    }

    /** A node of a world from before kept the time it had grown; it now keeps the same share of the points. */
    @GameTest(template = WIDE, batch = "mind_points_old")
    public static void anOldNodeKeepsItsShareOfGrowth(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MindComputerBlockEntity computer = node(helper, new BlockPos(12, 7, 12));
        var tag = computer.saveWithoutMetadata(level.registryAccess());
        tag.remove("points");
        tag.putLong("grown", Math.round(2.5 * DAY) / 2);
        tag.putLong("delay", 0L);
        MindComputerBlockEntity copy = new MindComputerBlockEntity(computer.getBlockPos(), computer.getBlockState());
        copy.loadWithComponents(tag, level.registryAccess());
        int half = MindComputerBlockEntity.needed(copy.stage()) / 2;
        helper.assertTrue(Math.abs(copy.points() - half) <= 1, "Half the days, half the points: " + copy.points() + " of " + copy.needed());
        end(helper, computer);
        helper.succeed();
    }

    /** Owner's report: the heavy's shots came out of the hand with the blade. Its gatling is on the right arm. */
    @GameTest(template = WIDE, batch = "mind_gatling_muzzle")
    public static void theHeavyFiresFromItsGatling(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MindRangedEntity heavy = MindRegistry.RANGED.get(MindRangedKind.GATLING.ordinal()).entity().get().spawn(level, helper.absolutePos(new BlockPos(12, 2, 12)), MobSpawnType.EVENT);
        heavy.setYRot(0.0f);
        heavy.yBodyRot = 0.0f;
        // facing south (+Z) its right is west (-X)
        var muzzle = heavy.gunMuzzle().subtract(heavy.position());
        helper.assertTrue(muzzle.x < -0.5 && muzzle.z > 1.0, "Right and ahead, at the barrels: " + muzzle);
        heavy.discard();
        helper.succeed();
    }

    @GameTest(template = WIDE, batch = "mind_damage")
    public static void damageSetsTheNodeBackAndEndsIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MindComputerBlockEntity computer = node(helper, new BlockPos(12, 7, 12));
        computer.catchUp(level, DAY / 2);
        BlockPos pos = computer.getBlockPos();
        computer.addPoints(computer.needed() - 1 - computer.points());
        int points = computer.points();
        // a drone, a module of the factory: points are lost
        MindDroneEntity drone = level.getEntitiesOfClass(MindDroneEntity.class, new AABB(pos).inflate(40)).get(0);
        drone.hurt(level.damageSources().generic(), 1000.0f);
        helper.assertTrue(computer.points() == Math.max(0, points - WastelandConfig.MIND_DRONE_PENALTY.get()), "A lost drone costs points: " + computer.points());
        BlockPos linePos = pos.offset(0, 0, 6);
        MindModuleBlockEntity line = (MindModuleBlockEntity) level.getBlockEntity(linePos);
        line.serverTick(level, linePos);
        level.setBlockAndUpdate(linePos.offset(1, 0, 0), MindRegistry.PART.get().defaultBlockState());
        helper.assertTrue(MindPartBlock.owner(level, linePos.offset(1, 0, 0), null) == line, "Its box is the module");
        helper.assertTrue(MindDamage.hit(level, linePos.offset(1, 0, 0), 10.0f) && line.strength() == line.maxStrength() - 10.0f, "A hit on the box hurts it");
        points = computer.points();
        line.damage(level, 10_000.0f);
        helper.assertTrue(level.isEmptyBlock(linePos) && level.isEmptyBlock(linePos.offset(1, 0, 0)), "A broken module is gone with its box");
        helper.assertTrue(computer.points() == Math.max(0, points - WastelandConfig.MIND_MODULE_PENALTY.get()), "And costs more: " + computer.points());
        computer.lookAll(level);
        helper.assertTrue(computer.missing() > 0, "To be built again");
        // the two scales of the computer
        float structure = computer.structure();
        MindDamage.hit(level, pos, structure - 10.0f);
        helper.assertTrue(computer.core() == computer.maxCore() && Math.abs(computer.structure() - 10.0f) < 0.01f, "First the structure");
        MindDamage.hit(level, pos, 30.0f);
        helper.assertTrue(computer.structure() == 0.0f && Math.abs(computer.core() - (computer.maxCore() - 20.0f)) < 0.01f, "Then the core");
        // kept over a save
        MindComputerBlockEntity copy = new MindComputerBlockEntity(pos, computer.getBlockState());
        copy.loadWithComponents(computer.saveWithoutMetadata(level.registryAccess()), level.registryAccess());
        helper.assertTrue(copy.nodeId().equals(computer.nodeId()) && copy.core() == computer.core() && copy.stage() == computer.stage()
                && copy.points() == computer.points(), "Kept over a save");
        MindDroneEntity last = MindRegistry.DRONE.get().spawn(level, pos.above(3), MobSpawnType.EVENT);
        last.setNode(computer.nodeId());
        UUID id = computer.nodeId();
        MindDamage.hit(level, pos, 10_000.0f);
        helper.assertTrue(level.getBlockState(pos).is(MindRegistry.WRECK.get()), "The computer is a wreck");
        helper.assertFalse(last.isAlive(), "Its machines go dead");
        helper.assertFalse(MindNodes.get(level.getServer()).alive(id), "The node is over");
        helper.assertTrue(level.getEntitiesOfClass(ItemEntity.class, new AABB(pos).inflate(6)).stream().anyMatch(e -> e.getItem().is(MindRegistry.CHIP.get())), "A mind chip");
        level.removeBlock(pos, false);
        end(helper, computer);
        helper.succeed();
    }

    @GameTest(template = WIDE, batch = "mind_tnt")
    public static void anExplosionHurtsButDoesNotBreakIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MindComputerBlockEntity computer = node(helper, new BlockPos(12, 7, 12));
        BlockPos pos = computer.getBlockPos();
        float before = computer.structure();
        level.explode(null, pos.getX() + 1.5, pos.getY() + 0.5, pos.getZ() + 0.5, 4.0f, Level.ExplosionInteraction.BLOCK);
        helper.assertTrue(level.getBlockEntity(pos) == computer && computer.structure() <= before - WastelandConfig.MIND_EXPLOSION_DAMAGE.get() + 0.01
                && computer.structure() >= before - WastelandConfig.MIND_EXPLOSION_DAMAGE.get() * 2.0, "Hurt once: " + before + " to " + computer.structure());
        helper.assertTrue(Snapshot.mindNodes(level, pos.getX() >> 4, pos.getZ() >> 4, 2).size() == 1, "Seen by the monitoring station and the sensors");
        for (BlockPos at : BlockPos.betweenClosed(pos.offset(-5, -1, -5), pos.offset(5, -1, 5))) {
            if (level.isEmptyBlock(at)) {
                level.setBlockAndUpdate(at, Blocks.STONE.defaultBlockState());
            }
        }
        end(helper, computer);
        helper.succeed();
    }

    @GameTest(template = SMALL)
    public static void wanderersAndMachinesFightDrones(GameTestHelper helper) {
        var drone = helper.spawnWithNoFreeWill(MindRegistry.DRONE.get(), new BlockPos(4, 3, 4));
        helper.assertTrue(com.projectrebirth.wanderers.WandererEntity.isFoe(drone), "A foe of the wanderers");
        helper.assertTrue(drone instanceof net.minecraft.world.entity.monster.Enemy && EntityType.getKey(drone.getType()).getPath().equals("mind_drone"), "A monster for the garrison");
        drone.discard();
        helper.succeed();
    }
}
