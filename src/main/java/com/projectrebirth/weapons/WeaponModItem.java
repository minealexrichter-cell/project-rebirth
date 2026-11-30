package com.projectrebirth.weapons;

import java.util.List;

import com.projectrebirth.config.RebirthConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/** A weapon modification as an item (1.10.0, block G); fitted and taken off in the weapon workshop. */
public class WeaponModItem extends Item {
    private final WeaponModType type;

    public WeaponModItem(WeaponModType type, Properties properties) {
        super(properties);
        this.type = type;
    }

    public WeaponModType type() {
        return type;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.projectrebirth.weapon_mod.slot", Component.translatable(type.slot().translationKey()))
                .withStyle(ChatFormatting.GRAY));
        effectLines(type, tooltip);
        tooltip.add(Component.translatable("tooltip.projectrebirth.weapon_mod." + type.id()).withStyle(ChatFormatting.DARK_GRAY));
        if (type.onlyFor() != null) {
            tooltip.add(Component.translatable("tooltip.projectrebirth.weapon_mod.only." + type.onlyFor().location().getPath()).withStyle(ChatFormatting.DARK_GRAY));
        }
        tooltip.add(Component.translatable("tooltip.projectrebirth.weapon_mod.fit").withStyle(ChatFormatting.DARK_GRAY));
    }

    /** One line for each number the modification changes: "Recoil −40 %", "Zoom ×2". */
    public static void effectLines(WeaponModType type, List<Component> tooltip) {
        // tooltips are also built while the game loads, before the server config exists: then the defaults are shown
        boolean loaded = RebirthConfig.SERVER_SPEC.isLoaded();
        for (var entry : type.defaults().entrySet()) {
            WeaponModType.Effect effect = entry.getKey();
            double value = loaded ? WeaponModding.value(type, effect) : entry.getValue();
            Component shown;
            switch (effect) {
                case ZOOM -> shown = Component.literal("×" + number(value));
                case REACH, HIGHLIGHT_RANGE -> shown = Component.translatable("tooltip.projectrebirth.weapon_mod.blocks", number(value));
                case COOLDOWN -> shown = Component.translatable("tooltip.projectrebirth.weapon_mod.seconds", number(value / 20.0));
                case GRENADE_DAMAGE -> shown = Component.literal(number(value));
                default -> {
                    long percent = Math.round((value - 1.0) * 100.0);
                    shown = Component.literal((percent > 0 ? "+" : percent < 0 ? "−" : "") + Math.abs(percent) + " %");
                }
            }
            tooltip.add(Component.translatable("tooltip.projectrebirth.weapon_mod.effect." + effect.key, shown).withStyle(ChatFormatting.AQUA));
        }
    }

    private static String number(double value) {
        return value == Math.rint(value) ? Long.toString(Math.round(value)) : String.format(java.util.Locale.ROOT, "%.1f", value);
    }
}
