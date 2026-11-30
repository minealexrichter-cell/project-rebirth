package com.projectrebirth.weapons;

import java.util.LinkedHashMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.projectrebirth.ProjectRebirth;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;

/**
 * The weapon modifications (1.10.0, block G). Each one fits one {@link WeaponModSlot}; what it changes is a set of named
 * numbers whose values are in the server config, section weapons.mods.&lt;id&gt; (a multiplier of 1 changes nothing).
 * A modification that only some weapons take names an item tag those weapons are in.
 */
public enum WeaponModType {
    COLLIMATOR_SIGHT("collimator_sight", WeaponModSlot.SCOPE, false, null, Map.of(Effect.AIM_SPREAD, 0.7)),
    OPTICAL_SIGHT("optical_sight", WeaponModSlot.SCOPE, false, "takes_magnified_sight", Map.of(Effect.ZOOM, 2.0, Effect.AIM_SPREAD, 0.5)),
    /** Highlights the living through walls while aiming (client); rare, made from a blueprint. */
    THERMAL_SIGHT("thermal_sight", WeaponModSlot.SCOPE, true, "takes_magnified_sight", Map.of(Effect.ZOOM, 1.5, Effect.AIM_SPREAD, 0.6, Effect.HIGHLIGHT_RANGE, 48.0)),
    COMPENSATOR("compensator", WeaponModSlot.BARREL, false, null, Map.of(Effect.RECOIL, 0.6, Effect.SPREAD_PER_SHOT, 0.6)),
    /** Quieter: mutants hear the shots from less far, the noise of the place grows less; a little weaker. Rare. */
    SUPPRESSOR("suppressor", WeaponModSlot.BARREL, true, "takes_suppressor", Map.of(Effect.NOISE, 0.35, Effect.DAMAGE, 0.9, Effect.VOLUME, 0.35)),
    EXTENDED_BARREL("extended_barrel", WeaponModSlot.BARREL, false, null, Map.of(Effect.RANGE, 1.3, Effect.SPREAD, 0.85)),
    EXTENDED_MAGAZINE("extended_magazine", WeaponModSlot.MAGAZINE, false, null, Map.of(Effect.MAGAZINE, 1.5, Effect.RELOAD, 1.2)),
    QUICK_MAGAZINE("quick_magazine", WeaponModSlot.MAGAZINE, false, null, Map.of(Effect.RELOAD, 0.6)),
    /** Lights the way ahead of the weapon (client). */
    FLASHLIGHT("weapon_flashlight", WeaponModSlot.UNDERBARREL, false, null, Map.of(Effect.REACH, 24.0)),
    /** A red beam to the point of aim; shots from the hip scatter less. */
    LASER_SIGHT("laser_sight", WeaponModSlot.UNDERBARREL, false, null, Map.of(Effect.HIP_SPREAD, 0.6, Effect.REACH, 48.0)),
    /** One grenade under the barrel of a rifle, fired by its own key. Rare. */
    UNDERBARREL_GRENADE_LAUNCHER("underbarrel_grenade_launcher", WeaponModSlot.UNDERBARREL, true, "takes_underbarrel_launcher",
            Map.of(Effect.GRENADE_DAMAGE, 14.0, Effect.COOLDOWN, 50.0));

    /** The numbers a modification changes. Multipliers unless said otherwise. */
    public enum Effect {
        /** Spread while aiming. */
        AIM_SPREAD("aimSpread"),
        /** Spread from the hip (not aiming). */
        HIP_SPREAD("hipSpread"),
        /** Spread always. */
        SPREAD("spread"),
        /** How much closer the view comes while aiming (a value, not a multiplier): the weapon then has a scope. */
        ZOOM("zoom"),
        RECOIL("recoil"),
        SPREAD_PER_SHOT("spreadPerShot"),
        /** How far the noise of a shot carries. */
        NOISE("noise"),
        /** Volume of the shot. */
        VOLUME("volume"),
        DAMAGE("damage"),
        RANGE("range"),
        MAGAZINE("magazine"),
        RELOAD("reload"),
        /** Blocks (a value): how far a beam or light reaches, or how far the thermal sight shows the living. */
        REACH("reach"),
        HIGHLIGHT_RANGE("highlightRange"),
        /** Damage (a value) of an underbarrel grenade at the middle of its burst. */
        GRENADE_DAMAGE("grenadeDamage"),
        /** Ticks (a value) between two shots of an underbarrel launcher. */
        COOLDOWN("cooldownTicks");

        public final String key;

        Effect(String key) {
            this.key = key;
        }
    }

    private final String id;
    private final WeaponModSlot slot;
    private final boolean rare;
    @Nullable
    private final TagKey<Item> onlyFor;
    private final Map<Effect, Double> defaults;

    WeaponModType(String id, WeaponModSlot slot, boolean rare, @Nullable String onlyFor, Map<Effect, Double> defaults) {
        this.id = id;
        this.slot = slot;
        this.rare = rare;
        this.onlyFor = onlyFor == null ? null : TagKey.create(Registries.ITEM, ProjectRebirth.id(onlyFor));
        // a fixed order, so that the config file and the tooltips list them the same way every time
        Map<Effect, Double> ordered = new LinkedHashMap<>();
        for (Effect effect : Effect.values()) {
            if (defaults.containsKey(effect)) {
                ordered.put(effect, defaults.get(effect));
            }
        }
        this.defaults = ordered;
    }

    public String id() {
        return id;
    }

    public WeaponModSlot slot() {
        return slot;
    }

    /** Made only with a blueprint found in ruins, from wanderers and in the nodes of the machine mind. */
    public boolean rare() {
        return rare;
    }

    /** The tag of the weapons that take it, or null when every weapon with its slot does. */
    @Nullable
    public TagKey<Item> onlyFor() {
        return onlyFor;
    }

    /** The numbers it changes with their defaults, in a fixed order. */
    public Map<Effect, Double> defaults() {
        return defaults;
    }

    public String translationKey() {
        return "item.projectrebirth." + id;
    }
}
