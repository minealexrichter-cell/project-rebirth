package com.projectrebirth.client;

import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.environment.ContaminatedFood;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Shows the toxin load of contaminated food. */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID, value = Dist.CLIENT)
public final class WastelandClient {
    private WastelandClient() {
    }

    @SubscribeEvent
    static void onTooltip(ItemTooltipEvent event) {
        float load = ContaminatedFood.toxin(event.getItemStack());
        if (load > 0.0f) {
            event.getToolTip().add(1, Component.translatable("tooltip.projectrebirth.contaminated_food", Math.round(load)).withStyle(ChatFormatting.YELLOW));
        }
    }
}
