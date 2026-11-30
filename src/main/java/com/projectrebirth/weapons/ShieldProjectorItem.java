package com.projectrebirth.weapons;

import java.util.List;

import com.projectrebirth.config.RebirthConfig;

import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/**
 * 1.10.0, block E: the field shield projector. Right click raises a wall in front (ShieldWallEntity) for its energy from the
 * cells in the inventory; then it rests (the item cooldown). Everyone may use it: a human, a body, a pilot (whose wall is
 * wider). In an electromagnetic storm it may fail: the energy is spent, no wall rises, the rest is short.
 */
public class ShieldProjectorItem extends Item {
    public ShieldProjectorItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) {
            return InteractionResultHolder.success(stack);
        }
        if (!RebirthConfig.SHIELD_ENABLED.get()) {
            return InteractionResultHolder.fail(stack);
        }
        return raise(player, stack) ? InteractionResultHolder.consume(stack) : InteractionResultHolder.fail(stack);
    }

    /** Server side. Public for tests. @return whether a wall stands now */
    public static boolean raise(Player player, ItemStack stack) {
        if (player.getCooldowns().isOnCooldown(stack.getItem())) {
            return false;
        }
        if (!EnergyCellItem.draw(player, RebirthConfig.SHIELD_ENERGY.get())) {
            player.displayClientMessage(Component.translatable("message.projectrebirth.shield.no_energy"), true);
            return false;
        }
        Level level = player.level();
        boolean storm = level instanceof ServerLevel server && com.projectrebirth.environment.Emi.stationFactor(server, player.blockPosition()) < 1.0f;
        if (storm && player.getRandom().nextFloat() < RebirthConfig.SHIELD_EMI_FAIL.get()) {
            player.getCooldowns().addCooldown(stack.getItem(), 40);
            ((ServerLevel) level).sendParticles(ParticleTypes.ELECTRIC_SPARK, player.getX(), player.getEyeY() - 0.4, player.getZ(), 12, 0.3, 0.3, 0.3, 0.1);
            player.displayClientMessage(Component.translatable("message.projectrebirth.shield.fault"), true);
            return false;
        }
        float[] size = ShieldWallEntity.size(player);
        ShieldWallEntity wall = ShieldWallEntity.raise(player, size[0], size[1], RebirthConfig.SHIELD_LIFE.get(),
                RebirthConfig.SHIELD_DURABILITY.get().floatValue());
        level.addFreshEntity(wall);
        player.getCooldowns().addCooldown(stack.getItem(), RebirthConfig.SHIELD_COOLDOWN.get());
        level.playSound(null, wall.getX(), wall.getY() + 1.0, wall.getZ(), WeaponRegistry.SHIELD_UP.get(), SoundSource.PLAYERS, 1.0f, 1.0f);
        return true;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.projectrebirth.shield.how").withStyle(ChatFormatting.GRAY));
        if (RebirthConfig.SERVER_SPEC.isLoaded()) {
            tooltip.add(Component.translatable("tooltip.projectrebirth.shield.numbers", RebirthConfig.SHIELD_ENERGY.get(),
                    RebirthConfig.SHIELD_LIFE.get() / 20, RebirthConfig.SHIELD_COOLDOWN.get() / 20).withStyle(ChatFormatting.AQUA));
        }
    }
}
