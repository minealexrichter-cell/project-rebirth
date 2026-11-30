package com.projectrebirth.client.render;

import java.util.Map;
import java.util.WeakHashMap;

import com.projectrebirth.config.RebirthClientConfig;
import com.projectrebirth.weapons.WeaponItem;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.common.asm.enumextension.EnumProxy;
import net.neoforged.neoforge.client.IArmPoseTransformer;

/**
 * Owner's change after 1.9.0: the rifle stance of a survivor's long gun (submachine gun, carbine) seen from the side. The
 * body stands turned with the gun's shoulder back, so the stock comes to that shoulder; the main arm points along the
 * look, with the gun in its fist; the other arm reaches across to the foregrip. At rest the muzzle is held low, aimed
 * (the right button, as a bow) it comes up to the line of the look. Looking down the arms follow the look fully, looking
 * up only part of the way, as a shoulder cannot lift a gun straight up. Players, artificial bodies (their arms come from
 * the vanilla model, see PilotArmPose) and wanderers share it. Drawing only: the shot goes where the player looks.
 * The pistol (owner's second change) is held in both hands, the body square to the look: low in front at rest, on the
 * look when aimed (SurvivorGunPose calls {@link #posePistol}).
 * <p>
 * The angles are in degrees and not final, so that a development client can tune them while the game runs.
 */
public final class SurvivorStance {
    /** How far the body turns from the look, to the side of the gun's shoulder. */
    public static float bodyTurn = 45.0f;
    /** The main arm's yaw from the look (positive outward) at rest and aimed: at rest the gun lies across the body. */
    public static float mainYawRest = -20.0f;
    public static float mainYawAim = 0.0f;
    /** The other arm's yaw from the look (positive across the body, to the gun). */
    public static float supportYawRest = 50.0f;
    public static float supportYawAim = 30.0f;
    /** How far the muzzle hangs below the look at rest (aimed it is on the look). */
    public static float restDrop = 25.0f;
    /** The other arm a little below the main one (positive is lower), at rest and aimed: its hand under the foregrip. */
    public static float supportDropRest = 16.0f;
    public static float supportDropAim = 5.0f;
    /** The share of the look's pitch the arms follow, down and up. */
    public static float followDown = 0.9f;
    public static float followUp = 0.6f;
    /** The arms' roll (positive turns the elbow out). */
    public static float mainRoll = 0.0f;
    public static float supportRoll = 0.0f;

    /**
     * Owner's change: the pistol in both hands. Both arms turn in by this much, so the hands meet in front of the chest; the
     * pistol is turned back by the same angle in the fist (WeaponItemRenderer), so it points along the look.
     */
    public static float pistolInward = 28.0f;
    /** How far the pistol points below the look at rest (aimed it is on the look). */
    public static float pistolRestDrop = 40.0f;
    /** The other arm a little below the main one, its hand under the grip. */
    public static float pistolSupportDrop = 4.0f;
    /** How far the pistol is turned back in the fist to point along the look (about as far as the arms turn in). */
    public static float pistolTurnBack = -28.0f;

    /** The value of the enum is added by META-INF/enumextensions.json. */
    public static final EnumProxy<HumanoidModel.ArmPose> LONG_GUN = new EnumProxy<>(HumanoidModel.ArmPose.class, true,
            (IArmPoseTransformer) SurvivorStance::poseArms);

    /** The body angles taken away during a drawing, to be put back after it. */
    private static final Map<LivingEntity, float[]> TURNED = new WeakHashMap<>();

    private SurvivorStance() {
    }

    public static boolean enabled() {
        return RebirthClientConfig.CLIENT_SPEC.isLoaded() && RebirthClientConfig.WEAPON_RIFLE_STANCE.get();
    }

    /** A survivor's long gun in the main hand, held with the stance. */
    public static boolean holds(LivingEntity entity) {
        ItemStack stack = entity.getMainHandItem();
        return enabled() && stack.getItem() instanceof WeaponItem weapon && weapon.isSurvivor() && !SurvivorGunPose.isPistol(stack)
                && !entity.isSwimming() && !entity.isFallFlying() && !entity.isPassenger();
    }

    private static float side(LivingEntity entity) {
        return entity.getMainArm() == HumanoidArm.LEFT ? -1.0f : 1.0f;
    }

