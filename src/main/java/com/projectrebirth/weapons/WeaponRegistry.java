package com.projectrebirth.weapons;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

import com.mojang.serialization.Codec;
import com.projectrebirth.ProjectRebirth;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.resources.ResourceKey;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DataPackRegistryEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/** Items, data and registries of the guns of power armor. */
public final class WeaponRegistry {
    public static final ResourceKey<Registry<WeaponDefinition>> WEAPONS = ResourceKey.createRegistryKey(ProjectRebirth.id("weapon"));
    public static final ResourceKey<DamageType> BULLET = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectRebirth.id("bullet"));
    /** 1.10.0: the burst of a grenade or a rocket. */
    public static final ResourceKey<DamageType> BLAST = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectRebirth.id("weapon_blast"));
    /** 1.10.0: the stream of a flamethrower. */
    public static final ResourceKey<DamageType> FIRE = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectRebirth.id("weapon_fire"));
    /** 1.10.0: an arc or a beam of energy. */
    public static final ResourceKey<DamageType> ENERGY = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectRebirth.id("weapon_energy"));
    /** 1.10.0: a blow of a heavy melee weapon. */
    public static final ResourceKey<DamageType> MELEE = ResourceKey.create(Registries.DAMAGE_TYPE, ProjectRebirth.id("weapon_melee"));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ProjectRebirth.MOD_ID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ProjectRebirth.MOD_ID);
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ProjectRebirth.MOD_ID);

    /** Rounds in the magazine of a weapon; absent means empty. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> MAGAZINE = COMPONENTS.registerComponentType(
            "magazine", builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** 1.10.0: the kind of the rounds now in the magazine; absent means standard (all magazines of 1.9 and before). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AmmoKind>> LOADED_AMMO = COMPONENTS.registerComponentType(
            "loaded_ammo", builder -> builder.persistent(AmmoKind.CODEC).networkSynchronized(AmmoKind.STREAM_CODEC));

    /** 1.10.0: the kind the next reload takes; absent means standard. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<AmmoKind>> SELECTED_AMMO = COMPONENTS.registerComponentType(
            "selected_ammo", builder -> builder.persistent(AmmoKind.CODEC).networkSynchronized(AmmoKind.STREAM_CODEC));

    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ProjectRebirth.MOD_ID);

    /** 1.10.0: a grenade, rocket or energy ball of a weapon of the PROJECTILE method. */
    public static final DeferredHolder<EntityType<?>, EntityType<WeaponProjectile>> PROJECTILE = ENTITY_TYPES.register("weapon_projectile",
            () -> EntityType.Builder.<WeaponProjectile>of(WeaponProjectile::new, MobCategory.MISC).sized(0.3f, 0.3f)
                    .clientTrackingRange(8).updateInterval(1).build("weapon_projectile"));

    /** What the player is doing with a weapon right now. Not saved: after a restart nobody holds a trigger. */
    public static final Supplier<AttachmentType<WeaponState>> STATE = ATTACHMENTS.register("weapon_state",
            () -> AttachmentType.builder(WeaponState::new).build());

    public static final DeferredItem<WeaponItem> ASSAULT_RIFLE = weapon("assault_rifle");
    public static final DeferredItem<WeaponItem> BATTLE_RIFLE = weapon("battle_rifle");
    public static final DeferredItem<WeaponItem> COMBAT_SHOTGUN = weapon("combat_shotgun");
    public static final DeferredItem<Item> ASSAULT_RIFLE_AMMO = ITEMS.registerSimpleItem("assault_rifle_ammo");
    public static final DeferredItem<Item> BATTLE_RIFLE_AMMO = ITEMS.registerSimpleItem("battle_rifle_ammo");
    public static final DeferredItem<Item> SHOTGUN_SHELL = ITEMS.registerSimpleItem("shotgun_shell");
    /** 1.10.0, block B: the heavy machine gun (spins up) and the heavy rifle (charged, pierces). */
    public static final DeferredItem<WeaponItem> HEAVY_MACHINE_GUN = weapon("heavy_machine_gun");
    public static final DeferredItem<WeaponItem> HEAVY_RIFLE = weapon("heavy_rifle");
    public static final DeferredItem<Item> HEAVY_MACHINE_GUN_AMMO = ITEMS.registerSimpleItem("heavy_machine_gun_ammo");
    public static final DeferredItem<Item> HEAVY_RIFLE_AMMO = ITEMS.registerSimpleItem("heavy_rifle_ammo");
    /** 1.10.0, block C: the grenade launcher (a drum of 6), the rocket launcher (locks on; fires the rockets of the garrison) and the flamethrower. */
    public static final DeferredItem<WeaponItem> GRENADE_LAUNCHER = weapon("grenade_launcher");
    public static final DeferredItem<WeaponItem> ROCKET_LAUNCHER = weapon("rocket_launcher");
    public static final DeferredItem<WeaponItem> FLAMETHROWER = weapon("flamethrower");
    /** Grenades: fragmentation (the standard kind), incendiary and EMP; no armor-piercing grenade. */
    public static final DeferredItem<Item> GRENADE = ITEMS.registerSimpleItem("grenade", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> GRENADE_INCENDIARY = ITEMS.registerSimpleItem("grenade_incendiary", new Item.Properties().stacksTo(16));
    public static final DeferredItem<Item> GRENADE_EMP = ITEMS.registerSimpleItem("grenade_emp", new Item.Properties().stacksTo(16));
    /** 1.10.0, block D: heavy melee weapons of power armor. They take no rounds. */
    public static final DeferredItem<WeaponItem> VIBRO_MACHETE = weapon("vibro_machete");
    public static final DeferredItem<WeaponItem> HYDRAULIC_HAMMER = weapon("hydraulic_hammer");
    /** Fuel of the flamethrower: one unit for one puff of the stream. */
    public static final DeferredItem<Item> FLAMETHROWER_FUEL = ITEMS.registerSimpleItem("flamethrower_fuel");

    /** The calibers of power armor, in the order of the creative tab. */
    public static final List<String> CALIBERS = List.of("assault_rifle_ammo", "battle_rifle_ammo", "shotgun_shell", "heavy_machine_gun_ammo", "heavy_rifle_ammo");
    /**
     * 1.10.0, block B: armor-piercing, incendiary and EMP rounds of every caliber, named {@code <caliber>_<kind>}. Which weapon
     * loads which is in its data ("variants").
     */
    public static final Map<String, DeferredItem<Item>> AMMO_VARIANTS = new java.util.LinkedHashMap<>();

    static {
        for (String caliber : CALIBERS) {
            for (AmmoKind kind : AmmoKind.values()) {
                if (kind != AmmoKind.STANDARD) {
                    String id = caliber + "_" + kind.getSerializedName();
                    AMMO_VARIANTS.put(id, ITEMS.registerSimpleItem(id));
                }
            }
        }
    }

    /** The item of rounds of a caliber and kind; null for an unknown pair. */
    public static Item ammo(String caliber, AmmoKind kind) {
        if (kind == AmmoKind.STANDARD) {
            return BuiltInRegistries.ITEM.get(ProjectRebirth.id(caliber));
        }
        DeferredItem<Item> variant = AMMO_VARIANTS.get(caliber + "_" + kind.getSerializedName());
        return variant == null ? null : variant.get();
    }

    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, ProjectRebirth.MOD_ID);
    private static final Map<String, WeaponSounds> WEAPON_SOUNDS = new HashMap<>();

    static {
        // How far shots are heard, in blocks; what they play is in assets/projectrebirth/sounds.json.
        weaponSounds("assault_rifle", 96.0f);
        weaponSounds("battle_rifle", 128.0f);
        weaponSounds("combat_shotgun", 72.0f);
        weaponSounds("heavy_machine_gun", 112.0f);
        weaponSounds("heavy_rifle", 160.0f);
        weaponSounds("grenade_launcher", 80.0f);
        weaponSounds("rocket_launcher", 128.0f);
        weaponSounds("flamethrower", 48.0f);
        weaponSounds("vibro_machete", 24.0f);
        weaponSounds("hydraulic_hammer", 32.0f);
    }

    /** 1.10.0: the hum of spinning barrels and the whine of a charge. */
    public static final Supplier<SoundEvent> SPIN = SOUNDS.register("weapon.heavy_machine_gun.spin", SoundEvent::createVariableRangeEvent);
    public static final Supplier<SoundEvent> CHARGE = SOUNDS.register("weapon.heavy_rifle.charge", SoundEvent::createVariableRangeEvent);
    /** 1.10.0, block C: the beep of a rocket that has locked on. */
    public static final Supplier<SoundEvent> LOCK = SOUNDS.register("weapon.rocket_launcher.lock", SoundEvent::createVariableRangeEvent);
    /** 1.10.0, block D: the hammer striking the ground. */
    public static final Supplier<SoundEvent> SLAM = SOUNDS.register("weapon.hydraulic_hammer.slam", name -> SoundEvent.createFixedRangeEvent(name, 48.0f));

    /** The three sounds of a weapon. */
    public record WeaponSounds(Supplier<SoundEvent> shot, Supplier<SoundEvent> reload, Supplier<SoundEvent> empty) {
    }

    private static void weaponSounds(String id, float shotRange) {
        String prefix = "weapon." + id + ".";
        WEAPON_SOUNDS.put(id, new WeaponSounds(
                SOUNDS.register(prefix + "shot", name -> SoundEvent.createFixedRangeEvent(name, shotRange)),
                SOUNDS.register(prefix + "reload", SoundEvent::createVariableRangeEvent),
                SOUNDS.register(prefix + "empty", SoundEvent::createVariableRangeEvent)));
    }

    /** The sounds of a weapon, or null for one the mod has no sounds for (added by a data pack). */
    public static WeaponSounds sounds(String id) {
        return WEAPON_SOUNDS.get(id);
    }

    private WeaponRegistry() {
    }

    private static DeferredItem<WeaponItem> weapon(String id) {
        return ITEMS.register(id, () -> new WeaponItem(new Item.Properties().stacksTo(1)));
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        COMPONENTS.register(modEventBus);
        ATTACHMENTS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        WeaponStun.register(modEventBus);
        SOUNDS.register(modEventBus);
        WeaponInputPayload.register(modEventBus);
        WeaponShotPayload.register(modEventBus);
        modEventBus.addListener(WeaponRegistry::registerDataRegistry);
    }

    private static void registerDataRegistry(DataPackRegistryEvent.NewRegistry event) {
        // Also sent to clients, as the upgrades are.
        event.dataPackRegistry(WEAPONS, WeaponDefinition.CODEC, WeaponDefinition.CODEC);
    }
}
