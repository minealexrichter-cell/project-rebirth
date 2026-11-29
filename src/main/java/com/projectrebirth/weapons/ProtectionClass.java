package com.projectrebirth.weapons;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.powerarmor.PowerArmorEntity;

import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;

/**
 * What a target is made of, for the damage of weapons (1.10.0, block A). Set by entity type tags
 * {@code projectrebirth:protection/armored_living}, {@code .../machine}, {@code .../heavy_machine} (a data pack changes them);
 * everything else is living. The order of the checks: heavy machine, machine, armored living.
 */
public enum ProtectionClass {
    /** People, animals, mutants. */
    LIVING("living"),
    /** The brute, the Butcher, power armor and a player in it. */
    ARMORED_LIVING("armored_living"),
    /** Robots of the ruins, the garrison, robots of the mind. */
    MACHINE("machine"),
    /** Mechs, the Strider, the Siege crab, the Calamity. */
    HEAVY_MACHINE("heavy_machine");

    public final String id;
    private final TagKey<EntityType<?>> tag;

    ProtectionClass(String id) {
        this.id = id;
        this.tag = TagKey.create(Registries.ENTITY_TYPE, ProjectRebirth.id("protection/" + id));
    }

    public TagKey<EntityType<?>> tag() {
        return tag;
    }

    public static ProtectionClass of(Entity target) {
        // A pilot is inside the armor: whoever reaches them goes through its plates.
        if (target.getVehicle() instanceof PowerArmorEntity) {
            return ARMORED_LIVING;
        }
        EntityType<?> type = target.getType();
        if (type.is(HEAVY_MACHINE.tag)) {
            return HEAVY_MACHINE;
        }
        if (type.is(MACHINE.tag)) {
            return MACHINE;
        }
        if (type.is(ARMORED_LIVING.tag)) {
            return ARMORED_LIVING;
        }
        return LIVING;
    }
}
