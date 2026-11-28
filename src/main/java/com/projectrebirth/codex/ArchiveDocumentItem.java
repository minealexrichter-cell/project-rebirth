package com.projectrebirth.codex;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

final class ArchiveDocumentItem extends Item {
    private final String entry;

    ArchiveDocumentItem(Properties properties, String entry) {
        super(properties);
        this.entry = entry;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer server) {
            boolean added = CodexArchive.unlock(server, entry);
            server.sendSystemMessage(Component.translatable(added ? "message.projectrebirth.archive_added"
                            : "message.projectrebirth.archive_known",
                    Component.translatable("codex.projectrebirth.entry." + entry)));
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }
}
