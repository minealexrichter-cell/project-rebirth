package com.projectrebirth.weapons;

import com.mojang.serialization.Codec;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.StringRepresentable;

/**
 * The kinds of rounds of one caliber (1.10.0). Each kind has its own damage against each {@link ProtectionClass}, set in the
 * config section weapons.protection. Saved by name in weapon items; new kinds go to the end.
 */
public enum AmmoKind implements StringRepresentable {
    STANDARD("standard"),
    ARMOR_PIERCING("armor_piercing"),
    INCENDIARY("incendiary"),
    EMP("emp");

    public static final StringRepresentable.EnumCodec<AmmoKind> CODEC =StringRepresentable.fromEnum(AmmoKind::values);
    public static final StreamCodec<ByteBuf, AmmoKind> STREAM_CODEC = ByteBufCodecs.idMapper(i -> values()[Math.floorMod(i, values().length)], AmmoKind::ordinal);
    private final String id;

    AmmoKind(String id) {
        this.id = id;
    }

    @Override
    public String getSerializedName() {
        return id;
    }

    public String translationKey() {
        return "weapon.projectrebirth.ammo_kind." + id;
    }
}
