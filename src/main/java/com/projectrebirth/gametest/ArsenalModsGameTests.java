package com.projectrebirth.gametest;

import java.util.ArrayList;
import java.util.List;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.hostile.HostileRegistry;
import com.projectrebirth.hostile.MutatedHoundEntity;
import com.projectrebirth.powerarmor.PowerArmorRegistry;
import com.projectrebirth.technology.FabricationRecipe;
import com.projectrebirth.technology.Station;
import com.projectrebirth.technology.TechBlocks;
import com.projectrebirth.technology.TechRecipes;
import com.projectrebirth.weapons.BlueprintItem;
import com.projectrebirth.weapons.WeaponModSlot;
import com.projectrebirth.weapons.WeaponModType;
import com.projectrebirth.weapons.WeaponModding;
import com.projectrebirth.weapons.WeaponModdingMenu;
import com.projectrebirth.weapons.WeaponMods;
import com.projectrebirth.weapons.WeaponProjectile;
import com.projectrebirth.weapons.WeaponRegistry;
import com.projectrebirth.weapons.Weapons;

import net.minecraft.commands.arguments.EntityAnchorArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.crafting.SizedIngredient;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * 1.10.0, block G: weapon modifications: their items, recipes and blueprints, what fits where, what they change (magazine,
 * reload, range, spread, recoil, zoom, noise for the mutants), the underbarrel launcher, the flashlight, the window of the
 * workshop and the switch. Numbers are read from the config. Run with {@code .\gradlew runGameTestServer -PgameTests=projectrebirth_arsenal}.
 */
@GameTestHolder(PlanTests.ARSENAL)
@PrefixGameTestTemplate(false)
public class ArsenalModsGameTests {
    private static final String SMALL = "floor_5x5";
    private static final String WIDE = "floor_9x9";
    private static final double EPSILON = 1.0E-4;

    private static ServerPlayer survivor(GameTestHelper helper, BlockPos at, Item weapon, int rounds) {
        ServerPlayer player = helper.makeMockServerPlayerInLevel();
        player.setGameMode(GameType.SURVIVAL);
        player.moveTo(helper.absoluteVec(Vec3.atBottomCenterOf(at)));
        ItemStack stack = new ItemStack(weapon);
        Weapons.setAmmo(stack, rounds);
        player.getInventory().selected = 0;
        player.getInventory().setItem(0, stack);
        return player;
    }

    private static ItemStack with(Item weapon, WeaponModType... types) {
        ItemStack stack = new ItemStack(weapon);
        WeaponMods mods = WeaponMods.NONE;
        for (WeaponModType type : types) {
            mods = mods.with(type.slot(), type);
        }
        WeaponModding.set(stack, mods);
        return stack;
    }

    private static void fit(ServerPlayer player, WeaponModType... types) {
        WeaponMods mods = WeaponModding.of(player.getMainHandItem());
        for (WeaponModType type : types) {
            mods = mods.with(type.slot(), type);
        }
        WeaponModding.set(player.getMainHandItem(), mods);
    }

    private static ItemStack mod(WeaponModType type) {
        return WeaponModding.item(type);
    }

    private static double value(WeaponModType type, WeaponModType.Effect effect) {
        return WeaponModding.value(type, effect);
    }

