package com.projectrebirth.weapons;

import java.util.List;

import com.projectrebirth.config.RebirthConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.energy.IEnergyStorage;

/**
 * 1.10.0, block E: an energy cell of the weapons, for the shield projector now and the energy weapons of block F. It keeps
 * its charge in the item; an empty cell stays a cell. Right-clicked on a battery (or any block that gives energy) it is
 * filled from it at once.
 */
public class EnergyCellItem extends Item {
    public EnergyCellItem(Properties properties) {
        super(properties);
    }

    public static int capacity() {
        return RebirthConfig.SHIELD_CELL_CAPACITY.get();
    }

    public static int charge(ItemStack stack) {
        return stack.getOrDefault(WeaponRegistry.CELL_CHARGE.get(), 0);
    }

    public static void setCharge(ItemStack stack, int charge) {
        stack.set(WeaponRegistry.CELL_CHARGE.get(), Mth.clamp(charge, 0, capacity()));
    }

    /**
     * Takes this much energy from the cells in the inventory, the fullest first; nothing if they hold less in all.
     *
     * @return whether it was taken
     */
    public static boolean draw(Player player, int amount) {
        var inventory = player.getInventory();
        int total = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i).getItem() instanceof EnergyCellItem) {
                total += charge(inventory.getItem(i));
            }
        }
        if (total < amount) {
            return false;
        }
        int left = amount;
        while (left > 0) {
            ItemStack fullest = ItemStack.EMPTY;
            for (int i = 0; i < inventory.getContainerSize(); i++) {
                ItemStack stack = inventory.getItem(i);
                if (stack.getItem() instanceof EnergyCellItem && charge(stack) > charge(fullest)) {
                    fullest = stack;
                }
            }
            int part = Math.min(left, charge(fullest));
            setCharge(fullest, charge(fullest) - part);
            left -= part;
        }
        return true;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        IEnergyStorage storage = context.getLevel().getCapability(Capabilities.EnergyStorage.BLOCK, context.getClickedPos(), null);
        if (storage == null) {
            return InteractionResult.PASS;
        }
        if (!context.getLevel().isClientSide) {
            ItemStack stack = context.getItemInHand();
            int missing = capacity() - charge(stack);
            int taken = storage.extractEnergy(missing, false);
            setCharge(stack, charge(stack) + taken);
            if (context.getPlayer() != null) {
                context.getPlayer().displayClientMessage(Component.translatable("message.projectrebirth.cell.charged", charge(stack), capacity()), true);
            }
        }
        return InteractionResult.sidedSuccess(context.getLevel().isClientSide);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return true;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0f * charge(stack) / Math.max(1, capacity()));
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0x7FD4FF;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        if (RebirthConfig.SERVER_SPEC.isLoaded()) {
            tooltip.add(Component.translatable("tooltip.projectrebirth.cell.charge", charge(stack), capacity()).withStyle(ChatFormatting.AQUA));
        }
        tooltip.add(Component.translatable("tooltip.projectrebirth.cell.how").withStyle(ChatFormatting.GRAY));
    }
}
