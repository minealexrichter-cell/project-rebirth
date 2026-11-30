package com.projectrebirth.gametest;

import java.util.Map;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.hostile.HostileRegistry;
import com.projectrebirth.powerarmor.ArmorAbility;
import com.projectrebirth.powerarmor.ArmorVariant;
import com.projectrebirth.powerarmor.PowerArmorEntity;
import com.projectrebirth.powerarmor.PowerArmorRegistry;
import com.projectrebirth.weapons.AmmoKind;
import com.projectrebirth.weapons.ProtectionClass;
import com.projectrebirth.weapons.WeaponDefinition;
import com.projectrebirth.weapons.WeaponDefinition.FireMethod;
import com.projectrebirth.weapons.WeaponDefinition.Param;
import com.projectrebirth.weapons.WeaponItem;
import com.projectrebirth.weapons.WeaponMount;
import com.projectrebirth.weapons.WeaponProjectile;
import com.projectrebirth.weapons.WeaponRegistry;
import com.projectrebirth.weapons.Weapons;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.ChatFormatting;
import net.minecraft.server.MinecraftServer;
import com.projectrebirth.factions.FactionBlocks;
import com.projectrebirth.factions.FactionService;
import com.projectrebirth.weapons.WeaponWreck;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.10.0, block A: the base of the arsenal. The ways of firing are tried with the assault rifle and its config numbers
 * (by default 6 damage, 30 rounds, 3 ticks between shots, 50 ticks to reload; the numbers are read from the config), fired another way through a test definition of the
 * test player; the guns of 1.2 themselves are checked unchanged by WeaponGameTests. Run with
 * {@code .\gradlew runGameTestServer -PgameTests=projectrebirth_arsenal}.
 */
@GameTestHolder(PlanTests.ARSENAL)
@PrefixGameTestTemplate(false)
public class ArsenalGameTests {
    private static final String SMALL = "floor_5x5";
    private static final String WIDE = "floor_9x9";
    private static final BlockPos SEAT = new BlockPos(1, 2, 4);
    private static float rifleDamage() {
        return RebirthConfig.weapon("assault_rifle").damage().get().floatValue();
    }
    private static final float EPSILON = 0.01f;

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    /** A pilot of a working combat armor holding an assault rifle with the given rounds, firing it the given way. */
    private static ServerPlayer pilot(GameTestHelper helper, BlockPos seat, int rounds, WeaponDefinition definition) {
        ServerPlayer pilot = player(helper);
        PowerArmorEntity armor = helper.spawn(PowerArmorRegistry.POWER_ARMOR.get(), seat);
        armor.setVariant(ArmorVariant.COMBAT);
        pilot.startRiding(armor, true);
        ArmorAbility.sync(pilot);
        hold(pilot, WeaponRegistry.ASSAULT_RIFLE.get(), rounds);
        if (definition != null) {
            Weapons.setTestDefinition(pilot, definition);
        }
        return pilot;
    }

