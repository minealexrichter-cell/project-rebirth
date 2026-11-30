package com.projectrebirth.weapons;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/**
 * What kind of weapon an item is, read from data/&lt;namespace&gt;/projectrebirth/weapon/&lt;item id&gt;.json. How strong it
 * is belongs to the server config, section weapons.&lt;item id&gt;; how its way of firing behaves (spin-up time, charge,
 * flight of a projectile, cone of a stream, jumps of an arc, swing of a blow) is in {@code params} here.
 *
 * @param ammo     the standard rounds of this weapon; none for a melee weapon
 * @param fireMode one shot per press, or shots for as long as the trigger is held
 * @param reload   the whole magazine at once, or round by round
 * @param scope    aiming also zooms in
 * @param method   how it fires (1.10.0); the three guns of 1.2 are instant rays
 * @param params   the numbers of the method, see {@link Param}; a missing one takes its default
 * @param variants the other kinds of rounds it loads (1.10.0): armor-piercing, incendiary, EMP
 * @param weight   what it costs to carry in the hands of an armor (1.10.0); nothing while it hangs on a mount
 * @param display  how the helmet shows the magazine: rounds, fuel or energy
 * @param modSlots where modifications are fitted (1.10.0, block G); none for a weapon that takes none
 */
public record WeaponDefinition(Optional<Holder<Item>> ammo, FireMode fireMode, ReloadMode reload, boolean scope, FireMethod method,
                               Map<String, Float> params, Map<AmmoKind, Holder<Item>> variants, Weight weight, Display display,
                               java.util.List<WeaponModSlot> modSlots) {
    public static final Codec<WeaponDefinition> CODEC = RecordCodecBuilder.<WeaponDefinition>create(instance -> instance.group(
            BuiltInRegistries.ITEM.holderByNameCodec().optionalFieldOf("ammo").forGetter(WeaponDefinition::ammo),
            FireMode.CODEC.optionalFieldOf("fire_mode", FireMode.SEMI_AUTOMATIC).forGetter(WeaponDefinition::fireMode),
            ReloadMode.CODEC.optionalFieldOf("reload", ReloadMode.MAGAZINE).forGetter(WeaponDefinition::reload),
            Codec.BOOL.optionalFieldOf("scope", false).forGetter(WeaponDefinition::scope),
            FireMethod.CODEC.optionalFieldOf("method", FireMethod.HITSCAN).forGetter(WeaponDefinition::method),
            Codec.unboundedMap(Codec.STRING, Codec.FLOAT).optionalFieldOf("params", Map.of()).forGetter(WeaponDefinition::params),
            Codec.unboundedMap(AmmoKind.CODEC, BuiltInRegistries.ITEM.holderByNameCodec()).optionalFieldOf("variants", Map.of())
                    .forGetter(WeaponDefinition::variants),
            Weight.CODEC.optionalFieldOf("weight", Weight.NONE).forGetter(WeaponDefinition::weight),
            Display.CODEC.optionalFieldOf("display", Display.ROUNDS).forGetter(WeaponDefinition::display),
            WeaponModSlot.CODEC.listOf().optionalFieldOf("mod_slots", java.util.List.of()).forGetter(WeaponDefinition::modSlots)
    ).apply(instance, WeaponDefinition::new)).validate(WeaponDefinition::validate);

    /** The guns of 1.2: an instant ray, no variants, no weight. */
    public static WeaponDefinition simple(Holder<Item> ammo, FireMode fireMode, ReloadMode reload, boolean scope) {
        return new WeaponDefinition(Optional.of(ammo), fireMode, reload, scope, FireMethod.HITSCAN, Map.of(), Map.of(), Weight.NONE, Display.ROUNDS, java.util.List.of());
    }

    private static DataResult<WeaponDefinition> validate(WeaponDefinition definition) {
        for (String key : definition.params().keySet()) {
            if (!Param.KEYS.contains(key)) {
                return DataResult.error(() -> "Unknown weapon param " + key + "; known: " + Param.KEYS);
            }
        }
        if (definition.ammo().isEmpty() && definition.method() != FireMethod.MELEE) {
            return DataResult.error(() -> "Only a melee weapon may have no ammo");
        }
        if (definition.variants().containsKey(AmmoKind.STANDARD)) {
            return DataResult.error(() -> "The standard rounds are \"ammo\", not a variant");
        }
        return DataResult.success(definition);
    }

    /** The same weapon fired another way; for tests and data packs that build on a gun. */
    public WeaponDefinition withMethod(FireMethod method, Map<String, Float> params) {
        return new WeaponDefinition(ammo, fireMode, reload, scope, method, params, variants, weight, display, modSlots);
    }

    public WeaponDefinition withVariants(Map<AmmoKind, Holder<Item>> variants) {
        return new WeaponDefinition(ammo, fireMode, reload, scope, method, params, variants, weight, display, modSlots);
    }

    public WeaponDefinition withModSlots(java.util.List<WeaponModSlot> modSlots) {
        return new WeaponDefinition(ammo, fireMode, reload, scope, method, params, variants, weight, display, modSlots);
    }

    public WeaponDefinition withWeight(Weight weight) {
        return new WeaponDefinition(ammo, fireMode, reload, scope, method, params, variants, weight, display, modSlots);
    }

    /** The standard rounds, or air for a melee weapon. */
    public Item ammoItem() {
        return ammo.map(Holder::value).orElse(Items.AIR);
    }

    /** The rounds of a kind, or null if this weapon does not load that kind. */
    @Nullable
    public Item ammoItem(AmmoKind kind) {
        if (kind == AmmoKind.STANDARD) {
            return ammo.map(Holder::value).orElse(null);
        }
        Holder<Item> variant = variants.get(kind);
        return variant == null ? null : variant.value();
    }

    public float param(Param param) {
        return params.getOrDefault(param.key, param.fallback);
    }

    public int ticks(Param param) {
        return Math.max(0, Math.round(param(param)));
    }

    public boolean usesAmmo() {
        return ammo.isPresent();
    }

    public enum FireMode implements StringRepresentable {
        AUTOMATIC("automatic"),
        SEMI_AUTOMATIC("semi_automatic");

        static final Codec<FireMode> CODEC = StringRepresentable.fromEnum(FireMode::values);
        private final String id;

        FireMode(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    public enum ReloadMode implements StringRepresentable {
        MAGAZINE("magazine"),
        SINGLE_ROUND("single_round");

        static final Codec<ReloadMode> CODEC = StringRepresentable.fromEnum(ReloadMode::values);
        private final String id;

        ReloadMode(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    /** The shared ways of firing (1.10.0, block A). Each new gun is data: one of these and its numbers. */
    public enum FireMethod implements StringRepresentable {
        /** An instant ray, as the rifles and the shotgun. */
        HITSCAN("hitscan"),
        /** A grenade, rocket or energy ball that flies, falls and may burst. */
        PROJECTILE("projectile"),
        /** Heavy machine guns: the barrels spin up while the trigger is held, then fire without a pause. */
        SPIN_UP("spin_up"),
        /** Charged on the held trigger and fired on letting go; the ray passes through several targets. */
        CHARGE("charge"),
        /** A flamethrower: a short cone that burns everything in it. */
        STREAM("stream"),
        /** An arc that jumps from target to target. */
        CHAIN("chain"),
        /** A heavy blow with a swing; blows in a series grow stronger. */
        MELEE("melee");

        static final Codec<FireMethod> CODEC = StringRepresentable.fromEnum(FireMethod::values);
        private final String id;

        FireMethod(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    /** How the helmet shows what is in the weapon. */
    public enum Display implements StringRepresentable {
        ROUNDS("rounds"),
        FUEL("fuel"),
        ENERGY("energy");

        static final Codec<Display> CODEC = StringRepresentable.fromEnum(Display::values);
        private final String id;

        Display(String id) {
            this.id = id;
        }

        @Override
        public String getSerializedName() {
            return id;
        }
    }

    /**
     * A heavy weapon in the hands of an armor.
     *
     * @param speed  the armor's walking speed is multiplied by this
     * @param recoil the view kick of each shot is multiplied by this
     */
    public record Weight(float speed, float recoil) {
        public static final Weight NONE = new Weight(1.0f, 1.0f);
        static final Codec<Weight> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.floatRange(0.1f, 1.0f).optionalFieldOf("speed", 1.0f).forGetter(Weight::speed),
                Codec.floatRange(0.0f, 10.0f).optionalFieldOf("recoil", 1.0f).forGetter(Weight::recoil)
        ).apply(instance, Weight::new));

        public boolean isHeavy() {
            return speed < 1.0f || recoil > 1.0f;
        }
    }

    /** The numbers of the ways of firing, with their defaults. */
    public enum Param {
        /** SPIN_UP: ticks of a held trigger before the first shot. */
        SPIN_UP_TICKS("spin_up_ticks", 30.0f),
        /** SPIN_UP: ticks for spun-up barrels to stop. */
        SPIN_DOWN_TICKS("spin_down_ticks", 40.0f),
        /** CHARGE: ticks to a full charge. */
        CHARGE_TICKS("charge_ticks", 40.0f),
        /** CHARGE: the least part of a charge that fires; a shorter press fires nothing and spends nothing. */
        MIN_CHARGE("min_charge", 0.25f),
        /** CHARGE: how many targets one ray passes through. */
        PIERCE("pierce", 3.0f),
        /** PROJECTILE: blocks per tick at the muzzle. */
        PROJECTILE_SPEED("projectile_speed", 1.5f),
        /** PROJECTILE: blocks per tick per tick it falls. */
        PROJECTILE_GRAVITY("projectile_gravity", 0.05f),
        /** PROJECTILE: radius of the burst; 0 = only what it hits. */
        BLAST_RADIUS("blast_radius", 0.0f),
        /** PROJECTILE: ticks after which it bursts in the air. */
        PROJECTILE_LIFE("projectile_life", 100.0f),
        /** STREAM: half-angle of the cone, degrees. */
        CONE_DEGREES("cone_degrees", 15.0f),
        /** STREAM: seconds a target burns. */
        BURN_SECONDS("burn_seconds", 4.0f),
        /** CHAIN: how many targets an arc reaches, the first one included. */
        CHAIN_TARGETS("chain_targets", 4.0f),
        /** CHAIN: blocks an arc jumps from one target to the next. */
        CHAIN_RADIUS("chain_radius", 6.0f),
        /** CHAIN: each jump does this part of the damage of the one before. */
        CHAIN_FALLOFF("chain_falloff", 0.75f),
        /** MELEE: ticks of the swing before the blow lands. */
        SWING_TICKS("swing_ticks", 8.0f),
        /** MELEE: blocks from the pilot's eyes a blow reaches. */
        REACH("reach", 3.5f),
        /** MELEE: the full width of the blow in front, degrees. */
        ARC_DEGREES("arc_degrees", 100.0f),
        /** MELEE: strength of the knockback, as vanilla knockback. */
        KNOCKBACK("knockback", 1.0f),
        /** MELEE: ticks after a blow in which the next one continues the series. */
        COMBO_WINDOW("combo_window_ticks", 24.0f),
        /** MELEE: damage added by each blow of a series, as a part of the damage. */
        COMBO_BONUS("combo_bonus", 0.2f),
        /** MELEE: the longest series that still adds damage. */
        COMBO_MAX("combo_max", 3.0f),
        /** MELEE: ticks a hit target is stunned (it stands and does nothing); 0 = none. */
        STUN_TICKS("stun_ticks", 0.0f),
        /** A scope: how much closer it brings the view than the usual scope (client setting); 2 = twice as close. */
        SCOPE_POWER("scope_power", 1.0f),
        /** PROJECTILE (1.10.0, block C): power of the burst against blocks, as TNT's 4; 0 = no block is broken. */
        BLOCK_POWER("block_power", 0.0f),
        /** PROJECTILE: ticks of aiming at one target before the projectile locks on to it and follows it; 0 = never. */
        LOCK_TICKS("lock_ticks", 0.0f),
        /** PROJECTILE: degrees a locked-on projectile turns per tick towards its target. */
        HOMING_DEGREES("homing_degrees", 6.0f),
        /** STREAM: the chance per puff to set the block where the stream ends on fire. */
        IGNITE_CHANCE("ignite_chance", 0.0f),
        /** MELEE (1.10.0, block D): a blow at the ground (the pilot looks down) is a ring wave of this radius around the armor; 0 = none. */
        SLAM_RADIUS("slam_radius", 0.0f),
        /** MELEE: how far down (degrees) the pilot must look for a blow to strike the ground. */
        SLAM_PITCH("slam_pitch", 50.0f);

        static final Set<String> KEYS = java.util.Arrays.stream(values()).map(p -> p.key).collect(java.util.stream.Collectors.toUnmodifiableSet());
        public final String key;
        public final float fallback;

        Param(String key, float fallback) {
            this.key = key;
            this.fallback = fallback;
        }
    }
}
