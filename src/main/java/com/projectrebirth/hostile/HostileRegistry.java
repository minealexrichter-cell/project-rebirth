package com.projectrebirth.hostile;

import com.projectrebirth.ProjectRebirth;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.Item;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Hostile mechanisms and creatures of 1.6.0 (part B3). They do not spawn naturally: the ruins place them. */
public final class HostileRegistry {
    private static final DeferredRegister<EntityType<?>> ENTITY_TYPES = DeferredRegister.create(Registries.ENTITY_TYPE, ProjectRebirth.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ProjectRebirth.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<GuardTurretEntity>> GUARD_TURRET = ENTITY_TYPES.register("guard_turret",
            () -> EntityType.Builder.of(GuardTurretEntity::new, MobCategory.MONSTER)
                    .sized(0.95f, 1.9f)
                    .eyeHeight(1.5f)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build("guard_turret"));

    public static final DeferredHolder<EntityType<?>, EntityType<PatrolRobotEntity>> PATROL_ROBOT = ENTITY_TYPES.register("patrol_robot",
            () -> EntityType.Builder.of(PatrolRobotEntity::new, MobCategory.MONSTER)
                    .sized(0.85f, 2.1f)
                    .eyeHeight(1.8f)
                    .fireImmune()
                    .clientTrackingRange(10)
                    .build("patrol_robot"));

    public static final DeferredHolder<EntityType<?>, EntityType<MechEntity>> MECH = ENTITY_TYPES.register("mech",
            () -> EntityType.Builder.of(MechEntity::new, MobCategory.MONSTER)
                    .sized(2.2f, 3.4f)
                    .eyeHeight(2.6f)
                    .fireImmune()
                    .clientTrackingRange(12)
                    .build("mech"));

    public static final DeferredHolder<EntityType<?>, EntityType<MechRocketEntity>> MECH_ROCKET = ENTITY_TYPES.register("mech_rocket",
            () -> EntityType.Builder.<MechRocketEntity>of(MechRocketEntity::new, MobCategory.MISC)
                    .sized(0.3f, 0.3f)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .noSave()
                    .build("mech_rocket"));

    public static final DeferredHolder<EntityType<?>, EntityType<MutatedHoundEntity>> MUTATED_HOUND = ENTITY_TYPES.register("mutated_hound",
            () -> EntityType.Builder.of(MutatedHoundEntity::new, MobCategory.MONSTER).sized(0.7f, 0.85f).eyeHeight(0.7f).clientTrackingRange(10).build("mutated_hound"));

    public static final DeferredHolder<EntityType<?>, EntityType<GlowingGhoulEntity>> GLOWING_GHOUL = ENTITY_TYPES.register("glowing_ghoul",
            () -> EntityType.Builder.of(GlowingGhoulEntity::new, MobCategory.MONSTER).sized(0.6f, 1.9f).eyeHeight(1.7f).clientTrackingRange(10).build("glowing_ghoul"));

    public static final DeferredHolder<EntityType<?>, EntityType<BruteEntity>> BRUTE = ENTITY_TYPES.register("brute",
            () -> EntityType.Builder.of(BruteEntity::new, MobCategory.MONSTER).sized(1.3f, 2.5f).eyeHeight(2.2f).clientTrackingRange(10).build("brute"));

    public static final DeferredHolder<EntityType<?>, EntityType<BehemothEntity>> BEHEMOTH = ENTITY_TYPES.register("behemoth",
            () -> EntityType.Builder.of(BehemothEntity::new, MobCategory.MONSTER).sized(2.95f, 5.8f).eyeHeight(4.8f).clientTrackingRange(12).build("behemoth"));

    /** 1.9.0, block C: farm animals changed by a contaminated place. */
    public static final DeferredHolder<EntityType<?>, EntityType<MutatedAnimalEntity>> MUTATED_COW = ENTITY_TYPES.register("mutated_cow",
            () -> EntityType.Builder.<MutatedAnimalEntity>of((type, level) -> new MutatedAnimalEntity(type, level, MutatedAnimalEntity.Kind.COW), MobCategory.MONSTER)
                    .sized(1.0f, 1.5f).eyeHeight(1.3f).clientTrackingRange(10).build("mutated_cow"));
    public static final DeferredHolder<EntityType<?>, EntityType<MutatedAnimalEntity>> MUTATED_PIG = ENTITY_TYPES.register("mutated_pig",
            () -> EntityType.Builder.<MutatedAnimalEntity>of((type, level) -> new MutatedAnimalEntity(type, level, MutatedAnimalEntity.Kind.PIG), MobCategory.MONSTER)
                    .sized(0.95f, 0.95f).eyeHeight(0.75f).clientTrackingRange(10).build("mutated_pig"));
    public static final DeferredHolder<EntityType<?>, EntityType<MutatedAnimalEntity>> MUTATED_CHICKEN = ENTITY_TYPES.register("mutated_chicken",
            () -> EntityType.Builder.<MutatedAnimalEntity>of((type, level) -> new MutatedAnimalEntity(type, level, MutatedAnimalEntity.Kind.CHICKEN), MobCategory.MONSTER)
                    .sized(0.6f, 1.05f).eyeHeight(0.9f).clientTrackingRange(10).build("mutated_chicken"));

    /** 1.9.0, block D: the new mutants. */
    public static final DeferredHolder<EntityType<?>, EntityType<CrawlerEntity>> CRAWLER = ENTITY_TYPES.register("crawler",
            () -> EntityType.Builder.of(CrawlerEntity::new, MobCategory.MONSTER).sized(1.1f, 0.7f).eyeHeight(0.5f).clientTrackingRange(10).build("crawler"));
    public static final DeferredHolder<EntityType<?>, EntityType<ScreamerEntity>> SCREAMER = ENTITY_TYPES.register("screamer",
            () -> EntityType.Builder.of(ScreamerEntity::new, MobCategory.MONSTER).sized(0.6f, 1.9f).eyeHeight(1.7f).clientTrackingRange(10).build("screamer"));
    public static final DeferredHolder<EntityType<?>, EntityType<RatEntity>> RAT = ENTITY_TYPES.register("rat",
            () -> EntityType.Builder.of(RatEntity::new, MobCategory.MONSTER).sized(0.45f, 0.35f).eyeHeight(0.25f).clientTrackingRange(10).build("rat"));
    public static final DeferredHolder<EntityType<?>, EntityType<HunterEntity>> HUNTER = ENTITY_TYPES.register("hunter",
            () -> EntityType.Builder.of(HunterEntity::new, MobCategory.MONSTER).sized(0.8f, 1.9f).eyeHeight(1.6f).clientTrackingRange(10).build("hunter"));
    public static final DeferredHolder<EntityType<?>, EntityType<DrownerEntity>> DROWNER = ENTITY_TYPES.register("drowner",
            () -> EntityType.Builder.of(DrownerEntity::new, MobCategory.MONSTER).sized(0.7f, 1.9f).eyeHeight(1.7f).clientTrackingRange(10).build("drowner"));

    public static final DeferredHolder<EntityType<?>, EntityType<RemainsEntity>> REMAINS = ENTITY_TYPES.register("remains",
            () -> EntityType.Builder.<RemainsEntity>of(RemainsEntity::new, MobCategory.MISC).sized(1.5f, 0.8f).clientTrackingRange(10).build("remains"));

    public static final DeferredHolder<EntityType<?>, EntityType<ToxicSpitEntity>> TOXIC_SPIT = ENTITY_TYPES.register("toxic_spit",
            () -> EntityType.Builder.<ToxicSpitEntity>of(ToxicSpitEntity::new, MobCategory.MISC).sized(0.3f, 0.3f).clientTrackingRange(8).updateInterval(2).noSave().build("toxic_spit"));

    /** For trying it out in creative; the ruins place their own. */
    public static final DeferredItem<Item> GUARD_TURRET_SPAWN_EGG = ITEMS.register("guard_turret_spawn_egg",
            () -> new DeferredSpawnEggItem(GUARD_TURRET, 0xA3ACB6, 0xC4382C, new Item.Properties()));

    public static final DeferredItem<Item> PATROL_ROBOT_SPAWN_EGG = ITEMS.register("patrol_robot_spawn_egg",
            () -> new DeferredSpawnEggItem(PATROL_ROBOT, 0x6E7680, 0xE0A030, new Item.Properties()));

    public static final DeferredItem<Item> MECH_SPAWN_EGG = ITEMS.register("mech_spawn_egg",
            () -> new DeferredSpawnEggItem(MECH, 0x4F5A4A, 0xC4382C, new Item.Properties()));

    public static final DeferredItem<Item> MUTATED_HOUND_SPAWN_EGG = ITEMS.register("mutated_hound_spawn_egg",
            () -> new DeferredSpawnEggItem(MUTATED_HOUND, 0x6B4A3A, 0x9BC24A, new Item.Properties()));

    public static final DeferredItem<Item> GLOWING_GHOUL_SPAWN_EGG = ITEMS.register("glowing_ghoul_spawn_egg",
            () -> new DeferredSpawnEggItem(GLOWING_GHOUL, 0x7A8A6A, 0x7CFF4A, new Item.Properties()));

    public static final DeferredItem<Item> BRUTE_SPAWN_EGG = ITEMS.register("brute_spawn_egg",
            () -> new DeferredSpawnEggItem(BRUTE, 0x8A6A5A, 0x5A3A2A, new Item.Properties()));

    public static final DeferredItem<Item> BEHEMOTH_SPAWN_EGG = ITEMS.register("behemoth_spawn_egg",
            () -> new DeferredSpawnEggItem(BEHEMOTH, 0x754A43, 0xA1262F, new Item.Properties()));

    public static final DeferredItem<Item> MUTATED_COW_SPAWN_EGG = ITEMS.register("mutated_cow_spawn_egg",
            () -> new DeferredSpawnEggItem(MUTATED_COW, 0x5A4A3E, 0xB0607A, new Item.Properties()));
    public static final DeferredItem<Item> MUTATED_PIG_SPAWN_EGG = ITEMS.register("mutated_pig_spawn_egg",
            () -> new DeferredSpawnEggItem(MUTATED_PIG, 0xC89A8E, 0x6A8A3A, new Item.Properties()));
    public static final DeferredItem<Item> MUTATED_CHICKEN_SPAWN_EGG = ITEMS.register("mutated_chicken_spawn_egg",
            () -> new DeferredSpawnEggItem(MUTATED_CHICKEN, 0xB8B4A6, 0x8A3A2A, new Item.Properties()));

    public static final DeferredItem<Item> CRAWLER_SPAWN_EGG = ITEMS.register("crawler_spawn_egg",
            () -> new DeferredSpawnEggItem(CRAWLER, 0xC8BCA8, 0x6E2C26, new Item.Properties()));
    public static final DeferredItem<Item> SCREAMER_SPAWN_EGG = ITEMS.register("screamer_spawn_egg",
            () -> new DeferredSpawnEggItem(SCREAMER, 0x8A9A7C, 0x4A1214, new Item.Properties()));
    public static final DeferredItem<Item> RAT_SPAWN_EGG = ITEMS.register("rat_spawn_egg",
            () -> new DeferredSpawnEggItem(RAT, 0x5A4A40, 0xB86A58, new Item.Properties()));
    public static final DeferredItem<Item> HUNTER_SPAWN_EGG = ITEMS.register("hunter_spawn_egg",
            () -> new DeferredSpawnEggItem(HUNTER, 0x2E3438, 0xE8D050, new Item.Properties()));
    public static final DeferredItem<Item> DROWNER_SPAWN_EGG = ITEMS.register("drowner_spawn_egg",
            () -> new DeferredSpawnEggItem(DROWNER, 0x4E6058, 0x2A3A30, new Item.Properties()));

    /** 1.9.0, block C: what mutants leave behind. */
    public static final DeferredItem<Item> MUTAGEN = ITEMS.registerSimpleItem("mutagen");
    public static final DeferredItem<Item> TOXIC_GLAND = ITEMS.registerSimpleItem("toxic_gland");
    public static final DeferredItem<Item> CHITIN_PLATE = ITEMS.registerSimpleItem("chitin_plate");
    /** It radiates in the inventory like uranium (tag projectrebirth:radioactive). */
    public static final DeferredItem<Item> RADIOACTIVE_BONE = ITEMS.registerSimpleItem("radioactive_bone");

    private HostileRegistry() {
    }

    public static void register(IEventBus modEventBus) {
        ENTITY_TYPES.register(modEventBus);
        ITEMS.register(modEventBus);
        TurretShotPayload.register(modEventBus);
        modEventBus.addListener(HostileRegistry::registerAttributes);
        modEventBus.addListener(HostileRegistry::registerDataRegistries);
    }

    private static void registerAttributes(EntityAttributeCreationEvent event) {
        event.put(GUARD_TURRET.get(), GuardTurretEntity.createAttributes().build());
        event.put(PATROL_ROBOT.get(), PatrolRobotEntity.createAttributes().build());
        event.put(MECH.get(), MechEntity.createAttributes().build());
        event.put(MUTATED_HOUND.get(), MutatedHoundEntity.createAttributes().build());
        event.put(GLOWING_GHOUL.get(), GlowingGhoulEntity.createAttributes().build());
        event.put(BRUTE.get(), BruteEntity.createAttributes().build());
        event.put(BEHEMOTH.get(), BruteEntity.createAttributes().build());
        event.put(CRAWLER.get(), CrawlerEntity.createAttributes().build());
        event.put(SCREAMER.get(), ScreamerEntity.createAttributes().build());
        event.put(RAT.get(), RatEntity.createAttributes().build());
        event.put(HUNTER.get(), HunterEntity.createAttributes().build());
        event.put(DROWNER.get(), DrownerEntity.createAttributes().build());
        event.put(MUTATED_COW.get(), MutatedAnimalEntity.createAttributes(18.0, 4.0, 0.25).build());
        event.put(MUTATED_PIG.get(), MutatedAnimalEntity.createAttributes(14.0, 3.0, 0.28).build());
        event.put(MUTATED_CHICKEN.get(), MutatedAnimalEntity.createAttributes(6.0, 0.0, 0.3).build());
    }

    /** 1.9.0, block C: the rules of mutant spawning and the animal mutations, from data. */
    private static void registerDataRegistries(net.neoforged.neoforge.registries.DataPackRegistryEvent.NewRegistry event) {
        event.dataPackRegistry(MutantSpawner.RULES, MutantSpawnRule.CODEC);
        event.dataPackRegistry(Mutations.REGISTRY, Mutations.Mutation.CODEC);
    }
}