    @GameTest(template = SMALL)
    public static void everyModificationHasAnItemARecipeAndBlueprintsAreKept(GameTestHelper helper) {
        var recipes = TechRecipes.recipesFor(helper.getLevel(), Station.WEAPON_WORKSHOP);
        for (WeaponModType type : WeaponModType.values()) {
            ItemStack item = mod(type);
            helper.assertFalse(item.isEmpty(), type.id() + " has an item");
            FabricationRecipe recipe = recipes.stream().map(holder -> holder.value()).filter(r -> r.result().is(item.getItem())).findFirst().orElse(null);
            helper.assertTrue(recipe != null, type.id() + " is made at the weapon workshop");
            boolean blueprint = recipe.ingredients().stream().anyMatch(FabricationRecipe::isKept);
            helper.assertTrue(blueprint == type.rare(), type.id() + (type.rare() ? " needs its blueprint" : " needs no blueprint"));
            if (type.rare()) {
                helper.assertTrue(WeaponRegistry.BLUEPRINTS.get(type).get() instanceof BlueprintItem, type.id() + " has a blueprint item");
                // the blueprint stays where it lies; everything else is used up
                List<ItemStack> inputs = new ArrayList<>();
                for (SizedIngredient ingredient : recipe.ingredients()) {
                    inputs.add(ingredient.ingredient().getItems()[0].copyWithCount(ingredient.count()));
                }
                helper.assertTrue(recipe.missing(inputs).isEmpty(), type.id() + ": the inputs cover the recipe");
                recipe.consume(inputs);
                long left = inputs.stream().filter(stack -> !stack.isEmpty()).count();
                helper.assertTrue(left == 1 && inputs.stream().anyMatch(stack -> stack.getItem() instanceof BlueprintItem), type.id() + ": only the blueprint is left");
            }
        }
        var access = helper.getLevel().registryAccess();
        for (Item weapon : List.of(WeaponRegistry.PISTOL.get(), WeaponRegistry.CARBINE.get(), WeaponRegistry.ASSAULT_RIFLE.get(), WeaponRegistry.ROCKET_LAUNCHER.get())) {
            helper.assertFalse(WeaponModding.slots(access, new ItemStack(weapon)).isEmpty(), weapon + " has places for modifications");
        }
        helper.assertTrue(WeaponModding.slots(access, new ItemStack(WeaponRegistry.HYDRAULIC_HAMMER.get())).isEmpty(), "A melee weapon has none");
        helper.assertTrue(WeaponModding.slots(access, new ItemStack(WeaponRegistry.CARBINE.get())).size() == 4, "The carbine has all four");
        helper.succeed();
    }

    @GameTest(template = SMALL)
    public static void theRulesSayWhatFitsWhere(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        ItemStack carbine = new ItemStack(WeaponRegistry.CARBINE.get());
        helper.assertTrue(WeaponModding.problem(access, carbine, mod(WeaponModType.OPTICAL_SIGHT), WeaponModSlot.SCOPE) == null, "A sight on the carbine");
        helper.assertTrue(WeaponModding.problem(access, carbine, mod(WeaponModType.OPTICAL_SIGHT), WeaponModSlot.BARREL) != null, "Not in the barrel slot");
        helper.assertTrue(WeaponModding.problem(access, carbine, mod(WeaponModType.UNDERBARREL_GRENADE_LAUNCHER), WeaponModSlot.UNDERBARREL) == null,
                "The underbarrel launcher on the carbine");
        ItemStack pistol = new ItemStack(WeaponRegistry.PISTOL.get());
        helper.assertTrue(WeaponModding.problem(access, pistol, mod(WeaponModType.UNDERBARREL_GRENADE_LAUNCHER), WeaponModSlot.UNDERBARREL) != null,
                "but not on the pistol");
        helper.assertTrue(WeaponModding.problem(access, pistol, mod(WeaponModType.OPTICAL_SIGHT), WeaponModSlot.SCOPE) != null, "nor a magnifying sight");
        helper.assertTrue(WeaponModding.problem(access, pistol, mod(WeaponModType.SUPPRESSOR), WeaponModSlot.BARREL) == null, "A suppressor on the pistol");
        ItemStack heavy = new ItemStack(WeaponRegistry.HEAVY_MACHINE_GUN.get());
        helper.assertTrue(WeaponModding.problem(access, heavy, mod(WeaponModType.SUPPRESSOR), WeaponModSlot.BARREL) != null, "No suppressor on the heavy machine gun");
        ItemStack rockets = new ItemStack(WeaponRegistry.ROCKET_LAUNCHER.get());
        helper.assertTrue(WeaponModding.problem(access, rockets, mod(WeaponModType.EXTENDED_MAGAZINE), WeaponModSlot.MAGAZINE) != null,
                "The rocket launcher has no magazine slot");
        helper.assertTrue(WeaponModding.problem(access, new ItemStack(net.minecraft.world.item.Items.STICK), mod(WeaponModType.COMPENSATOR), WeaponModSlot.BARREL) != null,
                "Nothing on what is not a weapon");
        helper.succeed();
    }

