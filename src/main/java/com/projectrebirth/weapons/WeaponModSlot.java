package com.projectrebirth.weapons;

import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * The places on a weapon where a modification is fitted (1.10.0, block G). Which of them a weapon has is in its data
 * ({@code mod_slots}); each has a bone of the same name with "mod_" in front in the weapon's model, where the part is drawn.
 * Saved by name in weapon items; new slots go to the end.
 */
public enum WeaponModSlot implements StringRepresentable {
    SCOPE("scope"),
    BARREL("barrel"),
    MAGAZINE("magazine"),
    UNDERBARREL("underbarrel");

    public static final Codec<WeaponModSlot> CODEC = StringRepresentable.fromEnum(WeaponModSlot::values);
    public static final StreamCodec<ByteBuf, WeaponModSlot> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[Math.floorMod(i, values().length)], WeaponModSlot::ordinal);
    private final String id;

    WeaponModSlot(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public String translationKey() {
        return "weapon.projectrebirth.mod_slot." + id;
    }

    /** The bone of a weapon model the part of this slot is drawn at. */
    public String bone() {
        return "mod_" + id;
    }
}
