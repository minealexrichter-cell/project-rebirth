package com.projectrebirth.weapons;

import java.util.List;

import com.projectrebirth.config.RebirthConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;

/**
 * A gun: the same class for all of them, the differences are data and config. It keeps its rounds in the magazine component.
 * 1.10.0, block E: a weapon of survivors is used without power armor (a human or an artificial body), never by a pilot; it
 * is aimed as a bow is drawn (holding the right button), which every player sees and which slows the walk.
 */
public class WeaponItem extends Item {
    private final boolean survivor;

    public WeaponItem(Properties properties) {
        this(properties, false);
    }

    public WeaponItem(Properties properties, boolean survivor) {
        super(properties);
        this.survivor = survivor;
    }

    /** A weapon of survivors (block E) rather than of power armor. */
    public boolean isSurvivor() {
        return survivor;
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(net.minecraft.world.level.Level level, net.minecraft.world.entity.player.Player player,
                                                                    net.minecraft.world.InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        // a survivor's gun is aimed as long as the right button is held; outside the hands that hold it nothing happens
        if (survivor && hand == net.minecraft.world.InteractionHand.MAIN_HAND && Weapons.maySurvivorUse(player)) {
            player.startUsingItem(hand);
            return net.minecraft.world.InteractionResultHolder.consume(stack);
        }
        return net.minecraft.world.InteractionResultHolder.pass(stack);
    }

    @Override
    public int getUseDuration(ItemStack stack, net.minecraft.world.entity.LivingEntity entity) {
        return survivor ? 72000 : 0;
    }

    @Override
    public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack stack) {
        return net.minecraft.world.item.UseAnim.NONE;
    }

    /** Spending a round changes the item; that must not look like taking out another weapon. */
    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged || !oldStack.is(newStack.getItem());
    }

    /** 1.10.0, block D: a melee weapon has no magazine to show. */
    private boolean isMelee(TooltipContext context) {
        var registries = context.registries();
        if (registries == null) {
            return false;
        }
        return registries.lookup(WeaponRegistry.WEAPONS)
                .flatMap(lookup -> lookup.get(net.minecraft.resources.ResourceKey.create(WeaponRegistry.WEAPONS, BuiltInRegistries.ITEM.getKey(this))))
                .map(holder -> holder.value().method() == WeaponDefinition.FireMethod.MELEE).orElse(false);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        // Tooltips are also built while the game loads, before the server config exists.
        if (RebirthConfig.SERVER_SPEC.isLoaded()) {
            RebirthConfig.WeaponStats stats = RebirthConfig.weapon(BuiltInRegistries.ITEM.getKey(this).getPath());
            if (stats != null && !isMelee(context)) {
                tooltip.add(Component.translatable("tooltip.projectrebirth.weapon.magazine", Weapons.ammoIn(stack), WeaponModding.magazine(stack, stats))
                        .withStyle(ChatFormatting.AQUA));
            }
        }
        // 1.10.0: the kind of rounds, when it is not the standard one
        AmmoKind kind = Weapons.loadedKind(stack);
        if (kind != AmmoKind.STANDARD && Weapons.ammoIn(stack) > 0) {
            tooltip.add(Component.translatable("tooltip.projectrebirth.weapon.kind", Component.translatable(kind.translationKey())).withStyle(ChatFormatting.AQUA));
        }
        // 1.10.0, block G: the fitted modifications
        for (var entry : WeaponModding.of(stack).fitted().entrySet()) {
            tooltip.add(Component.translatable("tooltip.projectrebirth.weapon.mod", Component.translatable(entry.getKey().translationKey()),
                    Component.translatable(entry.getValue().translationKey())).withStyle(ChatFormatting.GREEN));
        }
        tooltip.add(Component.translatable(survivor ? "tooltip.projectrebirth.weapon.survivor" : "tooltip.projectrebirth.weapon.needs_armor")
                .withStyle(ChatFormatting.GRAY));
    }
}