    @GameTest(template = SMALL)
    public static void modificationsStayWithTheWeaponWhenSaved(GameTestHelper helper) {
        var access = helper.getLevel().registryAccess();
        ItemStack carbine = with(WeaponRegistry.CARBINE.get(), WeaponModType.THERMAL_SIGHT, WeaponModType.SUPPRESSOR, WeaponModType.QUICK_MAGAZINE);
        Weapons.setAmmo(carbine, 7);
        ItemStack loaded = ItemStack.parse(access, carbine.save(access)).orElseThrow();
        helper.assertTrue(WeaponModding.of(loaded).equals(WeaponModding.of(carbine)) && WeaponModding.of(loaded).fitted().size() == 3,
                "Saved and loaded with its three modifications, got " + WeaponModding.of(loaded));
        helper.assertTrue(Weapons.ammoIn(loaded) == 7, "and its rounds");
        helper.assertTrue(WeaponModding.of(new ItemStack(WeaponRegistry.CARBINE.get())).isEmpty(), "A weapon of 1.9 has none");
        helper.succeed();
    }

    @GameTest(template = SMALL)
    public static void aBigMagazineHoldsMoreAndAQuickOneLoadsFaster(GameTestHelper helper) {
        RebirthConfig.WeaponStats stats = RebirthConfig.weapon("pistol");
        int base = stats.magazine().get();
        int big = (int) Math.round(base * value(WeaponModType.EXTENDED_MAGAZINE, WeaponModType.Effect.MAGAZINE));
        helper.assertTrue(WeaponModding.magazine(with(WeaponRegistry.PISTOL.get(), WeaponModType.EXTENDED_MAGAZINE), stats) == big && big > base,
                "The extended magazine holds " + big + " instead of " + base);
        int quick = WeaponModding.reloadTicks(with(WeaponRegistry.PISTOL.get(), WeaponModType.QUICK_MAGAZINE), stats);
        helper.assertTrue(quick < stats.reloadTicks().get(), "The quick magazine reloads in " + quick + " ticks instead of " + stats.reloadTicks().get());
        ServerPlayer walker = survivor(helper, new BlockPos(1, 2, 1), WeaponRegistry.PISTOL.get(), 0);
        fit(walker, WeaponModType.EXTENDED_MAGAZINE);
        walker.getInventory().add(new ItemStack(WeaponRegistry.PISTOL_AMMO.get(), 64));
        helper.assertTrue(Weapons.startReload(walker), "Reloads");
        int ticks = WeaponModding.reloadTicks(walker.getMainHandItem(), stats);
        helper.runAfterDelay(ticks + 1, () -> {
            Weapons.tick(walker);
            helper.assertTrue(Weapons.ammoIn(walker.getMainHandItem()) == big, "Filled to " + big + ", got " + Weapons.ammoIn(walker.getMainHandItem()));
            helper.succeed();
        });
    }

