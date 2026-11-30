package com.projectrebirth.gametest;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.environment.TemperatureRegistry;
import com.projectrebirth.powerarmor.ArmorAbility;
import com.projectrebirth.powerarmor.ArmorVariant;
import com.projectrebirth.powerarmor.PowerArmorEntity;
import com.projectrebirth.powerarmor.PowerArmorRegistry;
import com.projectrebirth.technology.TechRecipes;
import com.projectrebirth.technology.Station;
import com.projectrebirth.weapons.AmmoKind;
import com.projectrebirth.weapons.CellChargerBlock;
import com.projectrebirth.weapons.CellChargerBlockEntity;
import com.projectrebirth.weapons.EnergyCellItem;
import com.projectrebirth.weapons.WeaponDefinition;
import com.projectrebirth.weapons.WeaponRegistry;
import com.projectrebirth.weapons.Weapons;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.10.0, block F: the energy weapons (rail rifle, arc emitter), their cells, the charging stand, the faults in a storm and the
 * limit against players. Run with {@code .\gradlew runGameTestServer -PgameTests=projectrebirth_arsenal}.
 */
@GameTestHolder(PlanTests.ARSENAL)
@PrefixGameTestTemplate(false)
public class ArsenalEnergyGameTests {
    private static final String WIDE = "floor_9x9";
    private static final BlockPos SEAT = new BlockPos(1, 2, 4);
    private static final float EPSILON = 0.01f;

