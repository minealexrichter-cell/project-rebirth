package com.projectrebirth.weapons;

import java.util.function.Consumer;

import com.projectrebirth.ProjectRebirth;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * 1.10.0, block E: server to a survivor with a gun, when the reload starts or ends: when it ends (0 without one). A pilot's
 * reload is on the armor, seen by everyone; a survivor's only on their own screen.
 */
public record WeaponStatusPayload(long reloadEnd) implements CustomPacketPayload {
    public static final Type<WeaponStatusPayload> TYPE = new Type<>(ProjectRebirth.id("weapon_status"));
    public static final StreamCodec<ByteBuf, WeaponStatusPayload> STREAM_CODEC = ByteBufCodecs.VAR_LONG.map(WeaponStatusPayload::new,
            WeaponStatusPayload::reloadEnd);

    /** Set by the client side. */
    public static Consumer<WeaponStatusPayload> clientHandler = payload -> {
    };

    @Override
    public Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }

    static void register(IEventBus modEventBus) {
        modEventBus.addListener(WeaponStatusPayload::registerPayloads);
    }

    private static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, STREAM_CODEC, (payload, context) -> clientHandler.accept(payload));
    }
}