    @GameTest(template = SMALL)
    public static void barrelsAndSightsChangeTheirNumbers(GameTestHelper helper) {
        RebirthConfig.WeaponStats stats = RebirthConfig.weapon("carbine");
        ItemStack plain = new ItemStack(WeaponRegistry.CARBINE.get());
        ItemStack longBarrel = with(WeaponRegistry.CARBINE.get(), WeaponModType.EXTENDED_BARREL);
        double far = stats.range().get();
        helper.assertTrue(WeaponModding.range(longBarrel, stats) > stats.range().get(), "A long barrel reaches further");
        helper.assertTrue(Weapons.damageAt(longBarrel, stats, far) > Weapons.damageAt(plain, stats, far) + EPSILON, "and keeps more damage far away");
        ItemStack collimator = with(WeaponRegistry.CARBINE.get(), WeaponModType.COLLIMATOR_SIGHT);
        helper.assertTrue(WeaponModding.spread(collimator, stats, 0.0, true) < WeaponModding.spread(plain, stats, 0.0, true) - EPSILON, "A collimator narrows the aimed spread");
        helper.assertTrue(Math.abs(WeaponModding.spread(collimator, stats, 0.0, false) - WeaponModding.spread(plain, stats, 0.0, false)) < EPSILON,
                "but not from the hip");
        ItemStack laser = with(WeaponRegistry.CARBINE.get(), WeaponModType.LASER_SIGHT);
        helper.assertTrue(WeaponModding.spread(laser, stats, 0.0, false) < WeaponModding.spread(plain, stats, 0.0, false) - EPSILON, "A laser narrows the spread from the hip");
        helper.assertTrue(WeaponModding.recoil(with(WeaponRegistry.CARBINE.get(), WeaponModType.COMPENSATOR)) < 1.0f, "A compensator takes some recoil");
        ItemStack optic = with(WeaponRegistry.CARBINE.get(), WeaponModType.OPTICAL_SIGHT);
        helper.assertTrue(WeaponModding.scoped(optic, false) && !WeaponModding.scoped(plain, false), "An optical sight gives a scope");
        helper.assertTrue(Math.abs(WeaponModding.scopePower(optic, false, 1.0f) - value(WeaponModType.OPTICAL_SIGHT, WeaponModType.Effect.ZOOM)) < EPSILON, "of its zoom");
        ItemStack suppressed = with(WeaponRegistry.CARBINE.get(), WeaponModType.SUPPRESSOR);
        helper.assertTrue(Weapons.damageAt(suppressed, stats, 1.0) < Weapons.damageAt(plain, stats, 1.0), "A suppressor takes a little damage");
        helper.succeed();
    }

