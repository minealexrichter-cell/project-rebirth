package com.projectrebirth.client.render;

import com.projectrebirth.weapons.WeaponItem;
import com.projectrebirth.weapons.Weapons;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * 1.10.0, block E: how a survivor holds a gun. A pistol hangs in the hand and, aimed, is held out at arm's length at the
 * eyes; a submachine gun or a carbine is held with both hands in front (the crossbow's pose of the game), the more so when
 * aimed. Artificial bodies get the same arms from the vanilla model (PilotArmPose).
 */
public final class SurvivorGunPose {
    /** The value of the enum is added by META-INF/enumextensions.json. */
    public static final EnumProxy<HumanoidModel.ArmPose> PISTOL_AIM = new EnumProxy<>(HumanoidModel.ArmPose.class, true,
            (IArmPoseTransformer) SurvivorGunPose::aimPistol);

    private SurvivorGunPose() {
    }

    /** The arm held out at the eyes, following the look up and down. */
    private static void aimPistol(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        // owner's change: with the stance on, the pistol hangs muzzle down at rest and comes up to the eyes when aimed
        if (SurvivorStance.enabled()) {
            SurvivorStance.posePistol(model, entity, arm);
            return;
        }
        var part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        part.xRot = -Mth.HALF_PI + model.head.xRot;
        part.yRot = model.head.yRot + (arm == HumanoidArm.RIGHT ? -0.1f : 0.1f);
        part.zRot = 0.0f;
    }

    /** The pose of a survivor's gun in this hand, or null for the game's own. */
    public static HumanoidModel.ArmPose pose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || !(stack.getItem() instanceof WeaponItem weapon) || !weapon.isSurvivor()) {
            return null;
        }
        boolean aiming = entity.isUsingItem() && entity.getUsedItemHand() == hand;
        if (isPistol(stack)) {
            return aiming || SurvivorStance.enabled() && !entity.isSwimming() && !entity.isFallFlying() && !entity.isPassenger()
                    ? PISTOL_AIM.getValue() : HumanoidModel.ArmPose.ITEM;
        }
        // owner's change after 1.9.0: the rifle stance (SurvivorStance); with it off, a long gun is held as a loaded crossbow,
        // sunk into the arm (models/item/*.json)
        return SurvivorStance.holds(entity) ? SurvivorStance.LONG_GUN.getValue() : HumanoidModel.ArmPose.CROSSBOW_HOLD;
    }

    /** The one-handed gun. */
    public static boolean isPistol(ItemStack stack) {
        return stack.is(com.projectrebirth.weapons.WeaponRegistry.PISTOL.get());
    }

    static boolean holds(LivingEntity entity) {
        return Weapons.holdsSurvivorWeapon(entity);
    }
}
