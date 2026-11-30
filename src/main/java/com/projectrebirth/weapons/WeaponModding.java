package com.projectrebirth.weapons;

import org.jetbrains.annotations.Nullable;

import com.projectrebirth.config.RebirthConfig;

import net.minecraft.core.RegistryAccess;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/**
 * The rules of weapon modifications (1.10.0, block G), shared by the server and the client: what a weapon with its fitted
 * modifications does (magazine, reload, range, spread, recoil, noise, damage, zoom), and what may be fitted where.
 * Every number of a modification is in the config, section weapons.mods; with the section off, fitted ones do nothing.
 */
public final class WeaponModding {
    private WeaponModding() {
    }

    public static boolean enabled() {
        return !RebirthConfig.SERVER_SPEC.isLoaded() || RebirthConfig.WEAPON_MODS_ENABLED.get();
    }

    /** The number of a modification from the config (its default before the config is loaded). */
    public static double value(WeaponModType type, WeaponModType.Effect effect) {
        if (RebirthConfig.SERVER_SPEC.isLoaded()) {
            var values = RebirthConfig.WEAPON_MOD_VALUES.get(type);
            if (values != null && values.containsKey(effect)) {
                return values.get(effect).get();
            }
        }
        return type.defaults().getOrDefault(effect, 1.0);
    }

    public static WeaponMods of(ItemStack weapon) {
        return weapon.getOrDefault(WeaponRegistry.WEAPON_MODS.get(), WeaponMods.NONE);
    }

    public static void set(ItemStack weapon, WeaponMods mods) {
        if (mods.isEmpty()) {
            weapon.remove(WeaponRegistry.WEAPON_MODS.get());
        } else {
            weapon.set(WeaponRegistry.WEAPON_MODS.get(), mods);
        }
    }

    /** Whether this weapon has the modification fitted and the modifications work. */
    public static boolean has(ItemStack weapon, WeaponModType type) {
        return enabled() && of(weapon).has(type);
    }

    /** The product of one effect of all fitted modifications that have it; 1 when none has. */
    public static double multiplier(ItemStack weapon, WeaponModType.Effect effect) {
        if (!enabled()) {
            return 1.0;
        }
        double result = 1.0;
        for (WeaponModType type : of(weapon).fitted().values()) {
            if (type.defaults().containsKey(effect)) {
                result *= value(type, effect);
            }
        }
        return result;
    }

    /** The value of an effect of the fitted modification that has it (zoom, reach), or 0. */
    public static double valueOf(ItemStack weapon, WeaponModType.Effect effect) {
        if (!enabled()) {
            return 0.0;
        }
        double best = 0.0;
        for (WeaponModType type : of(weapon).fitted().values()) {
            if (type.defaults().containsKey(effect)) {
                best = Math.max(best, value(type, effect));
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ what the weapon does

    public static int magazine(ItemStack weapon, RebirthConfig.WeaponStats stats) {
        return Math.max(1, (int) Math.round(stats.magazine().get() * multiplier(weapon, WeaponModType.Effect.MAGAZINE)));
    }

    public static int reloadTicks(ItemStack weapon, RebirthConfig.WeaponStats stats) {
        return Math.max(1, (int) Math.round(stats.reloadTicks().get() * multiplier(weapon, WeaponModType.Effect.RELOAD)));
    }

    public static double range(ItemStack weapon, RebirthConfig.WeaponStats stats) {
        return stats.range().get() * multiplier(weapon, WeaponModType.Effect.RANGE);
    }

    /** The spread of the next shot before the shooter's own skill: the weapon's own, its burst, aiming and the modifications. */
    public static double spread(ItemStack weapon, RebirthConfig.WeaponStats stats, double extraSpread, boolean aiming) {
        double spread = (stats.spreadDegrees().get() + extraSpread) * multiplier(weapon, WeaponModType.Effect.SPREAD);
        return aiming ? spread * stats.aimSpreadMultiplier().get() * multiplier(weapon, WeaponModType.Effect.AIM_SPREAD)
                : spread * multiplier(weapon, WeaponModType.Effect.HIP_SPREAD);
    }

    public static float spreadPerShot(ItemStack weapon, RebirthConfig.WeaponStats stats) {
        return (float) (stats.spreadPerShot().get() * multiplier(weapon, WeaponModType.Effect.SPREAD_PER_SHOT));
    }

    public static float recoil(ItemStack weapon) {
        return (float) multiplier(weapon, WeaponModType.Effect.RECOIL);
    }

    /** Damage of the weapon's shots (a suppressor takes a little). */
    public static float damage(ItemStack weapon) {
        return (float) multiplier(weapon, WeaponModType.Effect.DAMAGE);
    }

    public static float noise(ItemStack weapon) {
        return (float) multiplier(weapon, WeaponModType.Effect.NOISE);
    }

    public static float volume(ItemStack weapon) {
        return (float) multiplier(weapon, WeaponModType.Effect.VOLUME);
    }

    /** A suppressor hides the flash too. */
    public static boolean suppressed(ItemStack weapon) {
        return has(weapon, WeaponModType.SUPPRESSOR);
    }

    /** Whether aiming brings the view closer: the weapon's own scope or a magnifying sight. */
    public static boolean scoped(ItemStack weapon, boolean ownScope) {
        return ownScope || valueOf(weapon, WeaponModType.Effect.ZOOM) > 0.0;
    }

    /** How much closer than the usual scope: the stronger of the weapon's own and the sight's. */
    public static float scopePower(ItemStack weapon, boolean ownScope, float ownPower) {
        return (float) Math.max(ownScope ? ownPower : 0.0, valueOf(weapon, WeaponModType.Effect.ZOOM));
    }

    // ------------------------------------------------------------------ what may be fitted

    /** Why this modification cannot be fitted to this weapon in this slot, or null when it can. */
    @Nullable
    public static Component problem(RegistryAccess access, ItemStack weapon, ItemStack mod, WeaponModSlot slot) {
        if (!enabled()) {
            return Component.translatable("message.projectrebirth.weapon_mod.disabled");
        }
        if (!(weapon.getItem() instanceof WeaponItem)) {
            return Component.translatable("message.projectrebirth.weapon_mod.no_weapon");
        }
        if (!(mod.getItem() instanceof WeaponModItem item)) {
            return Component.translatable("message.projectrebirth.weapon_mod.not_mod");
        }
        WeaponModType type = item.type();
        if (type.slot() != slot) {
            return Component.translatable("message.projectrebirth.weapon_mod.wrong_slot", Component.translatable(type.slot().translationKey()));
        }
        boolean hasSlot = Weapons.definition(access, weapon.getItem()).map(definition -> definition.modSlots().contains(slot)).orElse(false);
        if (!hasSlot) {
            return Component.translatable("message.projectrebirth.weapon_mod.no_slot", Component.translatable(slot.translationKey()));
        }
        if (type.onlyFor() != null && !weapon.is(type.onlyFor())) {
            return Component.translatable("tooltip.projectrebirth.weapon_mod.only." + type.onlyFor().location().getPath());
        }
        return null;
    }

    /** The slots of this weapon, in their order; none for an item that is not a weapon. */
    public static java.util.List<WeaponModSlot> slots(RegistryAccess access, ItemStack weapon) {
        return Weapons.definition(access, weapon.getItem()).map(WeaponDefinition::modSlots).orElse(java.util.List.of());
    }

    /** The item of a modification. */
    public static ItemStack item(WeaponModType type) {
        var item = WeaponRegistry.MOD_ITEMS.get(type);
        return item == null ? ItemStack.EMPTY : new ItemStack(item.get());
    }
}