    /** 0 at rest, 1 aimed, eased as the gun comes up (the gun's own view keeps the amount). */
    static float aim(LivingEntity entity) {
        float amount = WeaponView.of(entity, entity.getMainHandItem().getItem()).aimAmount();
        return amount * amount * (3.0f - 2.0f * amount);
    }

    /** Both arms at once: vanilla poses the main arm of a two-handed item last, so this sets the other one too. */
    private static void poseArms(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        float side = arm == HumanoidArm.LEFT ? -1.0f : 1.0f;
        ModelPart main = arm == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
        ModelPart support = arm == HumanoidArm.LEFT ? model.rightArm : model.leftArm;
        float aim = aim(entity);
        float pitch = model.head.xRot;
        float lowered = (1.0f - aim) * restDrop * Mth.DEG_TO_RAD;
        // looking down, a gun held low at rest only goes lower once the look is below it
        float down = pitch > 0.0f ? Math.max(pitch * followDown, lowered) : lowered + pitch * followUp;
        float raise = -Mth.HALF_PI + down;
        main.xRot = raise;
        main.yRot = model.head.yRot + side * Mth.lerp(aim, mainYawRest, mainYawAim) * Mth.DEG_TO_RAD;
        main.zRot = side * mainRoll * Mth.DEG_TO_RAD;
        support.xRot = raise + Mth.lerp(aim, supportDropRest, supportDropAim) * Mth.DEG_TO_RAD;
        support.yRot = model.head.yRot + side * Mth.lerp(aim, supportYawRest, supportYawAim) * Mth.DEG_TO_RAD;
        support.zRot = -side * supportRoll * Mth.DEG_TO_RAD;
    }

    /** The pistol in both hands: at rest low in front of the body, aimed on the look; the body stays square to the look. */
    static void posePistol(HumanoidModel<?> model, LivingEntity entity, HumanoidArm arm) {
        float side = arm == HumanoidArm.LEFT ? -1.0f : 1.0f;
        ModelPart main = arm == HumanoidArm.LEFT ? model.leftArm : model.rightArm;
        ModelPart support = arm == HumanoidArm.LEFT ? model.rightArm : model.leftArm;
        float aim = aim(entity);
        float pitch = model.head.xRot;
        float lowered = (1.0f - aim) * pistolRestDrop * Mth.DEG_TO_RAD;
        float down = pitch > 0.0f ? Math.max(pitch * followDown, lowered) : lowered + pitch * followUp;
        float raise = -Mth.HALF_PI + down;
        main.xRot = raise;
        main.yRot = model.head.yRot - side * pistolInward * Mth.DEG_TO_RAD;
        main.zRot = 0.0f;
        support.xRot = raise + pistolSupportDrop * Mth.DEG_TO_RAD;
        support.yRot = model.head.yRot + side * pistolInward * Mth.DEG_TO_RAD;
        support.zRot = 0.0f;
    }

    /**
     * Turns the body of a holder to the stance for one drawing; {@link #restoreBody} puts it back. Turning the body (not the
     * drawing) also turns the head back to the look, so the head and the shot keep their direction.
     */
    public static void turnBody(LivingEntity entity) {
        if (!holds(entity) || TURNED.containsKey(entity)) {
            return;
        }
        TURNED.put(entity, new float[] {entity.yBodyRotO, entity.yBodyRot});
        float turn = side(entity) * bodyTurn;
        // the body turns about the look: a body behind the look (walking backwards, turning) still ends turned from it
        entity.yBodyRotO = entity.yHeadRotO + turn;
        entity.yBodyRot = entity.yHeadRot + turn;
    }

    public static void restoreBody(LivingEntity entity) {
        float[] saved = TURNED.remove(entity);
        if (saved != null) {
            entity.yBodyRotO = saved[0];
            entity.yBodyRot = saved[1];
        }
    }

    /** For the development client: sets a tuning value by name; false if there is no such value. */
    public static boolean tune(String name, float value) {
        try {
            SurvivorStance.class.getField(name).setFloat(null, value);
            return true;
        } catch (ReflectiveOperationException | IllegalArgumentException e) {
            return false;
        }
    }
}