    private static void hold(ServerPlayer player, Item weapon, int rounds) {
        ItemStack stack = new ItemStack(weapon);
        Weapons.setAmmo(stack, rounds);
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, stack);
    }

    private static Holder<Item> holder(Item item) {
        return BuiltInRegistries.ITEM.wrapAsHolder(item);
    }

    private static WeaponDefinition rifle(WeaponDefinition.FireMode mode) {
        return WeaponDefinition.simple(holder(WeaponRegistry.ASSAULT_RIFLE_AMMO.get()), mode, WeaponDefinition.ReloadMode.MAGAZINE, false);
    }

    private static WeaponDefinition way(FireMethod method, Map<String, Float> params) {
        return rifle(WeaponDefinition.FireMode.SEMI_AUTOMATIC).withMethod(method, params);
    }

    /** The rifle with armor-piercing rounds (iron nuggets play them here). */
    private static WeaponDefinition withPiercing() {
        return rifle(WeaponDefinition.FireMode.SEMI_AUTOMATIC).withVariants(Map.of(AmmoKind.ARMOR_PIERCING, holder(Items.IRON_NUGGET)));
    }

    private static Mob villager(GameTestHelper helper, BlockPos at) {
        // a villager has no armor points of its own, so the damage dealt is the damage taken
        return helper.spawnWithNoFreeWill(EntityType.VILLAGER, at);
    }

    private static void aimAt(ServerPlayer pilot, Entity target) {
        pilot.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
    }

    private static PowerArmorEntity armorOf(ServerPlayer pilot) {
        return (PowerArmorEntity) pilot.getVehicle();
    }

    private static void done(GameTestHelper helper, ServerPlayer... players) {
        for (ServerPlayer player : players) {
            Weapons.clearTestDefinition(player);
        }
        helper.succeed();
    }

    // ---------------------------------------------------------------- protection classes

    @GameTest(template = SMALL)
    public static void protectionClassesComeFromEntityTags(GameTestHelper helper) {
        helper.assertTrue(ProtectionClass.of(villager(helper, new BlockPos(3, 2, 3))) == ProtectionClass.LIVING, "A villager is living");
        helper.assertTrue(ProtectionClass.of(helper.spawn(HostileRegistry.BRUTE.get(), new BlockPos(1, 2, 3))) == ProtectionClass.ARMORED_LIVING,
                "The brute is armored living");
        helper.assertTrue(ProtectionClass.of(helper.spawn(HostileRegistry.PATROL_ROBOT.get(), new BlockPos(3, 2, 1))) == ProtectionClass.MACHINE,
                "A patrol robot is a machine");
        helper.assertTrue(ProtectionClass.of(helper.spawn(HostileRegistry.MECH.get(), new BlockPos(2, 2, 2))) == ProtectionClass.HEAVY_MACHINE,
                "A mech is a heavy machine");
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 0, null);
        helper.assertTrue(ProtectionClass.of(armorOf(pilot)) == ProtectionClass.ARMORED_LIVING, "Power armor is armored living");
        helper.assertTrue(ProtectionClass.of(pilot) == ProtectionClass.ARMORED_LIVING, "So is its pilot");
        helper.assertTrue(ProtectionClass.of(player(helper)) == ProtectionClass.LIVING, "A player on foot is living");
        // every listed entity exists (a wrong id would leave the tag short)
        int[] expected = {0, 4, 23, 5};
        for (ProtectionClass protection : ProtectionClass.values()) {
            if (protection == ProtectionClass.LIVING) {
                continue;
            }
            int size = BuiltInRegistries.ENTITY_TYPE.getTag(protection.tag()).map(tag -> tag.size()).orElse(0);
            helper.assertTrue(size == expected[protection.ordinal()], protection.id + ": " + size + " entities, expected " + expected[protection.ordinal()]);
        }
        String[] heavy = {"mind_strider", "mind_siege_crab", "mind_calamity", "guard_mech"};
        for (String id : heavy) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.get(com.projectrebirth.ProjectRebirth.id(id));
            helper.assertTrue(type.is(ProtectionClass.HEAVY_MACHINE.tag()), id + " is a heavy machine");
        }
        done(helper);
    }

    @GameTest(template = SMALL)
    public static void theGunsOf12DoTheSameToEveryClass(GameTestHelper helper) {
        for (String gun : new String[] {"assault_rifle", "battle_rifle", "combat_shotgun"}) {
            for (ProtectionClass protection : ProtectionClass.values()) {
                helper.assertTrue(Math.abs(Weapons.versus(gun, AmmoKind.STANDARD, protection) - 1.0f) < EPSILON,
                        gun + " with standard rounds against " + protection.id + " must stay 1");
            }
        }
        helper.assertTrue(Weapons.versus("assault_rifle", AmmoKind.ARMOR_PIERCING, ProtectionClass.MACHINE) > 1.0f, "Armor-piercing is better against machines");
        helper.assertTrue(Weapons.versus("assault_rifle", AmmoKind.ARMOR_PIERCING, ProtectionClass.LIVING) < 1.0f, "and weaker against the living");
        helper.assertTrue(Weapons.versus("assault_rifle", AmmoKind.INCENDIARY, ProtectionClass.LIVING)
                > Weapons.versus("assault_rifle", AmmoKind.INCENDIARY, ProtectionClass.MACHINE), "Incendiary: the living burn, machines do not");
        helper.assertTrue(Weapons.versus("assault_rifle", AmmoKind.EMP, ProtectionClass.MACHINE)
                > 3.0f * Weapons.versus("assault_rifle", AmmoKind.EMP, ProtectionClass.LIVING), "EMP is for machines");
        done(helper);
    }

    @GameTest(template = WIDE)
    public static void theKindOfRoundsInTheMagazineSetsTheDamage(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, SEAT, 5, withPiercing());
        Mob target = villager(helper, new BlockPos(4, 2, 4));
        Weapons.setLoadedKind(pilot.getMainHandItem(), AmmoKind.ARMOR_PIERCING);
        aimAt(pilot, target);
        Weapons.Shot shot = Weapons.pressTrigger(pilot);
        float expected = rifleDamage() * Weapons.versus("assault_rifle", AmmoKind.ARMOR_PIERCING, ProtectionClass.LIVING);
        helper.assertTrue(shot != null && shot.hits() == 1 && Math.abs(shot.damage() - expected) < EPSILON,
                "Armor-piercing on a villager: " + expected + ", got " + shot);
        helper.assertTrue(Math.abs(target.getMaxHealth() - target.getHealth() - expected) < EPSILON, "The villager took exactly that");
        done(helper, pilot);
    }

    // ---------------------------------------------------------------- kinds of rounds

    @GameTest(template = SMALL, timeoutTicks = 120)
    public static void anotherKindIsChosenAndReloadedAndTheRestComesBack(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 10, withPiercing());
        ItemStack gun = pilot.getMainHandItem();
        helper.assertTrue(Weapons.loadedKind(gun) == AmmoKind.STANDARD, "A magazine of 1.9 holds standard rounds");
        pilot.getInventory().add(new ItemStack(Items.IRON_NUGGET, 20));
        helper.assertTrue(Weapons.cycleAmmo(pilot) == AmmoKind.ARMOR_PIERCING, "Alt+R chooses armor-piercing");
        helper.assertTrue(Weapons.loadedKind(gun) == AmmoKind.STANDARD, "Choosing changes nothing in the magazine yet");
        helper.assertTrue(Weapons.startReload(pilot), "The reload starts though the magazine is not empty");
        int reload = RebirthConfig.weapon("assault_rifle").reloadTicks().get();
        helper.runAfterDelay(reload + 1, () -> {
            Weapons.tick(pilot);
            helper.assertTrue(Weapons.loadedKind(gun) == AmmoKind.ARMOR_PIERCING, "Armor-piercing rounds are in");
            helper.assertTrue(Weapons.ammoIn(gun) == 20, "All 20 nuggets went in, got " + Weapons.ammoIn(gun));
            helper.assertTrue(pilot.getInventory().countItem(Items.IRON_NUGGET) == 0, "None left");
            helper.assertTrue(pilot.getInventory().countItem(WeaponRegistry.ASSAULT_RIFLE_AMMO.get()) == 10,
                    "The 10 standard rounds came back, got " + pilot.getInventory().countItem(WeaponRegistry.ASSAULT_RIFLE_AMMO.get()));
            helper.assertTrue(Weapons.cycleAmmo(pilot) == AmmoKind.STANDARD, "And round again to standard");
            done(helper, pilot);
        });
    }

    @GameTest(template = SMALL)
    public static void aWeaponWithoutKindsAndAPilotWithoutRoundsCannotChoose(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 10, rifle(WeaponDefinition.FireMode.AUTOMATIC));
        helper.assertTrue(Weapons.cycleAmmo(pilot) == null, "A rifle without other kinds has nothing to choose");
        Weapons.setTestDefinition(pilot, withPiercing());
        Weapons.cycleAmmo(pilot);
        helper.assertFalse(Weapons.startReload(pilot), "No armor-piercing rounds in the inventory: no reload");
        helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 10, "The magazine is untouched");
        ServerPlayer walker = player(helper);
        hold(walker, WeaponRegistry.ASSAULT_RIFLE.get(), 3);
        Weapons.setTestDefinition(walker, withPiercing());
        helper.assertTrue(Weapons.cycleAmmo(walker) == null, "Outside the armor nothing is chosen");
        done(helper, pilot, walker);
    }

    // ---------------------------------------------------------------- mounts

    @GameTest(template = SMALL)
    public static void theSwapKeyMovesWeaponsBetweenHandsAndMounts(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 7, null);
        PowerArmorEntity armor = armorOf(pilot);
        helper.assertTrue(Weapons.swapMount(pilot), "With empty mounts the rifle is hung up");
        helper.assertTrue(pilot.getMainHandItem().isEmpty(), "The hands are empty");
        helper.assertTrue(armor.mountedWeapon(WeaponMount.BACK).is(WeaponRegistry.ASSAULT_RIFLE.get()), "It hangs on the back");
        helper.assertTrue(Weapons.swapMount(pilot), "An empty hand takes it again");
        helper.assertTrue(pilot.getMainHandItem().is(WeaponRegistry.ASSAULT_RIFLE.get()) && Weapons.ammoIn(pilot.getMainHandItem()) == 7,
                "The same rifle with its 7 rounds");
        helper.assertTrue(armor.mountedWeapon(WeaponMount.BACK).isEmpty(), "The back is free");
        ItemStack shotgun = new ItemStack(WeaponRegistry.COMBAT_SHOTGUN.get());
        Weapons.setAmmo(shotgun, 4);
        armor.setMountedWeapon(WeaponMount.BACK, shotgun);
        helper.assertTrue(Weapons.swapMount(pilot), "The rifle in hand is changed for the shotgun on the back");
        helper.assertTrue(pilot.getMainHandItem().is(WeaponRegistry.COMBAT_SHOTGUN.get()), "The shotgun is in hand");
        helper.assertTrue(armor.mountedWeapon(WeaponMount.BACK).is(WeaponRegistry.ASSAULT_RIFLE.get()), "The rifle hangs where the shotgun was");
        helper.assertTrue(WeaponMount.values().length == 1, "There is only the back mount");
        helper.assertTrue(Weapons.pressTrigger(pilot) == null, "Right after a swap the weapon does not fire yet");
        Weapons.releaseTrigger(pilot);
        // nothing was made or lost
        int weapons = 0;
        for (int i = 0; i < pilot.getInventory().getContainerSize(); i++) {
            weapons += pilot.getInventory().getItem(i).getItem() instanceof WeaponItem ? 1 : 0;
        }
        for (WeaponMount mount : WeaponMount.values()) {
            weapons += armor.mountedWeapon(mount).isEmpty() ? 0 : 1;
        }
        helper.assertTrue(weapons == 2, "Two weapons in all, got " + weapons);
        done(helper, pilot);
    }

    @GameTest(template = SMALL)
    public static void onlyAPilotSwapsAndOnlyWeaponsGoOnAMount(GameTestHelper helper) {
        ServerPlayer walker = player(helper);
        hold(walker, WeaponRegistry.ASSAULT_RIFLE.get(), 3);
        helper.assertFalse(Weapons.swapMount(walker), "On foot there are no mounts");
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 0, null);
        pilot.getInventory().setItem(0, new ItemStack(Items.STONE));
        helper.assertFalse(Weapons.swapMount(pilot), "A stone does not go onto a mount");
        helper.assertTrue(pilot.getMainHandItem().is(Items.STONE), "and stays in hand");
        PowerArmorEntity armor = armorOf(pilot);
        armor.setIntegrity(0.0f, armor.getCritical());
        pilot.getInventory().setItem(0, new ItemStack(WeaponRegistry.BATTLE_RIFLE.get()));
        helper.assertFalse(Weapons.swapMount(pilot), "A shut-down armor swaps nothing");
        done(helper);
    }

    @GameTest(template = SMALL)
    public static void mountedWeaponsAreSavedWithTheArmorAndDropWhenItGoes(GameTestHelper helper) {
        PowerArmorEntity armor = helper.spawn(PowerArmorRegistry.POWER_ARMOR.get(), new BlockPos(2, 2, 2));
        ItemStack rifle = new ItemStack(WeaponRegistry.BATTLE_RIFLE.get());
        Weapons.setAmmo(rifle, 6);
        armor.setMountedWeapon(WeaponMount.BACK, rifle);
        CompoundTag saved = new CompoundTag();
        armor.saveWithoutId(saved);
        PowerArmorEntity loaded = PowerArmorRegistry.POWER_ARMOR.get().create(helper.getLevel());
        loaded.load(saved);
        helper.assertTrue(loaded.mountedWeapon(WeaponMount.BACK).is(WeaponRegistry.BATTLE_RIFLE.get())
                && Weapons.ammoIn(loaded.mountedWeapon(WeaponMount.BACK)) == 6, "The rifle on the back and its 6 rounds are kept");
        CompoundTag old = new CompoundTag();
        armor.saveWithoutId(old);
        old.remove("WeaponMounts");
        PowerArmorEntity fromOldWorld = PowerArmorRegistry.POWER_ARMOR.get().create(helper.getLevel());
        fromOldWorld.load(old);
        helper.assertTrue(fromOldWorld.mountedWeapon(WeaponMount.BACK).isEmpty(), "An armor of 1.9 has an empty mount");
        armor.hurt(helper.getLevel().damageSources().genericKill(), Float.MAX_VALUE);
        helper.assertTrue(armor.isRemoved(), "/kill removes the armor");
        long dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(2, 2, 2))).inflate(3.0),
                item -> item.getItem().is(WeaponRegistry.BATTLE_RIFLE.get())).size();
        helper.assertTrue(dropped == 1, "Its rifle falls out once, got " + dropped);
        done(helper);
    }

    /** The thigh mount of the first 1.10 builds was taken out: its weapon goes onto a free back, or falls out once. */
    @GameTest(template = SMALL)
    public static void aWeaponOfTheOldThighMountIsNotLost(GameTestHelper helper) {
        PowerArmorEntity armor = helper.spawn(PowerArmorRegistry.POWER_ARMOR.get(), new BlockPos(2, 2, 2));
        CompoundTag onlyThigh = new CompoundTag();
        armor.saveWithoutId(onlyThigh);
        CompoundTag mounts = new CompoundTag();
        ItemStack shotgun = new ItemStack(WeaponRegistry.COMBAT_SHOTGUN.get());
        Weapons.setAmmo(shotgun, 3);
        mounts.put("thigh", shotgun.save(helper.getLevel().registryAccess()));
        onlyThigh.put("WeaponMounts", mounts);
        PowerArmorEntity moved = PowerArmorRegistry.POWER_ARMOR.get().create(helper.getLevel());
        moved.load(onlyThigh);
        helper.assertTrue(moved.mountedWeapon(WeaponMount.BACK).is(WeaponRegistry.COMBAT_SHOTGUN.get())
                && Weapons.ammoIn(moved.mountedWeapon(WeaponMount.BACK)) == 3, "With a free back the thigh weapon moves onto it");
        helper.assertTrue(moved.legacyMountedWeapon().isEmpty(), "and nothing is left to fall out");
        CompoundTag both = onlyThigh.copy();
        both.getCompound("WeaponMounts").put("back", new ItemStack(WeaponRegistry.BATTLE_RIFLE.get()).save(helper.getLevel().registryAccess()));
        armor.load(both);
        armor.setPos(helper.absoluteVec(new Vec3(2.5, 2.0, 2.5)));
        helper.assertTrue(armor.mountedWeapon(WeaponMount.BACK).is(WeaponRegistry.BATTLE_RIFLE.get()), "The back keeps its own weapon");
        CompoundTag again = new CompoundTag();
        armor.saveWithoutId(again);
        helper.assertTrue(again.getCompound("WeaponMounts").contains("thigh"), "Saved before it fell out, the thigh weapon is still kept");
        helper.runAfterDelay(2, () -> {
            helper.assertTrue(armor.legacyMountedWeapon().isEmpty(), "It has fallen out");
            long dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(new BlockPos(2, 2, 2))).inflate(3.0),
                    item -> item.getItem().is(WeaponRegistry.COMBAT_SHOTGUN.get())).size();
            helper.assertTrue(dropped == 1, "The thigh shotgun lies next to the armor, once; got " + dropped);
            done(helper);
        });
    }

    @GameTest(template = SMALL)
    public static void aHeavyWeaponSlowsOnlyInTheHands(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 5, null);
        PowerArmorEntity armor = armorOf(pilot);
        float light = armor.pilotSpeed(pilot);
        Weapons.setTestDefinition(pilot, rifle(WeaponDefinition.FireMode.AUTOMATIC).withWeight(new WeaponDefinition.Weight(0.5f, 2.0f)));
        float heavy = armor.pilotSpeed(pilot);
        helper.assertTrue(Math.abs(heavy - light * 0.5f) < 1.0E-4f, "Half the speed in hand: " + light + " -> " + heavy);
        helper.assertTrue(Math.abs(Weapons.weightRecoilMultiplier(pilot) - 2.0f) < EPSILON, "and twice the kick");
        Weapons.swapMount(pilot);
        helper.assertTrue(Math.abs(armor.pilotSpeed(pilot) - light) < 1.0E-4f, "On the back it weighs nothing");
        Weapons.swapMount(pilot);
        RebirthConfig.WEAPON_WEIGHT_ENABLED.set(false);
        float off = armor.pilotSpeed(pilot);
        RebirthConfig.WEAPON_WEIGHT_ENABLED.set(true);
        helper.assertTrue(Math.abs(off - light) < 1.0E-4f, "With weight off nothing is heavy");
        done(helper, pilot);
    }

    // ---------------------------------------------------------------- the ways of firing

    @GameTest(template = SMALL)
    public static void spinUpFiresOnlyOnceTheBarrelsAreUp(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 20, way(FireMethod.SPIN_UP, Map.of(Param.SPIN_UP_TICKS.key, 10.0f)));
        helper.assertTrue(Weapons.pressTrigger(pilot) == null, "No shot while the barrels are still");
        for (int i = 0; i < 9; i++) {
            Weapons.tick(pilot);
        }
        helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 20, "Nothing fired in 9 ticks of spinning");
        helper.assertTrue(armorOf(pilot).weaponProgress() > 0.8f && armorOf(pilot).weaponProgress() < 1.0f, "The helmet sees the spin");
        Weapons.tick(pilot);
        helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 19, "The 10th tick fires");
        Weapons.tick(pilot);
        helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 19, "The rate of fire still holds within a tick");
        Weapons.releaseTrigger(pilot);
        Weapons.tick(pilot);
        helper.assertTrue(armorOf(pilot).weaponProgress() < 1.0f, "Let go, the barrels slow down");
        done(helper, pilot);
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void aChargeFiresOnLettingGoAndPiercesTargets(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, SEAT, 5, way(FireMethod.CHARGE, Map.of(Param.CHARGE_TICKS.key, 20.0f, Param.PIERCE.key, 2.0f)));
        Mob near = villager(helper, new BlockPos(4, 2, 4));
        Mob far = villager(helper, new BlockPos(7, 2, 4));
        Weapons.setAiming(pilot, true);
        aimAt(pilot, far);
        helper.assertTrue(Weapons.pressTrigger(pilot) == null, "Pressing only charges");
        helper.assertTrue(Weapons.releaseTrigger(pilot) == null, "A tap fires nothing");
        helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 5, "and spends nothing");
        Weapons.pressTrigger(pilot);
        helper.runAfterDelay(21, () -> {
            Weapons.tick(pilot);
            helper.assertTrue(armorOf(pilot).weaponProgress() >= 1.0f, "Fully charged on the helmet");
            Weapons.Shot shot = Weapons.releaseTrigger(pilot);
            helper.assertTrue(shot != null && shot.hits() == 2, "The full charge passes through both, got " + shot);
            helper.assertTrue(near.getHealth() < near.getMaxHealth() && far.getHealth() < far.getMaxHealth(), "Both are hurt");
            helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 4, "One round");
            done(helper, pilot);
        });
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void aProjectileFliesAndBurstsButSparesItsShooter(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, SEAT, 5, way(FireMethod.PROJECTILE, Map.of(Param.PROJECTILE_GRAVITY.key, 0.0f,
                Param.BLAST_RADIUS.key, 3.0f, Param.PROJECTILE_SPEED.key, 1.0f)));
        PowerArmorEntity armor = armorOf(pilot);
        float structural = armor.getStructural();
        Mob target = villager(helper, new BlockPos(6, 2, 4));
        Mob beside = villager(helper, new BlockPos(6, 2, 5));
        Weapons.setAiming(pilot, true);
        aimAt(pilot, target);
        Weapons.Shot shot = Weapons.pressTrigger(pilot);
        helper.assertTrue(shot != null && Weapons.ammoIn(pilot.getMainHandItem()) == 4, "One grenade leaves");
        helper.assertTrue(!helper.getLevel().getEntitiesOfClass(WeaponProjectile.class, armor.getBoundingBox().inflate(4.0)).isEmpty(), "It is in the air");
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(target.getHealth() < target.getMaxHealth(), "The target is hit");
            helper.assertTrue(beside.getHealth() < beside.getMaxHealth(), "The burst reaches the one beside it");
            helper.assertTrue(armor.getStructural() == structural, "The shooter's own armor is spared");
            done(helper, pilot);
        });
    }

    @GameTest(template = WIDE)
    public static void aStreamBurnsWhatIsInItsConeAndNotBehindAWall(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, SEAT, 10, way(FireMethod.STREAM, Map.of(Param.CONE_DEGREES.key, 20.0f)));
        Mob front = villager(helper, new BlockPos(4, 2, 4));
        Mob behind = villager(helper, new BlockPos(0, 2, 4));
        // straight behind the one in front, past a wall
        Mob walled = villager(helper, new BlockPos(7, 2, 4));
        for (int y = 2; y <= 5; y++) {
            helper.setBlock(new BlockPos(6, y, 4), Blocks.STONE);
        }
        Weapons.setAiming(pilot, true);
        aimAt(pilot, front);
        Weapons.Shot shot = Weapons.pressTrigger(pilot);
        helper.assertTrue(shot != null && shot.hits() >= 1, "The stream reaches the one in front, got " + shot);
        helper.assertTrue(front.getHealth() < front.getMaxHealth() && front.getRemainingFireTicks() > 0, "and sets it on fire");
        helper.assertTrue(behind.getHealth() == behind.getMaxHealth() && behind.getRemainingFireTicks() <= 0, "Nothing behind the pilot burns");
        helper.assertTrue(walled.getHealth() == walled.getMaxHealth(), "Nothing behind a wall burns");
        for (int i = 0; i < 5; i++) {
            Weapons.pressTrigger(pilot);
            Weapons.tick(pilot);
        }
        helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 9, "Frequent presses spend no more fuel than the rate allows");
        done(helper, pilot);
    }

    @GameTest(template = WIDE)
    public static void anArcJumpsFromTargetToTargetWeakerEachTime(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, SEAT, 5, way(FireMethod.CHAIN, Map.of(Param.CHAIN_TARGETS.key, 3.0f, Param.CHAIN_RADIUS.key, 3.5f,
                Param.CHAIN_FALLOFF.key, 0.5f)));
        Mob first = villager(helper, new BlockPos(4, 2, 4));
        Mob second = villager(helper, new BlockPos(6, 2, 4));
        Mob third = villager(helper, new BlockPos(6, 2, 6));
        Mob far = villager(helper, new BlockPos(1, 2, 8));
        Weapons.setAiming(pilot, true);
        aimAt(pilot, first);
        Weapons.Shot shot = Weapons.pressTrigger(pilot);
        helper.assertTrue(shot != null && shot.hits() == 3, "The arc reaches three, got " + shot);
        float expected = rifleDamage() * (1.0f + 0.5f + 0.25f);
        helper.assertTrue(Math.abs(shot.damage() - expected) < EPSILON, "full, half, a quarter, got " + shot.damage());
        helper.assertTrue(first.getHealth() < second.getHealth() && second.getHealth() < third.getHealth(), "Each jump is weaker");
        helper.assertTrue(far.getHealth() == far.getMaxHealth(), "Out of reach of a jump nothing is hit");
        done(helper, pilot);
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void aHeavyBlowLandsAfterItsSwingAndASeriesHitsHarder(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, SEAT, 0, way(FireMethod.MELEE, Map.of(Param.SWING_TICKS.key, 4.0f, Param.REACH.key, 4.0f,
                Param.COMBO_BONUS.key, 0.5f, Param.STUN_TICKS.key, 20.0f)));
        Mob target = villager(helper, new BlockPos(3, 2, 4));
        Mob aside = villager(helper, new BlockPos(1, 2, 7));
        aimAt(pilot, target);
        helper.assertTrue(Weapons.pressTrigger(pilot) == null, "The swing comes first");
        helper.assertTrue(target.getHealth() == target.getMaxHealth(), "Nothing is hit yet");
        Weapons.releaseTrigger(pilot);
        helper.runAfterDelay(4, () -> {
            Weapons.tick(pilot);
            float first = target.getMaxHealth() - target.getHealth();
            helper.assertTrue(Math.abs(first - rifleDamage()) < EPSILON, "The blow lands with the full damage, got " + first);
            helper.assertTrue(target.getDeltaMovement().horizontalDistanceSqr() > 0.0, "and knocks back");
            helper.assertTrue(com.projectrebirth.weapons.WeaponStun.isStunned(target), "and stuns");
            helper.assertTrue(aside.getHealth() == aside.getMaxHealth(), "Not what is beside and behind");
            helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 0, "A blow takes no rounds");
            target.setDeltaMovement(Vec3.ZERO);
            target.teleportTo(target.getX(), target.getY(), target.getZ());
            aimAt(pilot, target);
            Weapons.pressTrigger(pilot);
            Weapons.releaseTrigger(pilot);
            helper.runAfterDelay(4, () -> {
                Weapons.tick(pilot);
                float second = target.getMaxHealth() - target.getHealth() - first;
                helper.assertTrue(Math.abs(second - rifleDamage() * 1.5f) < EPSILON, "The second blow of the series hits half as hard again, got " + second);
                done(helper, pilot);
            });
        });
    }

    @GameTest(template = SMALL)
    public static void noWayOfFiringWorksOutsideTheArmor(GameTestHelper helper) {
        for (FireMethod method : FireMethod.values()) {
            ServerPlayer walker = player(helper);
            hold(walker, WeaponRegistry.ASSAULT_RIFLE.get(), 5);
            Weapons.setTestDefinition(walker, way(method, Map.of(Param.SWING_TICKS.key, 0.0f, Param.SPIN_UP_TICKS.key, 1.0f)));
            helper.assertTrue(Weapons.pressTrigger(walker) == null, method + ": nothing on foot");
            Weapons.tick(walker);
            helper.assertTrue(Weapons.releaseTrigger(walker) == null, method + ": nothing on letting go");
            helper.assertTrue(Weapons.ammoIn(walker.getMainHandItem()) == 5, method + ": no round spent");
            Weapons.clearTestDefinition(walker);
        }
        helper.succeed();
    }

    @GameTest(template = SMALL)
    public static void theSwitchesTurnTheArsenalOff(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 5, withPiercing());
        RebirthConfig.WEAPON_PROTECTION_ENABLED.set(false);
        float protectionOff = Weapons.versus("assault_rifle", AmmoKind.EMP, ProtectionClass.LIVING);
        RebirthConfig.WEAPON_PROTECTION_ENABLED.set(true);
        helper.assertTrue(protectionOff == 1.0f, "Protection classes off: everything does the same");
        RebirthConfig.WEAPON_VARIANTS_ENABLED.set(false);
        AmmoKind chosen = Weapons.cycleAmmo(pilot);
        RebirthConfig.WEAPON_VARIANTS_ENABLED.set(true);
        helper.assertTrue(chosen == null, "Kinds of rounds off: nothing to choose");
        RebirthConfig.WEAPON_MOUNTS_ENABLED.set(false);
        boolean swapped = Weapons.swapMount(pilot);
        RebirthConfig.WEAPON_MOUNTS_ENABLED.set(true);
        helper.assertFalse(swapped, "Mounts off: no swap");
        helper.assertTrue(pilot.getMainHandItem().is(WeaponRegistry.ASSAULT_RIFLE.get()), "and the rifle stays in hand");
        done(helper, pilot);
    }

    // ---------------------------------------------------------------- block B: firearms and kinds of rounds

    /** A pilot holding a weapon of the data (no test definition) with the given rounds. */
    private static ServerPlayer pilotWith(GameTestHelper helper, BlockPos seat, Item weapon, int rounds) {
        ServerPlayer pilot = pilot(helper, seat, 0, null);
        hold(pilot, weapon, rounds);
        return pilot;
    }

    @GameTest(template = SMALL)
    public static void everyCaliberHasItsThreeKindsAndEachKindARecipe(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        var recipes = com.projectrebirth.technology.TechRecipes.recipesFor(helper.getLevel(), com.projectrebirth.technology.Station.WEAPON_WORKSHOP);
        Item[] weapons = {WeaponRegistry.ASSAULT_RIFLE.get(), WeaponRegistry.BATTLE_RIFLE.get(), WeaponRegistry.COMBAT_SHOTGUN.get(),
                WeaponRegistry.HEAVY_MACHINE_GUN.get(), WeaponRegistry.HEAVY_RIFLE.get()};
        for (Item weapon : weapons) {
            WeaponDefinition definition = Weapons.definition(access, weapon).orElseThrow();
            String caliber = BuiltInRegistries.ITEM.getKey(definition.ammoItem()).getPath();
            for (AmmoKind kind : AmmoKind.values()) {
                Item rounds = definition.ammoItem(kind);
                helper.assertTrue(rounds != null && rounds == WeaponRegistry.ammo(caliber, kind), weapon + " loads " + kind + " of its caliber");
                helper.assertTrue(recipes.stream().anyMatch(recipe -> recipe.value().result().is(rounds)), "A recipe for " + rounds);
            }
        }
        helper.assertTrue(WeaponRegistry.AMMO_VARIANTS.size() == 15, "Five calibers, three kinds each");
        WeaponDefinition machineGun = Weapons.definition(access, WeaponRegistry.HEAVY_MACHINE_GUN.get()).orElseThrow();
        WeaponDefinition heavyRifle = Weapons.definition(access, WeaponRegistry.HEAVY_RIFLE.get()).orElseThrow();
        helper.assertTrue(machineGun.method() == FireMethod.SPIN_UP && machineGun.weight().isHeavy(), "The machine gun spins up and is heavy");
        helper.assertTrue(heavyRifle.method() == FireMethod.CHARGE && heavyRifle.scope() && heavyRifle.weight().isHeavy(), "The heavy rifle charges, has a scope and is heavy");
        done(helper);
    }

    @GameTest(template = SMALL)
    public static void theHeavyMachineGunSpinsUpThenFiresAndSlowsTheArmor(GameTestHelper helper) {
        ServerPlayer rifleman = pilotWith(helper, new BlockPos(3, 2, 3), WeaponRegistry.ASSAULT_RIFLE.get(), 5);
        float light = armorOf(rifleman).pilotSpeed(rifleman);
        ServerPlayer gunner = pilotWith(helper, new BlockPos(1, 2, 1), WeaponRegistry.HEAVY_MACHINE_GUN.get(), 50);
        helper.assertTrue(armorOf(gunner).pilotSpeed(gunner) < light * 0.9f, "The machine gun in hand slows the armor");
        int spinUp = Weapons.definition(helper.getLevel().registryAccess(), WeaponRegistry.HEAVY_MACHINE_GUN.get()).orElseThrow().ticks(Param.SPIN_UP_TICKS);
        helper.assertTrue(Weapons.pressTrigger(gunner) == null, "The press only starts the barrels");
        for (int i = 1; i < spinUp; i++) {
            Weapons.tick(gunner);
        }
        helper.assertTrue(Weapons.ammoIn(gunner.getMainHandItem()) == 50, "Nothing fired before the barrels are up");
        Weapons.tick(gunner);
        helper.assertTrue(Weapons.ammoIn(gunner.getMainHandItem()) == 49, "Then it fires");
        done(helper);
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void theHeavyRiflePiercesThreeOnAFullCharge(GameTestHelper helper) {
        ServerPlayer pilot = pilotWith(helper, SEAT, WeaponRegistry.HEAVY_RIFLE.get(), 5);
        Mob first = villager(helper, new BlockPos(3, 2, 4));
        Mob second = villager(helper, new BlockPos(5, 2, 4));
        Mob third = villager(helper, new BlockPos(7, 2, 4));
        Weapons.setAiming(pilot, true);
        aimAt(pilot, third);
        Weapons.pressTrigger(pilot);
        int charge = Weapons.definition(helper.getLevel().registryAccess(), WeaponRegistry.HEAVY_RIFLE.get()).orElseThrow().ticks(Param.CHARGE_TICKS);
        helper.runAfterDelay(charge + 1, () -> {
            Weapons.Shot shot = Weapons.releaseTrigger(pilot);
            helper.assertTrue(shot != null && shot.hits() == 3, "A full charge passes through all three, got " + shot);
            helper.assertTrue(first.getHealth() < first.getMaxHealth() && second.getHealth() < second.getMaxHealth()
                    && third.getHealth() < third.getMaxHealth(), "All three are hurt");
            done(helper);
        });
    }

    @GameTest(template = WIDE)
    public static void incendiaryRoundsBurnTheLivingButNotMachines(GameTestHelper helper) {
        ServerPlayer pilot = pilotWith(helper, SEAT, WeaponRegistry.ASSAULT_RIFLE.get(), 5);
        // a shot that does not kill: the dead do not burn
        Weapons.setLoadedKind(pilot.getMainHandItem(), AmmoKind.INCENDIARY);
        Mob living = villager(helper, new BlockPos(4, 2, 4));
        Mob robot = helper.spawnWithNoFreeWill(HostileRegistry.PATROL_ROBOT.get(), new BlockPos(4, 2, 7));
        Weapons.setAiming(pilot, true);
        aimAt(pilot, living);
        Weapons.Shot first = Weapons.pressTrigger(pilot);
        helper.assertTrue(first != null && first.hits() == 1 && living.getRemainingFireTicks() > 0, "The villager burns, got " + first);
        Weapons.releaseTrigger(pilot);
        helper.runAfterDelay(RebirthConfig.weapon("assault_rifle").shotIntervalTicks().get() + 1, () -> {
            aimAt(pilot, robot);
            Weapons.Shot second = Weapons.pressTrigger(pilot);
            helper.assertTrue(second != null && second.hits() == 1, "The robot is hit, got " + second);
            helper.assertTrue(robot.getRemainingFireTicks() <= 0, "A machine does not catch fire");
            done(helper);
        });
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void empRoundsStunMachinesOnlyAndNotOverAndOver(GameTestHelper helper) {
        ServerPlayer pilot = pilotWith(helper, SEAT, WeaponRegistry.BATTLE_RIFLE.get(), 5);
        Weapons.setLoadedKind(pilot.getMainHandItem(), AmmoKind.EMP);
        Mob robot = helper.spawnWithNoFreeWill(HostileRegistry.PATROL_ROBOT.get(), new BlockPos(4, 2, 4));
        Mob living = villager(helper, new BlockPos(4, 2, 7));
        Weapons.setAiming(pilot, true);
        aimAt(pilot, robot);
        Weapons.Shot shot = Weapons.pressTrigger(pilot);
        helper.assertTrue(shot != null && shot.hits() == 1, "The robot is hit, got " + shot);
        helper.assertTrue(com.projectrebirth.weapons.WeaponStun.isStunned(robot), "EMP stuns a machine");
        // pushed, a ticking robot would slide; a stunned one stays where it is
        Vec3 before = robot.position();
        robot.setDeltaMovement(0.5, 0.0, 0.0);
        helper.assertFalse(com.projectrebirth.weapons.WeaponStun.stun(robot, 20, true), "It cannot be stunned again at once");
        com.projectrebirth.weapons.Weapons.applyKind(living, AmmoKind.EMP);
        helper.assertFalse(com.projectrebirth.weapons.WeaponStun.isStunned(living), "EMP does not stun the living");
        helper.runAfterDelay(5, () -> {
            helper.assertTrue(robot.position().distanceTo(before) < 1.0E-3, "A stunned machine does not move, " + before + " -> " + robot.position());
            int stun = RebirthConfig.WEAPON_EMP_STUN_TICKS.get();
            helper.runAfterDelay(stun, () -> {
                helper.assertFalse(com.projectrebirth.weapons.WeaponStun.isStunned(robot), "The stun wears off");
                helper.assertTrue(robot.position().distanceTo(before) > 0.1, "and it moves again");
                done(helper);
            });
        });
    }

    // ---------------------------------------------------------------- block C: explosives and fire

    /** A projectile of the weapon's kind, flying from the given point straight to another, as if just fired. */
    private static WeaponProjectile launch(GameTestHelper helper, ServerPlayer shooter, String weapon, AmmoKind kind, Item looks, float damage,
                                           float radius, float blockPower, Vec3 from, Vec3 to) {
        WeaponProjectile projectile = WeaponProjectile.fired(shooter, helper.absoluteVec(from), weapon, kind, looks, damage, radius, 0.0f, 60);
        projectile.setBlockPower(blockPower);
        Vec3 way = to.subtract(from).normalize();
        projectile.shoot(way.x, way.y, way.z, 0.8f, 0.0f);
        helper.getLevel().addFreshEntity(projectile);
        return projectile;
    }

    @GameTest(template = SMALL)
    public static void theExplosivesAndTheFlamethrowerAreData(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        WeaponDefinition launcher = Weapons.definition(access, WeaponRegistry.GRENADE_LAUNCHER.get()).orElseThrow();
        WeaponDefinition rockets = Weapons.definition(access, WeaponRegistry.ROCKET_LAUNCHER.get()).orElseThrow();
        WeaponDefinition flamer = Weapons.definition(access, WeaponRegistry.FLAMETHROWER.get()).orElseThrow();
        helper.assertTrue(launcher.method() == FireMethod.PROJECTILE && launcher.reload() == WeaponDefinition.ReloadMode.SINGLE_ROUND
                && launcher.param(Param.BLOCK_POWER) > 0.0f, "Grenades fly, are loaded one by one and break blocks");
        helper.assertTrue(launcher.ammoItem(AmmoKind.INCENDIARY) == WeaponRegistry.GRENADE_INCENDIARY.get()
                && launcher.ammoItem(AmmoKind.EMP) == WeaponRegistry.GRENADE_EMP.get() && launcher.ammoItem(AmmoKind.ARMOR_PIERCING) == null,
                "Fragmentation, incendiary and EMP grenades, no armor-piercing one");
        helper.assertTrue(rockets.ammoItem() == com.projectrebirth.garrison.GarrisonRegistry.ROCKET.get() && rockets.ticks(Param.LOCK_TICKS) > 0,
                "The rocket launcher fires the garrison's rockets and locks on");
        helper.assertTrue(flamer.method() == FireMethod.STREAM && flamer.display() == WeaponDefinition.Display.FUEL
                && flamer.ammoItem() == WeaponRegistry.FLAMETHROWER_FUEL.get(), "The flamethrower streams fuel");
        done(helper);
    }

    @GameTest(template = WIDE, timeoutTicks = 100, batch = "arsenal_explosions")
    public static void aFragmentationGrenadeBreaksBlocksUnlessSwitchedOff(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 0, null);
        BlockPos wall = new BlockPos(6, 3, 4);
        BlockPos kept = new BlockPos(6, 3, 7);
        helper.setBlock(wall, Blocks.STONE);
        helper.setBlock(kept, Blocks.STONE);
        launch(helper, pilot, "grenade_launcher", AmmoKind.STANDARD, WeaponRegistry.GRENADE.get(), 14.0f, 3.0f, 1.5f,
                new Vec3(3.5, 3.5, 4.5), new Vec3(6.5, 3.5, 4.5));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(helper.getBlockState(wall).isAir(), "The grenade broke the stone it hit");
            RebirthConfig.WEAPON_EXPLOSIONS_BREAK_BLOCKS.set(false);
            launch(helper, pilot, "grenade_launcher", AmmoKind.STANDARD, WeaponRegistry.GRENADE.get(), 14.0f, 3.0f, 1.5f,
                    new Vec3(3.5, 3.5, 7.5), new Vec3(6.5, 3.5, 7.5));
            helper.runAfterDelay(10, () -> {
                RebirthConfig.WEAPON_EXPLOSIONS_BREAK_BLOCKS.set(true);
                helper.assertTrue(helper.getBlockState(kept).is(Blocks.STONE), "With the switch off the stone stays");
                done(helper);
            });
        });
    }

    @GameTest(template = WIDE, batch = "arsenal_faction_land")
    public static void theLandOfAFactionInPeaceIsNotWrecked(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        FactionService.adminDisband(server, "Arsenal Kappa");
        ServerPlayer member = player(helper);
        ServerPlayer stranger = player(helper);
        FactionService.create(member, "Arsenal Kappa", ChatFormatting.GREEN);
        BlockPos core = helper.absolutePos(new BlockPos(1, 2, 1));
        helper.getLevel().setBlockAndUpdate(core, FactionBlocks.FACTION_CORE.get().defaultBlockState());
        FactionService.addCore(member, helper.getLevel(), core);
        BlockPos stone = helper.absolutePos(new BlockPos(5, 3, 5));
        helper.getLevel().setBlockAndUpdate(stone, Blocks.STONE.defaultBlockState());
        helper.assertFalse(WeaponWreck.mayWreck(helper.getLevel(), stranger.getUUID(), stone), "A stranger in peace may not wreck");
        helper.assertTrue(WeaponWreck.mayWreck(helper.getLevel(), member.getUUID(), stone), "A member may");
        WeaponWreck.burst(stranger, stranger.getUUID(), Vec3.atCenterOf(stone), 1.5f);
        boolean stood = helper.getLevel().getBlockState(stone).is(Blocks.STONE);
        int fires = WeaponWreck.ignite(helper.getLevel(), stranger.getUUID(), stone.above(), 1, 1.0f, helper.getLevel().random);
        WeaponWreck.burst(member, member.getUUID(), Vec3.atCenterOf(stone), 1.5f);
        boolean broken = helper.getLevel().getBlockState(stone).isAir();
        FactionService.adminDisband(server, "Arsenal Kappa");
        helper.assertTrue(stood, "A stranger's burst breaks nothing there");
        helper.assertTrue(fires == 0, "and sets no fire");
        helper.assertTrue(broken, "The member's burst breaks it");
        done(helper);
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void incendiaryAndEmpGrenadesBurnAndStopButBreakNothing(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 0, null);
        BlockPos wall = new BlockPos(6, 3, 4);
        helper.setBlock(wall, Blocks.OAK_PLANKS);
        Mob robot = helper.spawnWithNoFreeWill(HostileRegistry.PATROL_ROBOT.get(), new BlockPos(5, 2, 7));
        launch(helper, pilot, "grenade_launcher", AmmoKind.INCENDIARY, WeaponRegistry.GRENADE_INCENDIARY.get(), 14.0f, 3.0f, 1.5f,
                new Vec3(3.5, 3.5, 4.5), new Vec3(6.5, 3.5, 4.5));
        launch(helper, pilot, "grenade_launcher", AmmoKind.EMP, WeaponRegistry.GRENADE_EMP.get(), 14.0f, 3.0f, 1.5f,
                new Vec3(2.5, 3.0, 7.5), new Vec3(5.5, 3.0, 7.5));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(helper.getBlockState(wall).is(Blocks.OAK_PLANKS), "An incendiary grenade breaks no block");
            boolean fire = false;
            for (BlockPos pos : BlockPos.betweenClosed(helper.absolutePos(new BlockPos(3, 2, 2)), helper.absolutePos(new BlockPos(8, 5, 6)))) {
                fire |= helper.getLevel().getBlockState(pos).is(Blocks.FIRE);
            }
            helper.assertTrue(fire, "but sets fires");
            helper.assertTrue(com.projectrebirth.weapons.WeaponStun.isStunned(robot), "An EMP grenade stops the robot");
            done(helper);
        });
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void aBurstTooCloseHurtsTheShootersOwnArmor(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(3, 2, 4), 0, null);
        PowerArmorEntity armor = armorOf(pilot);
        float structural = armor.getStructural();
        float health = pilot.getHealth();
        helper.setBlock(new BlockPos(5, 3, 4), Blocks.STONE);
        launch(helper, pilot, "grenade_launcher", AmmoKind.STANDARD, WeaponRegistry.GRENADE.get(), 14.0f, 3.0f, 0.0f,
                new Vec3(4.4, 3.5, 4.5), new Vec3(5.5, 3.5, 4.5));
        helper.runAfterDelay(10, () -> {
            helper.assertTrue(armor.getStructural() < structural, "The armor of the shooter is hurt by its own burst");
            helper.assertTrue(pilot.getHealth() == health, "Its pilot is not");
            done(helper);
        });
    }

    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void aRocketLocksOnAfterASecondAndFollowsItsTarget(GameTestHelper helper) {
        ServerPlayer pilot = pilotWith(helper, SEAT, WeaponRegistry.ROCKET_LAUNCHER.get(), 1);
        Mob target = villager(helper, new BlockPos(7, 2, 4));
        int lock = Weapons.definition(helper.getLevel().registryAccess(), WeaponRegistry.ROCKET_LAUNCHER.get()).orElseThrow().ticks(Param.LOCK_TICKS);
        Weapons.setAiming(pilot, true);
        aimAt(pilot, target);
        for (int i = 0; i < lock - 1; i++) {
            Weapons.tick(pilot);
        }
        helper.assertTrue(Weapons.lockedTarget(pilot) == null, "Not locked on before its time");
        Weapons.tick(pilot);
        helper.assertTrue(Weapons.lockedTarget(pilot) == target, "Locked on after " + lock + " ticks");
        helper.assertTrue(armorOf(pilot).weaponProgress() >= 1.0f, "The helmet shows it");
        Weapons.Shot shot = Weapons.pressTrigger(pilot);
        helper.assertTrue(shot != null, "The rocket leaves");
        WeaponProjectile rocket = helper.getLevel().getEntitiesOfClass(WeaponProjectile.class, armorOf(pilot).getBoundingBox().inflate(4.0)).stream()
                .findFirst().orElse(null);
        helper.assertTrue(rocket != null && rocket.homingTarget() == target, "and follows the target");
        // the target steps aside: a rocket without the lock would miss it
        target.teleportTo(target.getX(), target.getY(), target.getZ() + 2.5);
        helper.runAfterDelay(30, () -> {
            helper.assertTrue(target.getHealth() < target.getMaxHealth() || !target.isAlive(), "The rocket turned and hit it");
            done(helper);
        });
    }

    @GameTest(template = SMALL)
    public static void ownThingsFactionMatesAndAlliesAreNeverLockedOn(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 0, null);
        PowerArmorEntity spare = helper.spawn(PowerArmorRegistry.POWER_ARMOR.get(), new BlockPos(3, 2, 3));
        spare.setOwner(pilot.getUUID());
        helper.assertFalse(Weapons.mayLockOn(pilot, spare), "One's own armor is not locked on");
        helper.assertTrue(Weapons.mayLockOn(pilot, villager(helper, new BlockPos(3, 2, 1))), "A villager is");
        MinecraftServer server = helper.getLevel().getServer();
        FactionService.adminDisband(server, "Arsenal Lambda");
        ServerPlayer mate = player(helper);
        FactionService.create(pilot, "Arsenal Lambda", ChatFormatting.BLUE);
        FactionService.adminSetMember(server, mate, "Arsenal Lambda");
        boolean mateLocked = Weapons.mayLockOn(pilot, mate);
        FactionService.adminDisband(server, "Arsenal Lambda");
        helper.assertFalse(mateLocked, "A faction mate is not locked on, whatever the friendly fire");
        done(helper);
    }

    @GameTest(template = WIDE)
    public static void theFlamethrowerBurnsTheLivingAndSetsFireWhereItHits(GameTestHelper helper) {
        ServerPlayer pilot = pilotWith(helper, SEAT, WeaponRegistry.FLAMETHROWER.get(), 20);
        Mob living = villager(helper, new BlockPos(4, 2, 4));
        Weapons.setTestDefinition(pilot, Weapons.definition(helper.getLevel().registryAccess(), WeaponRegistry.FLAMETHROWER.get()).orElseThrow()
                .withMethod(FireMethod.STREAM, Map.of(Param.CONE_DEGREES.key, 18.0f, Param.BURN_SECONDS.key, 6.0f, Param.IGNITE_CHANCE.key, 1.0f)));
        helper.setBlock(new BlockPos(7, 2, 4), Blocks.OAK_PLANKS);
        helper.setBlock(new BlockPos(7, 3, 4), Blocks.OAK_PLANKS);
        aimAt(pilot, living);
        Weapons.Shot shot = Weapons.pressTrigger(pilot);
        helper.assertTrue(shot != null && shot.hits() >= 1 && living.getRemainingFireTicks() > 0, "The villager burns, got " + shot);
        helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 19, "One unit of fuel");
        living.discard();
        Weapons.releaseTrigger(pilot);
        pilot.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(7.0, 2.5, 4.5)));
        helper.runAfterDelay(4, () -> {
            Weapons.pressTrigger(pilot);
            boolean fire = helper.getBlockState(new BlockPos(6, 2, 4)).is(Blocks.FIRE) || helper.getBlockState(new BlockPos(6, 3, 4)).is(Blocks.FIRE);
            helper.assertTrue(fire, "The stream sets fire in front of the planks it hits");
            done(helper, pilot);
        });
    }

    // ---------------------------------------------------------------- block D: heavy melee

    private static float configDamage(String weapon) {
        return RebirthConfig.weapon(weapon).damage().get().floatValue();
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void theMacheteStrikesFastAndHarderInASeries(GameTestHelper helper) {
        ServerPlayer pilot = pilotWith(helper, SEAT, WeaponRegistry.VIBRO_MACHETE.get(), 0);
        Mob target = villager(helper, new BlockPos(3, 2, 4));
        target.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
        target.setHealth(200.0f);
        WeaponDefinition machete = Weapons.definition(helper.getLevel().registryAccess(), WeaponRegistry.VIBRO_MACHETE.get()).orElseThrow();
        int swing = machete.ticks(Param.SWING_TICKS);
        int interval = RebirthConfig.weapon("vibro_machete").shotIntervalTicks().get();
        float damage = configDamage("vibro_machete") * Weapons.versus("vibro_machete", AmmoKind.STANDARD, ProtectionClass.LIVING);
        float bonus = machete.param(Param.COMBO_BONUS);
        aimAt(pilot, target);
        Weapons.pressTrigger(pilot);
        Weapons.releaseTrigger(pilot);
        helper.runAfterDelay(swing, () -> {
            Weapons.tick(pilot);
            float first = 200.0f - target.getHealth();
            helper.assertTrue(Math.abs(first - damage) < EPSILON, "The first blow does its damage, got " + first);
            helper.assertTrue(armorOf(pilot).weaponProgress() > 0.0f && armorOf(pilot).weaponProgress() < 1.0f, "The helmet shows it getting ready");
            helper.runAfterDelay(interval - swing, () -> {
                target.setDeltaMovement(Vec3.ZERO);
                aimAt(pilot, target);
                Weapons.pressTrigger(pilot);
                Weapons.releaseTrigger(pilot);
                helper.runAfterDelay(swing, () -> {
                    Weapons.tick(pilot);
                    float second = 200.0f - target.getHealth() - first;
                    helper.assertTrue(Math.abs(second - damage * (1.0f + bonus)) < EPSILON, "The second of the series hits harder, got " + second);
                    done(helper);
                });
            });
        });
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void theHammerThrowsBackStunsAndWaitsForItsNextBlow(GameTestHelper helper) {
        ServerPlayer pilot = pilotWith(helper, SEAT, WeaponRegistry.HYDRAULIC_HAMMER.get(), 0);
        // a target that outlives a blow (the dead are not stunned; a patrol robot has 30) and can be thrown back
        Mob robot = villager(helper, new BlockPos(3, 2, 4));
        robot.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH).setBaseValue(200.0);
        robot.setHealth(200.0f);
        int swing = Weapons.definition(helper.getLevel().registryAccess(), WeaponRegistry.HYDRAULIC_HAMMER.get()).orElseThrow().ticks(Param.SWING_TICKS);
        float health = robot.getHealth();
        aimAt(pilot, robot);
        helper.assertTrue(Weapons.pressTrigger(pilot) == null, "The swing comes first");
        Weapons.releaseTrigger(pilot);
        helper.runAfterDelay(swing, () -> {
            Weapons.tick(pilot);
            helper.assertTrue(robot.getHealth() < health, "The hammer hits");
            helper.assertTrue(com.projectrebirth.weapons.WeaponStun.isStunned(robot), "and stuns it");
            helper.assertTrue(robot.getDeltaMovement().horizontalDistance() > 0.05, "and throws it back, got " + robot.getDeltaMovement());
            float after = robot.getHealth();
            Weapons.pressTrigger(pilot);
            Weapons.releaseTrigger(pilot);
            helper.runAfterDelay(swing, () -> {
                Weapons.tick(pilot);
                helper.assertTrue(robot.getHealth() == after, "A press before the hammer is ready again does nothing");
                done(helper);
            });
        });
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void theHammerOnTheGroundHitsEverythingAround(GameTestHelper helper) {
        ServerPlayer pilot = pilotWith(helper, new BlockPos(4, 2, 4), WeaponRegistry.HYDRAULIC_HAMMER.get(), 0);
        Mob front = villager(helper, new BlockPos(4, 2, 1));
        Mob behind = villager(helper, new BlockPos(4, 2, 7));
        Mob side = villager(helper, new BlockPos(7, 2, 4));
        Mob far = villager(helper, new BlockPos(0, 2, 8));
        pilot.setXRot(80.0f);
        int swing = Weapons.definition(helper.getLevel().registryAccess(), WeaponRegistry.HYDRAULIC_HAMMER.get()).orElseThrow().ticks(Param.SWING_TICKS);
        Weapons.pressTrigger(pilot);
        Weapons.releaseTrigger(pilot);
        helper.runAfterDelay(swing, () -> {
            pilot.setXRot(80.0f);
            Weapons.tick(pilot);
            for (Mob near : new Mob[] {front, behind, side}) {
                helper.assertTrue(near.getHealth() < near.getMaxHealth() || !near.isAlive(), "The wave reaches all around: " + near.blockPosition());
            }
            helper.assertTrue(far.getHealth() == far.getMaxHealth(), "Not beyond its radius");
            done(helper);
        });
    }


    // ---------------------------------------------------------------- block E: survivor weapons and the shield projector

    private static ServerPlayer survivor(GameTestHelper helper, BlockPos at, Item weapon, int rounds) {
        ServerPlayer player = player(helper);
        player.moveTo(helper.absoluteVec(Vec3.atBottomCenterOf(at)));
        hold(player, weapon, rounds);
        return player;
    }

    @GameTest(template = WIDE)
    public static void aSurvivorFiresOnFootButAPilotCannot(GameTestHelper helper) {
        ServerPlayer walker = survivor(helper, SEAT, WeaponRegistry.CARBINE.get(), 20);
        Mob target = villager(helper, new BlockPos(5, 2, 4));
        aimAt(walker, target);
        Weapons.Shot shot = Weapons.pressTrigger(walker);
        helper.assertTrue(shot != null && shot.hits() == 1, "A human fires the carbine, got " + shot);
        helper.assertTrue(Weapons.ammoIn(walker.getMainHandItem()) == 19, "One round");
        Weapons.releaseTrigger(walker);
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 7), 0, null);
        hold(pilot, WeaponRegistry.PISTOL.get(), 12);
        helper.assertTrue(Weapons.pressTrigger(pilot) == null, "A pilot cannot use a survivor's gun");
        helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 12, "and spends nothing");
        helper.assertFalse(Weapons.swapMount(pilot), "nor hang it on a mount");
        ServerPlayer walker2 = survivor(helper, new BlockPos(7, 2, 7), WeaponRegistry.ASSAULT_RIFLE.get(), 5);
        helper.assertTrue(Weapons.pressTrigger(walker2) == null, "and a survivor cannot fire an armor's gun");
        done(helper);
    }

    @GameTest(template = SMALL)
    public static void survivorsAimWithTheRightButtonAndReload(GameTestHelper helper) {
        ServerPlayer walker = survivor(helper, new BlockPos(1, 2, 1), WeaponRegistry.PISTOL.get(), 3);
        var use = walker.getMainHandItem().use(helper.getLevel(), walker, net.minecraft.world.InteractionHand.MAIN_HAND);
        helper.assertTrue(use.getResult().consumesAction() && walker.isUsingItem(), "The right button aims (the item is used)");
        walker.stopUsingItem();
        walker.getInventory().add(new ItemStack(WeaponRegistry.PISTOL_AMMO.get(), 30));
        Weapons.setAmmo(walker.getMainHandItem(), 0);
        helper.assertTrue(Weapons.startReload(walker), "A survivor reloads");
        int reload = RebirthConfig.weapon("pistol").reloadTicks().get();
        helper.runAfterDelay(reload + 1, () -> {
            Weapons.tick(walker);
            helper.assertTrue(Weapons.ammoIn(walker.getMainHandItem()) == RebirthConfig.weapon("pistol").magazine().get(), "Full magazine");
            done(helper);
        });
    }

    @GameTest(template = SMALL)
    public static void robotsSpreadWiderAndSynthsNarrowerThanAHuman(GameTestHelper helper) {
        com.projectrebirth.bodies.BodyClass[] order = com.projectrebirth.bodies.BodyClass.values();
        float human = RebirthConfig.SURVIVOR_SPREAD_HUMAN.get().floatValue();
        helper.assertTrue(com.projectrebirth.weapons.NpcGuns.spreadOf(order[0]) > human && com.projectrebirth.weapons.NpcGuns.spreadOf(order[1]) > human,
                "T1 and T2 spread wider than a human");
        helper.assertTrue(com.projectrebirth.weapons.NpcGuns.spreadOf(order[3]) < human && com.projectrebirth.weapons.NpcGuns.spreadOf(order[4]) < human,
                "T4 and T5 narrower");
        ServerPlayer walker = survivor(helper, new BlockPos(1, 2, 1), WeaponRegistry.PISTOL.get(), 3);
        helper.assertTrue(Math.abs(Weapons.shooterSpread(walker) - human) < EPSILON, "A human's own number");
        hold(walker, WeaponRegistry.ASSAULT_RIFLE.get(), 3);
        helper.assertTrue(Weapons.shooterSpread(walker) == 1.0f, "Armor weapons are not changed by it");
        done(helper);
    }

    @GameTest(template = SMALL)
    public static void theSurvivorsMacheteIsAQuickSwordButNotForArmorFists(GameTestHelper helper) {
        ItemStack machete = new ItemStack(WeaponRegistry.SURVIVOR_MACHETE.get());
        ItemStack sword = new ItemStack(net.minecraft.world.item.Items.IRON_SWORD);
        double[] m = attack(machete);
        double[] w = attack(sword);
        helper.assertTrue(m[0] < w[0] && m[1] > w[1], "Weaker (" + m[0] + " < " + w[0] + ") and quicker (" + m[1] + " > " + w[1] + ") than an iron sword");
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 0, null);
        pilot.getInventory().setItem(0, machete);
        Mob target = villager(helper, new BlockPos(3, 2, 1));
        pilot.attack(target);
        helper.assertTrue(target.getHealth() == target.getMaxHealth(), "The fists of armor do not use it");
        done(helper);
    }

    /** Damage and speed of a weapon's attack (the sum of its modifiers on the player's base). */
    private static double[] attack(ItemStack stack) {
        double[] out = {1.0, 4.0};
        stack.getAttributeModifiers().forEach(net.minecraft.world.entity.EquipmentSlot.MAINHAND, (attribute, modifier) -> {
            if (attribute.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE)) {
                out[0] += modifier.amount();
            } else if (attribute.is(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_SPEED)) {
                out[1] += modifier.amount();
            }
        });
        return out;
    }

    private static ItemStack cell(int charge) {
        ItemStack cell = new ItemStack(WeaponRegistry.WEAPON_ENERGY_CELL.get());
        com.projectrebirth.weapons.EnergyCellItem.setCharge(cell, charge);
        return cell;
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void theShieldStopsStrangersShotsAndLetsTheOwnersThrough(GameTestHelper helper) {
        ServerPlayer owner = survivor(helper, new BlockPos(4, 2, 1), WeaponRegistry.CARBINE.get(), 20);
        owner.setYRot(0.0f);
        owner.setYHeadRot(0.0f);
        ItemStack projector = new ItemStack(WeaponRegistry.SHIELD_PROJECTOR.get());
        helper.assertFalse(com.projectrebirth.weapons.ShieldProjectorItem.raise(owner, projector), "No energy, no wall");
        owner.getInventory().add(cell(com.projectrebirth.weapons.EnergyCellItem.capacity()));
        helper.assertTrue(com.projectrebirth.weapons.ShieldProjectorItem.raise(owner, projector), "With a charged cell the wall rises");
        helper.assertFalse(com.projectrebirth.weapons.ShieldProjectorItem.raise(owner, projector), "then the projector rests");
        com.projectrebirth.weapons.ShieldWallEntity wall = helper.getLevel().getEntitiesOfClass(com.projectrebirth.weapons.ShieldWallEntity.class,
                new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12.0)).stream().findFirst().orElseThrow();
        helper.assertTrue(Math.abs(wall.wallWidth() - RebirthConfig.SHIELD_WIDTH.get()) < EPSILON, "A wall of the configured width");
        // a villager behind the wall, a stranger in front of it on the other side
        Mob behind = villager(helper, new BlockPos(3, 2, 6));
        ServerPlayer stranger = survivor(helper, new BlockPos(5, 2, 8), WeaponRegistry.CARBINE.get(), 20);
        aimAt(stranger, owner);
        float before = wall.durability();
        Weapons.Shot blocked = Weapons.pressTrigger(stranger);
        helper.assertTrue(blocked != null && owner.getHealth() == owner.getMaxHealth(), "The stranger's shot does not get through");
        helper.assertTrue(wall.durability() < before, "and wears the wall down");
        Weapons.releaseTrigger(stranger);
        aimAt(owner, behind);
        Weapons.Shot own = Weapons.pressTrigger(owner);
        helper.assertTrue(own != null && own.hits() == 1 && behind.getHealth() < behind.getMaxHealth(), "The owner's shot passes, got " + own);
        done(helper);
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void theShieldKeepsStrangersOutAndGoesOut(GameTestHelper helper) {
        ServerPlayer owner = survivor(helper, new BlockPos(4, 2, 1), WeaponRegistry.PISTOL.get(), 0);
        owner.setYRot(0.0f);
        owner.getInventory().add(cell(com.projectrebirth.weapons.EnergyCellItem.capacity()));
        RebirthConfig.SHIELD_LIFE.set(30);
        boolean raised = com.projectrebirth.weapons.ShieldProjectorItem.raise(owner, new ItemStack(WeaponRegistry.SHIELD_PROJECTOR.get()));
        RebirthConfig.SHIELD_LIFE.set(200);
        helper.assertTrue(raised, "The wall rises");
        com.projectrebirth.weapons.ShieldWallEntity wall = helper.getLevel().getEntitiesOfClass(com.projectrebirth.weapons.ShieldWallEntity.class,
                new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12.0)).stream().findFirst().orElseThrow();
        Mob intruder = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(4, 2, 3));
        intruder.moveTo(wall.getX(), wall.getY(), wall.getZ() + 0.1);
        helper.runAfterDelay(2, () -> {
            helper.assertFalse(intruder.getBoundingBox().intersects(wall.getBoundingBox()), "A zombie is put out of the wall");
            helper.runAfterDelay(30, () -> {
                helper.assertTrue(wall.isRemoved(), "The wall goes out when its time is up");
                done(helper);
            });
        });
    }

    @GameTest(template = SMALL)
    public static void aWallFromArmorIsWiderAndBreaksUnderFire(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, new BlockPos(1, 2, 1), 0, null);
        pilot.getInventory().setItem(0, new ItemStack(WeaponRegistry.SHIELD_PROJECTOR.get()));
        pilot.getInventory().add(cell(com.projectrebirth.weapons.EnergyCellItem.capacity()));
        helper.assertTrue(com.projectrebirth.weapons.ShieldProjectorItem.raise(pilot, pilot.getMainHandItem()), "A pilot raises a wall too");
        com.projectrebirth.weapons.ShieldWallEntity wall = helper.getLevel().getEntitiesOfClass(com.projectrebirth.weapons.ShieldWallEntity.class,
                new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12.0)).stream().findFirst().orElseThrow();
        helper.assertTrue(Math.abs(wall.wallWidth() - RebirthConfig.SHIELD_ARMOR_WIDTH.get()) < EPSILON, "wider from armor");
        wall.absorb(RebirthConfig.SHIELD_DURABILITY.get().floatValue() + 1.0f);
        helper.assertTrue(wall.isRemoved(), "Its strength spent, the wall goes out early");
        done(helper);
    }

    @GameTest(template = SMALL)
    public static void aCellIsChargedFromABatteryAndSpentByTheWall(GameTestHelper helper) {
        BlockPos battery = new BlockPos(2, 2, 2);
        helper.setBlock(battery, com.projectrebirth.technology.TechBlocks.BATTERY.get());
        var entity = (com.projectrebirth.technology.energy.BatteryBlockEntity) helper.getBlockEntity(battery);
        entity.energy().receiveEnergy(100000, false);
        ServerPlayer player = survivor(helper, new BlockPos(1, 2, 1), WeaponRegistry.PISTOL.get(), 0);
        ItemStack cell = cell(0);
        player.getInventory().setItem(0, cell);
        var context = new net.minecraft.world.item.context.UseOnContext(player, net.minecraft.world.InteractionHand.MAIN_HAND,
                new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(helper.absolutePos(battery)), net.minecraft.core.Direction.UP,
                        helper.absolutePos(battery), false));
        cell.useOn(context);
        int full = com.projectrebirth.weapons.EnergyCellItem.capacity();
        helper.assertTrue(com.projectrebirth.weapons.EnergyCellItem.charge(cell) == full, "Charged full from the battery, got "
                + com.projectrebirth.weapons.EnergyCellItem.charge(cell));
        helper.assertTrue(com.projectrebirth.weapons.EnergyCellItem.draw(player, RebirthConfig.SHIELD_ENERGY.get()), "A wall takes its energy");
        helper.assertTrue(com.projectrebirth.weapons.EnergyCellItem.charge(cell) == full - RebirthConfig.SHIELD_ENERGY.get(), "from the cell");
        done(helper);
    }

    @GameTest(template = WIDE)
    public static void creaturesFireSurvivorsGunsFromTheirStock(GameTestHelper helper) {
        Mob shooter = helper.spawnWithNoFreeWill(EntityType.ZOMBIE, new BlockPos(1, 2, 4));
        ItemStack carbine = new ItemStack(WeaponRegistry.CARBINE.get());
        shooter.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, carbine);
        Mob target = villager(helper, new BlockPos(5, 2, 4));
        var stock = new net.minecraft.world.SimpleContainer(4);
        helper.assertFalse(com.projectrebirth.weapons.NpcGuns.canFire(shooter, stock), "Nothing to fire without rounds");
        stock.setItem(0, new ItemStack(WeaponRegistry.CARBINE_AMMO.get(), 30));
        helper.assertTrue(com.projectrebirth.weapons.NpcGuns.canFire(shooter, stock), "Rounds in the stock");
        int pause = com.projectrebirth.weapons.NpcGuns.fire(shooter, target, shooter.getMainHandItem(), stock, 1.0f, 0.0f);
        int magazine = RebirthConfig.weapon("carbine").magazine().get();
        helper.assertTrue(pause == RebirthConfig.weapon("carbine").reloadTicks().get() && Weapons.ammoIn(shooter.getMainHandItem()) == magazine,
                "An empty gun is reloaded first");
        helper.assertTrue(stock.getItem(0).getCount() == 30 - magazine, "from the stock");
        shooter.lookAt(EntityAnchorArgument.Anchor.EYES, target.getEyePosition());
        com.projectrebirth.weapons.NpcGuns.fire(shooter, target, shooter.getMainHandItem(), stock, 1.0f, 0.0f);
        helper.assertTrue(target.getHealth() < target.getMaxHealth(), "then it hits");
        helper.assertTrue(com.projectrebirth.garrison.AndroidEntity.usable(new ItemStack(WeaponRegistry.PISTOL.get()))
                && !com.projectrebirth.garrison.AndroidEntity.usable(new ItemStack(WeaponRegistry.ASSAULT_RIFLE.get())), "Androids hold survivors' guns, not armor's");
        done(helper);
    }
}
