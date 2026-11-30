package com.projectrebirth.weapons;

import org.jetbrains.annotations.Nullable;

import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.hostile.Gunnery;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Container;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * 1.10.0, block E: the guns of survivors in the hands of creatures: the combat androids of the garrison and the wanderers.
 * The same numbers as a player's (config weapons.&lt;id&gt; and the weapon data): damage by the protection class of the target,
 * the kind of rounds in the magazine, the spread of the shooter's body class; the magazine empties and is reloaded from the
 * shooter's own stock, or (wanderers) from rounds of its own that never run out.
 */
public final class NpcGuns {
    private NpcGuns() {
    }

    /** Whether this creature holds a survivor's gun it can fire: rounds in the magazine, or rounds to load. */
    public static boolean canFire(LivingEntity shooter, @Nullable Container stock) {
        ItemStack gun = shooter.getMainHandItem();
        if (!(gun.getItem() instanceof WeaponItem weapon) || !weapon.isSurvivor() || Weapons.statsOf(gun.getItem()) == null) {
            return false;
        }
        return Weapons.ammoIn(gun) > 0 || stock == null || roundsIn(shooter, gun, stock) != null;
    }

    /** The rounds this gun loads that lie in the stock: armor-piercing first, then standard. */
    @Nullable
    private static AmmoKind roundsIn(LivingEntity shooter, ItemStack gun, Container stock) {
        var definition = Weapons.definition(shooter.level().registryAccess(), gun.getItem()).orElse(null);
        if (definition == null) {
            return null;
        }
        for (AmmoKind kind : new AmmoKind[] {AmmoKind.ARMOR_PIERCING, AmmoKind.STANDARD}) {
            Item item = definition.ammoItem(kind);
            if (item != null && count(stock, item) > 0) {
                return kind;
            }
        }
        return null;
    }

    private static int count(Container stock, Item item) {
        int count = 0;
        for (int i = 0; i < stock.getContainerSize(); i++) {
            if (stock.getItem(i).is(item)) {
                count += stock.getItem(i).getCount();
            }
        }
        return count;
    }

    /**
     * One shot at the target, or a reload when the magazine is empty.
     *
     * @param gun    the gun itself (its magazine changes)
     * @param stock  where its rounds lie; null = rounds that never run out (wanderers)
     * @param damageScale how much stronger the shooter is (a wanderer of a later stage)
     * @param spreadScale how much its shots spread (its body class)
     * @return ticks until it may fire again (the shot interval, or the reload)
     */
    public static int fire(Mob shooter, LivingEntity target, ItemStack gun, @Nullable Container stock, float damageScale, float spreadScale) {
        RebirthConfig.WeaponStats stats = Weapons.statsOf(gun.getItem());
        if (stats == null) {
            return 20;
        }
        String id = BuiltInRegistries.ITEM.getKey(gun.getItem()).getPath();
        if (Weapons.ammoIn(gun) <= 0) {
            reload(shooter, gun, stock, stats);
            return WeaponModding.reloadTicks(gun, stats);
        }
        Weapons.setAmmo(gun, Weapons.ammoIn(gun) - 1);
        AmmoKind kind = Weapons.loadedKind(gun);
        float damage = stats.damage().get().floatValue() * WeaponModding.damage(gun) * damageScale * Weapons.versus(id, kind, target);
        WeaponRegistry.WeaponSounds sounds = WeaponRegistry.sounds(id);
        Gunnery.fire(shooter, shooter.getEyePosition().subtract(0.0, 0.2, 0.0), target, WeaponModding.spread(gun, stats, 0.0, false) * spreadScale, damage,
                WeaponModding.range(gun, stats), 1.0f, e -> true, SoundSource.HOSTILE, victim -> Weapons.applyKind(victim, kind),
                sounds == null ? null : sounds.shot().get());
        return stats.shotIntervalTicks().get();
    }

    private static void reload(Mob shooter, ItemStack gun, @Nullable Container stock, RebirthConfig.WeaponStats stats) {
        int magazine = WeaponModding.magazine(gun, stats);
        WeaponRegistry.WeaponSounds sounds = WeaponRegistry.sounds(BuiltInRegistries.ITEM.getKey(gun.getItem()).getPath());
        if (sounds != null) {
            shooter.playSound(sounds.reload().get(), 0.8f, 1.0f);
        }
        if (stock == null) {
            Weapons.setAmmo(gun, magazine);
            Weapons.setLoadedKind(gun, AmmoKind.STANDARD);
            return;
        }
        AmmoKind kind = roundsIn(shooter, gun, stock);
        var definition = Weapons.definition(shooter.level().registryAccess(), gun.getItem()).orElse(null);
        if (kind == null || definition == null) {
            return;
        }
        Item item = definition.ammoItem(kind);
        int taken = 0;
        for (int i = 0; i < stock.getContainerSize() && taken < magazine; i++) {
            ItemStack stack = stock.getItem(i);
            if (stack.is(item)) {
                int part = Math.min(magazine - taken, stack.getCount());
                stack.shrink(part);
                taken += part;
            }
        }
        stock.setChanged();
        Weapons.setAmmo(gun, taken);
        Weapons.setLoadedKind(gun, kind);
    }

    /** The spread of a creature's shots by its body class (an android), as for a player in that body. */
    public static float spreadOf(com.projectrebirth.bodies.BodyClass bodyClass) {
        var value = RebirthConfig.SURVIVOR_SPREAD_BODY.get(bodyClass.id());
        return value == null ? 1.0f : value.get().floatValue();
    }
}
