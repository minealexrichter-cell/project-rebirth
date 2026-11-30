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

    /** 1.10.0, block G: the modifications fitted to a weapon; absent means none. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<WeaponMods>> WEAPON_MODS = COMPONENTS.registerComponentType(
            "weapon_mods", builder -> builder.persistent(WeaponMods.CODEC).networkSynchronized(WeaponMods.STREAM_CODEC));

    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ProjectRebirth.MOD_ID);

    /** 1.10.0: a grenade, rocket or energy ball of a weapon of the PROJECTILE method. */
    public static final DeferredHolder<EntityType<?>, EntityType<WeaponProjectile>> PROJECTILE = ENTITY_TYPES.register("weapon_projectile",
            () -> EntityType.Builder.<WeaponProjectile>of(WeaponProjectile::new, MobCategory.MISC).sized(0.3f, 0.3f)
                    .clientTrackingRange(8).updateInterval(1).build("weapon_projectile"));

    /** 1.10.0, block E: the charge of an energy cell. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Integer>> CELL_CHARGE = COMPONENTS.registerComponentType(
            "cell_charge", builder -> builder.persistent(Codec.INT).networkSynchronized(ByteBufCodecs.VAR_INT));

    /** 1.10.0, block E: the wall of a shield projector. */
    public static final DeferredHolder<EntityType<?>, EntityType<ShieldWallEntity>> SHIELD_WALL = ENTITY_TYPES.register("shield_wall",
            () -> EntityType.Builder.<ShieldWallEntity>of(ShieldWallEntity::new, MobCategory.MISC).sized(0.5f, 2.0f).noSummon()
                    .clientTrackingRange(8).updateInterval(20).build("shield_wall"));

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
    /** 1.10.0, block E: the weapons of survivors, used without power armor. */
    public static final DeferredItem<WeaponItem> PISTOL = survivorWeapon("pistol");
    public static final DeferredItem<WeaponItem> SUBMACHINE_GUN = survivorWeapon("submachine_gun");
    public static final DeferredItem<WeaponItem> CARBINE = survivorWeapon("carbine");
    public static final DeferredItem<Item> PISTOL_AMMO = ITEMS.registerSimpleItem("pistol_ammo");
    public static final DeferredItem<Item> CARBINE_AMMO = ITEMS.registerSimpleItem("carbine_ammo");
    public static final DeferredItem<Item> PISTOL_AMMO_ARMOR_PIERCING = ITEMS.registerSimpleItem("pistol_ammo_armor_piercing");
    public static final DeferredItem<Item> CARBINE_AMMO_ARMOR_PIERCING = ITEMS.registerSimpleItem("carbine_ammo_armor_piercing");
    /** The survivor's machete: a sword a little quicker and a little weaker than iron; cuts leaves and webs as a sword does. */
    public static final DeferredItem<net.minecraft.world.item.SwordItem> SURVIVOR_MACHETE = ITEMS.register("survivor_machete",
            () -> new net.minecraft.world.item.SwordItem(net.minecraft.world.item.Tiers.IRON, new Item.Properties()
                    .attributes(net.minecraft.world.item.SwordItem.createAttributes(net.minecraft.world.item.Tiers.IRON, 2, -2.0f))));
    /** 1.10.0, block E: the field shield projector and the energy cells of weapons. */
    public static final DeferredItem<ShieldProjectorItem> SHIELD_PROJECTOR = ITEMS.register("shield_projector",
            () -> new ShieldProjectorItem(new Item.Properties().stacksTo(1)));
    public static final DeferredItem<EnergyCellItem> WEAPON_ENERGY_CELL = ITEMS.register("weapon_energy_cell",
            () -> new EnergyCellItem(new Item.Properties().stacksTo(1)));
    /** 1.10.0, block F: energy weapons of power armor, fed by the energy cells; and the field coil of the Calamity they are made with. */
    public static final DeferredItem<WeaponItem> RAIL_RIFLE = weapon("rail_rifle");
    public static final DeferredItem<WeaponItem> ARC_EMITTER = weapon("arc_emitter");
    public static final DeferredItem<Item> CALAMITY_COIL = ITEMS.registerSimpleItem("calamity_coil", new Item.Properties().rarity(net.minecraft.world.item.Rarity.RARE));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ProjectRebirth.MOD_ID);
    private static final DeferredRegister<net.minecraft.world.level.block.entity.BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ProjectRebirth.MOD_ID);
    /** 1.10.0, block F: the charging stand of energy cells. */
    public static final net.neoforged.neoforge.registries.DeferredBlock<CellChargerBlock> CELL_CHARGER = BLOCKS.registerBlock("cell_charger", CellChargerBlock::new,
            net.minecraft.world.level.block.state.BlockBehaviour.Properties.of().mapColor(net.minecraft.world.level.material.MapColor.METAL).strength(3.0f, 6.0f)
                    .requiresCorrectToolForDrops().sound(net.minecraft.world.level.block.SoundType.METAL).noOcclusion()
                    .lightLevel(state -> state.getValue(CellChargerBlock.CHARGING) ? 5 : 0));
    public static final DeferredItem<net.minecraft.world.item.BlockItem> CELL_CHARGER_ITEM = ITEMS.registerSimpleBlockItem(CELL_CHARGER);
    @SuppressWarnings("DataFlowIssue")
    public static final DeferredHolder<net.minecraft.world.level.block.entity.BlockEntityType<?>, net.minecraft.world.level.block.entity.BlockEntityType<CellChargerBlockEntity>> CELL_CHARGER_ENTITY =
            BLOCK_ENTITIES.register("cell_charger", () -> net.minecraft.world.level.block.entity.BlockEntityType.Builder.of(CellChargerBlockEntity::new, CELL_CHARGER.get()).build(null));

    /** 1.10.0, block G: the weapon modifications, one item each, and the blueprints of the rare ones. */
    public static final Map<WeaponModType, DeferredItem<WeaponModItem>> MOD_ITEMS = new java.util.EnumMap<>(WeaponModType.class);
    public static final Map<WeaponModType, DeferredItem<BlueprintItem>> BLUEPRINTS = new java.util.EnumMap<>(WeaponModType.class);

    static {
        for (WeaponModType type : WeaponModType.values()) {
            MOD_ITEMS.put(type, ITEMS.register(type.id(), () -> new WeaponModItem(type, new Item.Properties().stacksTo(1)
                    .rarity(type.rare() ? net.minecraft.world.item.Rarity.UNCOMMON : net.minecraft.world.item.Rarity.COMMON))));
            if (type.rare()) {
                BLUEPRINTS.put(type, ITEMS.register("blueprint_" + type.id(), () -> new BlueprintItem(type, new Item.Properties().stacksTo(1)
                        .rarity(net.minecraft.world.item.Rarity.RARE))));
            }
        }
    }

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
        weaponSounds("pistol", 64.0f);
        weaponSounds("submachine_gun", 56.0f);
        weaponSounds("carbine", 80.0f);
        weaponSounds("rail_rifle", 160.0f);
        weaponSounds("arc_emitter", 48.0f);
    }

    /** 1.10.0: the hum of spinning barrels and the whine of a charge. */
    public static final Supplier<SoundEvent> SPIN = SOUNDS.register("weapon.heavy_machine_gun.spin", SoundEvent::createVariableRangeEvent);
    public static final Supplier<SoundEvent> CHARGE = SOUNDS.register("weapon.heavy_rifle.charge", SoundEvent::createVariableRangeEvent);
    /** 1.10.0, block C: the beep of a rocket that has locked on. */
    public static final Supplier<SoundEvent> LOCK = SOUNDS.register("weapon.rocket_launcher.lock", SoundEvent::createVariableRangeEvent);
    /** 1.10.0, block E: the field of the shield projector rising, humming, taking a hit, going out. */
    public static final Supplier<SoundEvent> SHIELD_UP = SOUNDS.register("shield.up", SoundEvent::createVariableRangeEvent);
    public static final Supplier<SoundEvent> SHIELD_HUM = SOUNDS.register("shield.hum", SoundEvent::createVariableRangeEvent);
    public static final Supplier<SoundEvent> SHIELD_HIT = SOUNDS.register("shield.hit", SoundEvent::createVariableRangeEvent);
    public static final Supplier<SoundEvent> SHIELD_DOWN = SOUNDS.register("shield.down", SoundEvent::createVariableRangeEvent);
    /** 1.10.0, block F: the rising whine of a rail rifle charging, the crackle of a failing energy weapon. */
    public static final Supplier<SoundEvent> RAIL_CHARGE = SOUNDS.register("weapon.rail_rifle.charge", SoundEvent::createVariableRangeEvent);
    public static final Supplier<SoundEvent> ENERGY_FAULT = SOUNDS.register("weapon.energy_fault", SoundEvent::createVariableRangeEvent);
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

    private static DeferredItem<WeaponItem> survivorWeapon(String id) {
        return ITEMS.register(id, () -> new WeaponItem(new Item.Properties().stacksTo(1), true));
    }

    public static void register(IEventBus modEventBus) {
        ITEMS.register(modEventBus);
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        modEventBus.addListener(WeaponRegistry::registerCapabilities);
        COMPONENTS.register(modEventBus);
        ATTACHMENTS.register(modEventBus);
        ENTITY_TYPES.register(modEventBus);
        WeaponStun.register(modEventBus);
        SOUNDS.register(modEventBus);
        WeaponInputPayload.register(modEventBus);
        WeaponShotPayload.register(modEventBus);
        WeaponStatusPayload.register(modEventBus);
        modEventBus.addListener(WeaponRegistry::registerDataRegistry);
    }

    private static void registerCapabilities(net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(net.neoforged.neoforge.capabilities.Capabilities.EnergyStorage.BLOCK, CELL_CHARGER_ENTITY.get(),
                (charger, side) -> charger.energy().inputOnly());
    }

    private static void registerDataRegistry(DataPackRegistryEvent.NewRegistry event) {
        // Also sent to clients, as the upgrades are.
        event.dataPackRegistry(WEAPONS, WeaponDefinition.CODEC, WeaponDefinition.CODEC);
    }
}
