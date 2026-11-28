package com.projectrebirth.environment;

import java.util.function.Consumer;

import com.projectrebirth.ProjectRebirth;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.neoforged.bus.api.IEventBus;

/** A separate HUD state, so a local event does not change the weather or fog. */
public record LocalEventPayload(String event, int seconds, int direction, boolean active) implements CustomPacketPayload {
    public static final Type<LocalEventPayload> TYPE = new Type<>(ProjectRebirth.id("local_event"));
    public static final LocalEventPayload CALM = new LocalEventPayload("", 0, 0, false);
    public static final StreamCodec<ByteBuf, LocalEventPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, LocalEventPayload::event,
            ByteBufCodecs.VAR_INT, LocalEventPayload::seconds,
            ByteBufCodecs.VAR_INT, LocalEventPayload::direction,
            ByteBufCodecs.BOOL, LocalEventPayload::active,
            LocalEventPayload::new);
    public static Consumer<LocalEventPayload> clientHandler = payload -> {};

    static LocalEventPayload of(LocalEvents.Alert alert) {
        return new LocalEventPayload(alert.kind().id, alert.seconds(), alert.direction(), alert.active());
    }

    public LocalEvents.Alert alert(int elapsed) {
        LocalEvents.Kind kind = LocalEvents.Kind.byId(event);
        return kind == null ? null : new LocalEvents.Alert(kind, Math.max(0, seconds - elapsed), Math.floorMod(direction, 4), active);
    }

    static void register(IEventBus bus) {
        bus.addListener((net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent event) ->
                event.registrar("1").playToClient(TYPE, CODEC, (payload, context) -> clientHandler.accept(payload)));
    }

    @Override
    public Type<LocalEventPayload> type() {
        return TYPE;
    }
}
