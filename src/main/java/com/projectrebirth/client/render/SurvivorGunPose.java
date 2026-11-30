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

    /**
     * Owner's change after 1.10 block F (in the manner of Scorched Guns 2): a long gun held as a real one. The main arm goes
     * down and forward to the grip, the stock against the shoulder; the other arm reaches out under the barrel; both follow
     * the look. Its gun is turned back to the look in the item's hold (models/item/*.json), so the barrel points ahead.
     */
    public static final EnumProxy<HumanoidModel.ArmPose> RIFLE_HOLD = new EnumProxy<>(HumanoidModel.ArmPose.class, true,
            (IArmPoseTransformer) SurvivorGunPose::holdRifle);
    /** The main arm's lean forward and inward, the other arm's reach (radians). */
    private static final float MAIN_PITCH = -0.85f;
    private static final float MAIN_INWARD = 0.35f;
    private static final float SUPPORT_PITCH = -1.45f;
    private static final float SUPPORT_INWARD = 0.75f;

    private SurvivorGunPose() {
    }

    /** The arm held out at the eyes, following the look up and down. */
    private static void aimPistol(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        var part = arm == HumanoidArm.RIGHT ? model.rightArm : model.leftArm;
        part.xRot = -Mth.HALF_PI + model.head.xRot;
        part.yRot = model.head.yRot + (arm == HumanoidArm.RIGHT ? -0.1f : 0.1f);
        part.zRot = 0.0f;
    }

    private static void holdRifle(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        boolean right = arm == HumanoidArm.RIGHT;
        var main = right ? model.rightArm : model.leftArm;
        var other = right ? model.leftArm : model.rightArm;
        float side = right ? 1.0f : -1.0f;
        main.xRot = MAIN_PITCH + model.head.xRot;
        main.yRot = -side * MAIN_INWARD + model.head.yRot;
        main.zRot = 0.0f;
        other.xRot = SUPPORT_PITCH + model.head.xRot;
        other.yRot = side * SUPPORT_INWARD + model.head.yRot;
        other.zRot = 0.0f;
    }

    /** The pose of a survivor's gun in this hand, or null for the game's own. */
    public static HumanoidModel.ArmPose pose(LivingEntity entity, InteractionHand hand, ItemStack stack) {
        if (hand != InteractionHand.MAIN_HAND || !(stack.getItem() instanceof WeaponItem weapon) || !weapon.isSurvivor()) {
            return null;
        }
        boolean aiming = entity.isUsingItem() && entity.getUsedItemHand() == hand;
        if (isPistol(stack)) {
            return aiming ? PISTOL_AIM.getValue() : HumanoidModel.ArmPose.ITEM;
        }
        return RIFLE_HOLD.getValue();
    }

    /** The one-handed gun. */
    public static boolean isPistol(ItemStack stack) {
        return stack.is(com.projectrebirth.weapons.WeaponRegistry.PISTOL.get());
    }

    static boolean holds(LivingEntity entity) {
        return Weapons.holdsSurvivorWeapon(entity);
    }
}
