package com.projectrebirth.weapons;

import java.util.List;

import com.projectrebirth.technology.KeptInRecipe;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * The blueprint of a rare weapon modification (1.10.0, block G), found in ruins, bought from wanderers or taken from the nodes
 * of the machine mind. The workshop recipe of the modification needs it in an input slot but does not use it up.
 */
public class BlueprintItem extends Item implements KeptInRecipe {
    private final WeaponModType of;

    public BlueprintItem(WeaponModType of, Properties properties) {
        super(properties);
        this.of = of;
    }

    public WeaponModType of() {
        return of;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.projectrebirth.blueprint.of", Component.translatable(of.translationKey())).withStyle(ChatFormatting.AQUA));
        tooltip.add(Component.translatable("tooltip.projectrebirth.blueprint.kept").withStyle(ChatFormatting.GRAY));
    }
}
