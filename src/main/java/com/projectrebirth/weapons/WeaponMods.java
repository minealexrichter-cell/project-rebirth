package com.projectrebirth.weapons;

import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;

import org.jetbrains.annotations.Nullable;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The modifications fitted to one weapon, a data component of its item (1.10.0, block G): so they stay with the weapon when
 * it is dropped, put in a chest, hung on a mount or the world is restarted. Absent means none (all weapons of 1.9 and before).
 */
public record WeaponMods(Map<WeaponModSlot, WeaponModType> fitted) {
    public static final WeaponMods NONE = new WeaponMods(Map.of());

    static final Codec<WeaponModType> TYPE_CODEC = Codec.STRING.comapFlatMap(
            id -> Arrays.stream(WeaponModType.values()).filter(type -> type.id().equals(id)).findFirst()
                    .map(DataResult::success).orElseGet(() -> DataResult.error(() -> "Unknown weapon modification " + id)),
            WeaponModType::id);
    public static final Codec<WeaponMods> CODEC = Codec.unboundedMap(WeaponModSlot.CODEC, TYPE_CODEC).xmap(WeaponMods::new, WeaponMods::fitted);
    public static final StreamCodec<ByteBuf, WeaponMods> STREAM_CODEC = ByteBufCodecs.<ByteBuf, WeaponModSlot, WeaponModType, Map<WeaponModSlot, WeaponModType>>map(
            size -> new EnumMap<>(WeaponModSlot.class), WeaponModSlot.STREAM_CODEC,
            ByteBufCodecs.idMapper(i -> WeaponModType.values()[Math.floorMod(i, WeaponModType.values().length)], WeaponModType::ordinal))
            .map(WeaponMods::new, WeaponMods::fitted);

    public WeaponMods {
        fitted = fitted.isEmpty() ? Map.of() : Map.copyOf(fitted);
    }

    @Nullable
    public WeaponModType in(WeaponModSlot slot) {
        return fitted.get(slot);
    }

    public boolean has(WeaponModType type) {
        return fitted.get(type.slot()) == type;
    }

    public boolean isEmpty() {
        return fitted.isEmpty();
    }

    /** These mods with the slot holding the given one, or emptied when it is null. */
    public WeaponMods with(WeaponModSlot slot, @Nullable WeaponModType type) {
        EnumMap<WeaponModSlot, WeaponModType> changed = new EnumMap<>(WeaponModSlot.class);
        changed.putAll(fitted);
        if (type == null) {
            changed.remove(slot);
        } else {
            changed.put(slot, type);
        }
        return new WeaponMods(changed);
    }
}