    private static ServerPlayer player(GameTestHelper helper) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        return player;
    }

    /** A pilot of a working combat armor with this weapon (so many shots in it) and the given cells in the inventory. */
    private static ServerPlayer pilot(GameTestHelper helper, Item weapon, int shots, int... cells) {
        ServerPlayer pilot = player(helper);
        PowerArmorEntity armor = helper.spawn(PowerArmorRegistry.POWER_ARMOR.get(), SEAT);
        armor.setVariant(ArmorVariant.COMBAT);
        pilot.startRiding(armor, true);
        ArmorAbility.sync(pilot);
        ItemStack stack = new ItemStack(weapon);
        Weapons.setAmmo(stack, shots);
        pilot.getInventory().selected = 0;
        pilot.getInventory().setItem(0, stack);
        for (int i = 0; i < cells.length; i++) {
            pilot.getInventory().setItem(1 + i, cell(cells[i]));
        }
        return pilot;
    }

    private static ItemStack cell(int charge) {
        ItemStack cell = new ItemStack(WeaponRegistry.WEAPON_ENERGY_CELL.get());
        EnergyCellItem.setCharge(cell, charge);
        return cell;
    }

    private static Mob villager(GameTestHelper helper, BlockPos at) {
        return helper.spawnWithNoFreeWill(EntityType.VILLAGER, at);
    }

    private static void aimAt(ServerPlayer pilot, Entity target) {
        pilot.lookAt(EntityAnchorArgument.Anchor.EYES, target.getBoundingBox().getCenter());
    }

    private static WeaponDefinition definition(GameTestHelper helper, Item weapon) {
        return Weapons.definition(helper.getLevel().registryAccess(), weapon).orElseThrow();
    }

    @GameTest(template = WIDE)
    public static void energyWeaponsAreDataFedByCellsAndMadeFromTheMind(GameTestHelper helper) {
        WeaponDefinition rail = definition(helper, WeaponRegistry.RAIL_RIFLE.get());
        WeaponDefinition arc = definition(helper, WeaponRegistry.ARC_EMITTER.get());
        helper.assertTrue(rail.method() == WeaponDefinition.FireMethod.CHARGE && Weapons.isEnergy(rail)
                && rail.display() == WeaponDefinition.Display.ENERGY, "The rail rifle charges and is fed by cells");
        helper.assertTrue(arc.method() == WeaponDefinition.FireMethod.CHAIN && Weapons.isEnergy(arc), "The arc emitter jumps and is fed by cells");
        helper.assertFalse(Weapons.isEnergy(definition(helper, WeaponRegistry.HEAVY_RIFLE.get())), "The heavy rifle takes rounds");
        ItemStack chip = new ItemStack(com.projectrebirth.machinemind.MindRegistry.CHIP.get());
        ItemStack coil = new ItemStack(WeaponRegistry.CALAMITY_COIL.get());
        int found = 0;
        for (var holder : TechRecipes.recipesFor(helper.getLevel(), Station.WEAPON_WORKSHOP)) {
            ItemStack result = holder.value().result();
            if (result.is(WeaponRegistry.RAIL_RIFLE.get()) || result.is(WeaponRegistry.ARC_EMITTER.get())) {
                var ingredients = holder.value().ingredients();
                helper.assertTrue(ingredients.stream().anyMatch(i -> i.ingredient().test(chip)) && ingredients.stream().anyMatch(i -> i.ingredient().test(coil)),
                        "Made with chips of the mind and a coil of the Calamity: " + result);
                found++;
            }
        }
        helper.assertTrue(found == 2, "Both have a recipe, found " + found);
        helper.succeed();
    }

    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void aReloadFillsTheWeaponFromTheCellsAndTheCellsStay(GameTestHelper helper) {
        int perShot = Weapons.energyPerShot("rail_rifle");
        int magazine = RebirthConfig.weapon("rail_rifle").magazine().get();
        int capacity = EnergyCellItem.capacity();
        ServerPlayer pilot = pilot(helper, WeaponRegistry.RAIL_RIFLE.get(), 0, capacity);
        ServerPlayer empty = pilot(helper, WeaponRegistry.ARC_EMITTER.get(), 0, 0);
        helper.assertFalse(Weapons.startReload(empty), "With empty cells nothing is loaded");
        helper.assertTrue(Weapons.startReload(pilot), "A reload starts with a charged cell");
        helper.runAfterDelay(RebirthConfig.weapon("rail_rifle").reloadTicks().get() + 1, () -> {
            Weapons.tick(pilot);
            int shots = Math.min(magazine, capacity / Math.max(1, perShot));
            helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == shots, "Loaded " + shots + ", got " + Weapons.ammoIn(pilot.getMainHandItem()));
            ItemStack left = pilot.getInventory().getItem(1);
            helper.assertTrue(left.is(WeaponRegistry.WEAPON_ENERGY_CELL.get()) && EnergyCellItem.charge(left) == capacity - shots * perShot,
                    "The cell stays, emptier: " + EnergyCellItem.charge(left));
            helper.succeed();
        });
    }

    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void theRailPiercesEverythingOnItsLineAndLessIntoPlayers(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, WeaponRegistry.RAIL_RIFLE.get(), 4);
        Mob[] line = {villager(helper, new BlockPos(3, 2, 4)), villager(helper, new BlockPos(4, 2, 4)), villager(helper, new BlockPos(5, 2, 4)),
                villager(helper, new BlockPos(6, 2, 4))};
        ServerPlayer target = player(helper);
        target.moveTo(helper.absoluteVec(Vec3.atBottomCenterOf(new BlockPos(7, 2, 4))));
        Weapons.setAiming(pilot, true);
        aimAt(pilot, line[3]);
        Weapons.pressTrigger(pilot);
        int charge = definition(helper, WeaponRegistry.RAIL_RIFLE.get()).ticks(WeaponDefinition.Param.CHARGE_TICKS);
        helper.runAfterDelay(charge + 1, () -> {
            float full = RebirthConfig.weapon("rail_rifle").damage().get().floatValue();
            float toVillager = full * Weapons.versus("rail_rifle", AmmoKind.STANDARD, line[0]);
            float toPlayer = full * Weapons.versus("rail_rifle", AmmoKind.STANDARD, target) * RebirthConfig.ENERGY_PVP.get().floatValue();
            Weapons.Shot shot = Weapons.releaseTrigger(pilot);
            helper.assertTrue(shot != null && shot.hits() == 5, "A full charge goes through all five on its line, got " + shot);
            helper.assertTrue(Math.abs(shot.damage() - (4 * toVillager + toPlayer)) < EPSILON,
                    "The player behind them takes the reduced damage: expected " + (4 * toVillager + toPlayer) + ", got " + shot.damage());
            helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 3, "One shot spent");
            level(helper).getServer().getPlayerList().remove(target);
            helper.succeed();
        });
    }

    private static net.minecraft.server.level.ServerLevel level(GameTestHelper helper) {
        return helper.getLevel();
    }

    @GameTest(template = WIDE)
    public static void theArcJumpsToStrangersButSparesTheShootersOwnMachines(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, WeaponRegistry.ARC_EMITTER.get(), 10);
        Mob first = villager(helper, new BlockPos(4, 2, 4));
        PowerArmorEntity own = helper.spawn(PowerArmorRegistry.POWER_ARMOR.get(), new BlockPos(6, 2, 4));
        own.setOwner(pilot.getUUID());
        Mob stranger = villager(helper, new BlockPos(6, 2, 6));
        Weapons.setAiming(pilot, true);
        aimAt(pilot, first);
        Weapons.Shot shot = Weapons.pressTrigger(pilot);
        helper.assertTrue(shot != null && shot.hits() == 2, "The arc jumps past the own armor to the stranger: " + shot);
        helper.assertTrue(first.getHealth() < first.getMaxHealth() && stranger.getHealth() < stranger.getMaxHealth(), "Both strangers are hurt");
        helper.succeed();
    }

    @GameTest(template = WIDE)
    public static void inAStormAnEnergyWeaponMayFailAndTheShotIsSpent(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, WeaponRegistry.ARC_EMITTER.get(), 10);
        Mob target = villager(helper, new BlockPos(4, 2, 4));
        aimAt(pilot, target);
        double chance = RebirthConfig.ENERGY_EMI_FAULT.get();
        RebirthConfig.ENERGY_EMI_FAULT.set(1.0);
        try {
            pilot.setData(TemperatureRegistry.EMI_LEVEL, 0.0f);
            Weapons.Shot calm = Weapons.pressTrigger(pilot);
            helper.assertTrue(calm != null && calm.hits() == 1, "Without interference it fires: " + calm);
            Weapons.releaseTrigger(pilot);
            float health = target.getHealth();
            pilot.setData(TemperatureRegistry.EMI_LEVEL, 1000.0f);
            helper.assertTrue(com.projectrebirth.environment.Emi.disturbed(pilot), "The pilot feels the storm");
            helper.runAfterDelay(RebirthConfig.weapon("arc_emitter").shotIntervalTicks().get() + 1, () -> {
                Weapons.Shot failed = Weapons.pressTrigger(pilot);
                RebirthConfig.ENERGY_EMI_FAULT.set(chance);
                helper.assertTrue(failed != null && failed.hits() == 0 && failed.pellets() == 0, "In the storm it fails: " + failed);
                helper.assertTrue(Weapons.ammoIn(pilot.getMainHandItem()) == 8, "and the shot is spent");
                helper.assertTrue(target.getHealth() == health, "nothing is hurt");
                pilot.setData(TemperatureRegistry.EMI_LEVEL, 0.0f);
                helper.succeed();
            });
        } catch (RuntimeException e) {
            RebirthConfig.ENERGY_EMI_FAULT.set(chance);
            throw e;
        }
    }

    @GameTest(template = WIDE)
    public static void theEmiScreenOfTheArmorKeepsTheStormBelowAFault(GameTestHelper helper) {
        // what a pilot feels of an ordinary storm (as EmiStormGameTests): with the screen it falls under the threshold, so no faults
        ServerPlayer pilot = pilot(helper, WeaponRegistry.ARC_EMITTER.get(), 1);
        float storm = 10.0f;
        helper.assertTrue(com.projectrebirth.environment.Emi.disturbs(com.projectrebirth.environment.Emi.felt(pilot, storm)), "Unscreened, the storm disturbs");
        PowerArmorEntity armor = (PowerArmorEntity) pilot.getVehicle();
        armor.setUpgrades(com.projectrebirth.upgrades.InstalledUpgrades.EMPTY.with(new com.projectrebirth.upgrades.InstalledUpgrades.Installed(
                java.util.Optional.of(com.projectrebirth.upgrades.ArmorSlot.CHEST_FRONT), new ItemStack(com.projectrebirth.upgrades.UpgradeRegistry.EMI_SCREEN.get()))));
        helper.assertFalse(com.projectrebirth.environment.Emi.disturbs(com.projectrebirth.environment.Emi.felt(pilot, storm)),
                "Screened, it does not (felt " + com.projectrebirth.environment.Emi.felt(pilot, storm) + ")");
        helper.succeed();
    }

    @GameTest(template = WIDE)
    public static void theSwitchTurnsTheEnergyWeaponsOff(GameTestHelper helper) {
        ServerPlayer pilot = pilot(helper, WeaponRegistry.ARC_EMITTER.get(), 10);
        Mob target = villager(helper, new BlockPos(4, 2, 4));
        aimAt(pilot, target);
        RebirthConfig.ENERGY_WEAPONS_ENABLED.set(false);
        Weapons.Shot off = Weapons.pressTrigger(pilot);
        RebirthConfig.ENERGY_WEAPONS_ENABLED.set(true);
        Weapons.releaseTrigger(pilot);
        helper.assertTrue(off == null && Weapons.ammoIn(pilot.getMainHandItem()) == 10, "Switched off it does not fire");
        helper.succeed();
    }

    @GameTest(template = WIDE, timeoutTicks = 200)
    public static void theStandChargesCellsFromABatteryNextToItAndDropsThem(GameTestHelper helper) {
        BlockPos stand = new BlockPos(4, 2, 4);
        BlockPos battery = new BlockPos(3, 2, 4);
        helper.setBlock(battery, com.projectrebirth.technology.TechBlocks.BATTERY.get().defaultBlockState()
                .setValue(com.projectrebirth.technology.energy.BatteryBlock.FACING, net.minecraft.core.Direction.EAST));
        var store = (com.projectrebirth.technology.energy.BatteryBlockEntity) helper.getBlockEntity(battery);
        store.energy().receiveEnergy(100000, false);
        helper.setBlock(stand, WeaponRegistry.CELL_CHARGER.get());
        CellChargerBlockEntity charger = (CellChargerBlockEntity) helper.getBlockEntity(stand);
        helper.assertTrue(charger.insert(cell(0)) && charger.insert(cell(0)), "Two cells go on the stand");
        helper.assertTrue(helper.getBlockState(stand).getValue(CellChargerBlock.CELLS) == 2, "and show on it");
        helper.runAfterDelay(60, () -> {
            int charged = EnergyCellItem.charge(charger.cell(0));
            helper.assertTrue(charged > 0 && EnergyCellItem.charge(charger.cell(1)) == charged, "Both cells charge alike, got " + charged);
            helper.assertTrue(charged <= 60 * RebirthConfig.CHARGER_RATE.get(), "no faster than the rate");
            ItemStack taken = charger.takeFullest();
            helper.assertTrue(EnergyCellItem.charge(taken) == charged && helper.getBlockState(stand).getValue(CellChargerBlock.CELLS) == 1, "One is taken off");
            helper.setBlock(stand, Blocks.AIR);
            long dropped = helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(stand)).inflate(2),
                    item -> item.getItem().is(WeaponRegistry.WEAPON_ENERGY_CELL.get())).size();
            helper.assertTrue(dropped == 1, "The cell left on a broken stand drops, got " + dropped);
            helper.succeed();
        });
    }

    @GameTest(template = WIDE, timeoutTicks = 100)
    public static void aChargingPadChargesACellInPlaceOfItsBattery(GameTestHelper helper) {
        BlockPos pad = new BlockPos(4, 2, 4);
        helper.setBlock(pad, com.projectrebirth.bodies.power.BodyPowerRegistry.CHARGING_PAD.get());
        var entity = (com.projectrebirth.bodies.power.ChargingPadBlockEntity) helper.getBlockEntity(pad);
        entity.energy().receiveEnergy(100000, false);
        entity.setBattery(cell(0));
        helper.runAfterDelay(20, () -> {
            helper.assertTrue(EnergyCellItem.charge(entity.battery()) > 0, "The cell in the pad charges");
            helper.succeed();
        });
    }

    @GameTest(template = WIDE)
    public static void energyWeaponsDoNotKillAnArmoredPlayerWithinHalfASecondExceptAFullRail(GameTestHelper helper) {
        // owner decision 8: the half-second rule holds for everything but the point-blank shotgun and a fully charged rail
        ServerPlayer victim = player(helper);
        var source = helper.getLevel().damageSources().source(WeaponRegistry.ENERGY);
        float pvp = RebirthConfig.ENERGY_PVP.get().floatValue();
        RebirthConfig.WeaponStats arc = RebirthConfig.weapon("arc_emitter");
        float hit = arc.damage().getDefault().floatValue() * Weapons.versus("arc_emitter", AmmoKind.STANDARD, com.projectrebirth.weapons.ProtectionClass.LIVING) * pvp;
        float dealt = net.minecraft.world.damagesource.CombatRules.getDamageAfterAbsorb(victim, hit, source, 15.0f, 0.0f);
        int shots = (int) Math.ceil(20.0f / dealt);
        double seconds = (shots - 1) * arc.shotIntervalTicks().getDefault() / 20.0;
        helper.assertTrue(seconds >= 0.5, "The arc emitter kills a player in iron armor in " + seconds + " s");
        helper.succeed();
    }
}
