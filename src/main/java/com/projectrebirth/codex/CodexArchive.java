package com.projectrebirth.codex;

import java.util.List;
import java.util.function.Consumer;

import com.projectrebirth.ProjectRebirth;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** Append IDs only: saved player masks use the positions in this list. */
public final class CodexArchive {
    public static final List<String> DOCUMENTS = List.of(
            "archive_order", "archive_t1", "archive_circuit", "archive_severance", "archive_sealing", "archive_letter",
            "archive_reactor", "archive_ghoul", "archive_caravan", "archive_calamity", "archive_node", "archive_first_day",
            "archive_last_transmission");

    private CodexArchive() {}

    public static boolean visible(String id, int mask) {
        int index = DOCUMENTS.indexOf(id);
        return index < 0 || (mask & (1 << index)) != 0;
    }

    public static boolean unlock(ServerPlayer player, String id) {
        int index = DOCUMENTS.indexOf(id);
        if (index < 0) return false;
        int before = player.getData(CodexRegistry.ARCHIVE);
        int after = before | (1 << index);
        if (after == before) return false;
        player.setData(CodexRegistry.ARCHIVE, after);
        send(player);
        return true;
    }

    static void send(ServerPlayer player) {
        if (player.connection != null && player.connection.hasChannel(Update.TYPE)) {
            PacketDistributor.sendToPlayer(player, new Update(player.getData(CodexRegistry.ARCHIVE)));
        }
    }

    static void register(IEventBus bus) {
        bus.addListener((RegisterPayloadHandlersEvent event) -> event.registrar("1").playToClient(
                Update.TYPE, Update.CODEC, (payload, context) -> Update.client.accept(payload.mask())));
    }

    public record Update(int mask) implements CustomPacketPayload {
        static final Type<Update> TYPE = new Type<>(ProjectRebirth.id("codex_archive"));
        static final StreamCodec<ByteBuf, Update> CODEC = ByteBufCodecs.VAR_INT.map(Update::new, Update::mask);
        public static Consumer<Integer> client = ignored -> {};

        @Override
        public Type<Update> type() {
            return TYPE;
        }
    }
}