    @GameTest(template = WIDE)
    public static void aSuppressedShotIsHeardFromLessFar(GameTestHelper helper) {
        int hearing = RebirthConfig.MUTANT_GUNSHOT_HEARING.get();
        RebirthConfig.MUTANT_GUNSHOT_HEARING.set(8);
        try {
            // the hound stands 6 blocks away: inside 8, outside 8 x the suppressor's noise
            MutatedHoundEntity hound = helper.spawn(HostileRegistry.MUTATED_HOUND.get(), new BlockPos(7, 2, 1));
            ServerPlayer quiet = survivor(helper, new BlockPos(1, 2, 1), WeaponRegistry.PISTOL.get(), 5);
            fit(quiet, WeaponModType.SUPPRESSOR);
            quiet.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(1.5, 2.0, 8.5)));
            hound.setTarget(null);
            helper.assertTrue(Weapons.pressTrigger(quiet) != null, "The suppressed pistol fires");
            Weapons.releaseTrigger(quiet);
            helper.assertTrue(hound.getTarget() == null, "The hound did not hear the suppressed shot");
            ServerPlayer loud = survivor(helper, new BlockPos(1, 2, 2), WeaponRegistry.PISTOL.get(), 5);
            loud.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(1.5, 2.0, 8.5)));
            helper.assertTrue(Weapons.pressTrigger(loud) != null, "The plain pistol fires");
            Weapons.releaseTrigger(loud);
            helper.assertTrue(hound.getTarget() == loud, "The hound comes to the loud shot; its target " + hound.getTarget() + ", alive " + hound.isAlive()
                    + ", distance " + Math.sqrt(hound.distanceToSqr(loud)) + ", hearing " + RebirthConfig.MUTANT_GUNSHOT_HEARING.get() + ", creative " + loud.isCreative()
                    + ", in level " + (hound.level() == loud.level()));
            RebirthConfig.MUTANT_GUNSHOT_HEARING.set(0);
            hound.setTarget(null);
            ServerPlayer third = survivor(helper, new BlockPos(2, 2, 2), WeaponRegistry.PISTOL.get(), 5);
            third.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(2.5, 2.0, 8.5)));
            Weapons.pressTrigger(third);
            Weapons.releaseTrigger(third);
            helper.assertTrue(hound.getTarget() == null, "Hearing of shots off: nobody comes");
        } finally {
            RebirthConfig.MUTANT_GUNSHOT_HEARING.set(hearing);
        }
        helper.succeed();
    }

    @GameTest(template = WIDE)
    public static void theUnderbarrelLauncherFiresAGrenadeFromTheInventory(GameTestHelper helper) {
        ServerPlayer walker = survivor(helper, new BlockPos(1, 2, 1), WeaponRegistry.CARBINE.get(), 10);
        walker.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(4.5, 4.0, 8.5)));
        helper.assertFalse(Weapons.fireUnderbarrel(walker), "Without the modification nothing fires");
        fit(walker, WeaponModType.UNDERBARREL_GRENADE_LAUNCHER);
        helper.assertFalse(Weapons.fireUnderbarrel(walker), "Without grenades nothing fires");
        walker.getInventory().add(new ItemStack(WeaponRegistry.GRENADE.get(), 2));
        helper.assertTrue(Weapons.fireUnderbarrel(walker), "A grenade leaves the underbarrel launcher");
        helper.assertTrue(walker.getInventory().countItem(WeaponRegistry.GRENADE.get()) == 1, "One grenade is used");
        helper.assertTrue(Weapons.ammoIn(walker.getMainHandItem()) == 10, "The carbine's own rounds are not");
        AABB around = new AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12.0);
        helper.assertFalse(helper.getLevel().getEntitiesOfClass(WeaponProjectile.class, around).isEmpty(), "The grenade flies");
        helper.assertFalse(Weapons.fireUnderbarrel(walker), "The next one waits for the pause");
        helper.getLevel().getEntitiesOfClass(WeaponProjectile.class, around).forEach(projectile -> projectile.discard());
        helper.succeed();
    }

    @GameTest(template = WIDE)
    public static void theFlashlightLightsWhereTheWeaponPoints(GameTestHelper helper) {
        ServerPlayer walker = survivor(helper, new BlockPos(1, 2, 4), WeaponRegistry.PISTOL.get(), 0);
        fit(walker, WeaponModType.FLASHLIGHT);
        walker.lookAt(EntityAnchorArgument.Anchor.EYES, helper.absoluteVec(new Vec3(6.5, 1.0, 4.5)));
        Weapons.updateFlashlight(walker);
        BlockPos light = Weapons.flashlightAt(walker);
        helper.assertTrue(light != null && helper.getLevel().getBlockState(light).is(PowerArmorRegistry.FLOODLIGHT_LIGHT.get()), "The flashlight lights the floor ahead, at " + light);
        walker.getInventory().setItem(0, ItemStack.EMPTY);
        Weapons.updateFlashlight(walker);
        helper.assertTrue(Weapons.flashlightAt(walker) == null && !helper.getLevel().getBlockState(light).is(PowerArmorRegistry.FLOODLIGHT_LIGHT.get()),
                "Put away, the light goes out");
        helper.succeed();
    }

    @GameTest(template = SMALL)
    public static void theWorkshopWindowFitsTakesOffAndGivesTheWeaponBack(GameTestHelper helper) {
        BlockPos at = new BlockPos(2, 2, 2);
        helper.setBlock(at, TechBlocks.STATIONS.get(Station.WEAPON_WORKSHOP).get());
        ServerPlayer player = survivor(helper, new BlockPos(1, 2, 1), WeaponRegistry.PISTOL_AMMO.get(), 0);
        player.getInventory().setItem(0, ItemStack.EMPTY);
        WeaponModdingMenu menu = new WeaponModdingMenu(1, player.getInventory(), helper.absolutePos(at));
        helper.assertTrue(menu.stillValid(player), "Next to the workshop the window works");
        RebirthConfig.WeaponStats stats = RebirthConfig.weapon("pistol");
        ItemStack pistol = with(WeaponRegistry.PISTOL.get(), WeaponModType.EXTENDED_MAGAZINE);
        int full = WeaponModding.magazine(pistol, stats);
        Weapons.setAmmo(pistol, full);
        menu.getSlot(0).set(pistol);
        var magazine = menu.getSlot(WeaponModdingMenu.FIRST_MOD + WeaponModSlot.MAGAZINE.ordinal());
        var underbarrel = menu.getSlot(WeaponModdingMenu.FIRST_MOD + WeaponModSlot.UNDERBARREL.ordinal());
        helper.assertTrue(magazine.getItem().is(mod(WeaponModType.EXTENDED_MAGAZINE).getItem()), "The window shows the fitted magazine");
        helper.assertFalse(underbarrel.mayPlace(mod(WeaponModType.UNDERBARREL_GRENADE_LAUNCHER)), "and refuses what does not fit");
        helper.assertTrue(underbarrel.mayPlace(mod(WeaponModType.LASER_SIGHT)), "but takes what does");
        underbarrel.set(mod(WeaponModType.LASER_SIGHT));
        helper.assertTrue(WeaponModding.of(menu.weapon()).has(WeaponModType.LASER_SIGHT), "Put in: fitted");
        ItemStack taken = magazine.remove(1);
        helper.assertTrue(taken.is(mod(WeaponModType.EXTENDED_MAGAZINE).getItem()) && WeaponModding.of(menu.weapon()).in(WeaponModSlot.MAGAZINE) == null,
                "Taken out: off the weapon and into the hand");
        int base = stats.magazine().get();
        helper.assertTrue(Weapons.ammoIn(menu.weapon()) == base, "The rounds over the normal magazine come out");
        helper.assertTrue(player.getInventory().countItem(WeaponRegistry.PISTOL_AMMO.get()) == full - base, "into the inventory");
        ItemStack out = menu.getSlot(0).remove(1);
        menu.getSlot(0).set(new ItemStack(WeaponRegistry.ROCKET_LAUNCHER.get()));
        helper.assertFalse(magazine.isActive(), "The rocket launcher has no magazine slot: closed");
        menu.getSlot(0).set(out);
        helper.assertTrue(WeaponModding.of(menu.weapon()).has(WeaponModType.LASER_SIGHT), "The pistol came back with its laser");
        menu.removed(player);
        helper.assertTrue(player.getInventory().countItem(WeaponRegistry.PISTOL.get()) == 1, "Closing the window gives the weapon back");
        helper.succeed();
    }

    @GameTest(template = SMALL)
    public static void theSwitchTurnsModificationsOff(GameTestHelper helper) {
        RebirthConfig.WeaponStats stats = RebirthConfig.weapon("pistol");
        ItemStack big = with(WeaponRegistry.PISTOL.get(), WeaponModType.EXTENDED_MAGAZINE);
        var access = helper.getLevel().registryAccess();
        RebirthConfig.WEAPON_MODS_ENABLED.set(false);
        try {
            helper.assertTrue(WeaponModding.magazine(big, stats) == stats.magazine().get(), "Off: a fitted modification does nothing");
            helper.assertTrue(WeaponModding.problem(access, new ItemStack(WeaponRegistry.PISTOL.get()), mod(WeaponModType.COMPENSATOR), WeaponModSlot.BARREL) != null,
                    "and nothing can be fitted");
            helper.assertTrue(WeaponModding.of(big).has(WeaponModType.EXTENDED_MAGAZINE), "but it stays on the weapon");
        } finally {
            RebirthConfig.WEAPON_MODS_ENABLED.set(true);
        }
        helper.assertTrue(WeaponModding.magazine(big, stats) > stats.magazine().get(), "On again: it works");
        helper.succeed();
    }
}
