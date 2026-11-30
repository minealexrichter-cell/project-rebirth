package com.projectrebirth.client.render;

import java.util.Map;

import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import com.mojang.blaze3d.vertex.PoseStack;
import com.projectrebirth.client.WeaponClient;
import com.projectrebirth.config.RebirthConfig;
import com.projectrebirth.weapons.Weapons;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.client.ClientHooks;
import net.neoforged.neoforge.client.event.RenderHandEvent;

/**
 * Owner's change after block F: a survivor's gun in first person, held in the player's own hands (or those of the body they
 * are in). The gun sits at the hip and comes up to the eye while aimed (the right button held, as a bow); the hands reach
 * from the shoulders to its grip and foregrip; a shot kicks it back, a reload takes the other hand down to the magazine.
 */
public final class SurvivorHands {
    /**
     * How a gun is held, in the gun's own model units: the main fist on the grip, the other fist on the foregrip (for a
     * pistol it cups the main fist), the height of the line of sight above the grip point, and the size in the view.
     */
    private record Hold(Vector3f grip, Vector3f support, float sightHeight, float scale, boolean twoHandsAtHip, Vector3f hip, float hipYaw) {
    }

    private static final Map<String, Hold> HOLDS = Map.of(
            "pistol", new Hold(new Vector3f(0.0f, -3.0f, -0.6f), new Vector3f(0.0f, -4.0f, -1.0f), 5.4f, 0.5f, false,
                    // the pistol's hip place, turn and size come from the tunable fields below (hold())
                    new Vector3f(0.3f, -0.24f, -0.64f), 14.0f),
            "submachine_gun", new Hold(new Vector3f(0.0f, -3.0f, 1.5f), new Vector3f(0.0f, -3.0f, -8.5f), 7.3f, 0.55f, true, new Vector3f(0.22f, -0.2f, -0.56f), 5.0f),
            "carbine", new Hold(new Vector3f(0.0f, -3.0f, 1.5f), new Vector3f(0.0f, -0.5f, -14.0f), 7.4f, 0.5f, true, new Vector3f(0.22f, -0.2f, -0.56f), 5.0f));
    private static final Hold DEFAULT = HOLDS.get("carbine");

    /**
     * Owner's change: the pistol at rest as Scorched Guns holds its Defender pistol: bigger, higher and nearer the middle,
     * the muzzle turned in to the crosshair and a little up. Not final, so that a development client can tune it.
     */
    public static float pistolX = 0.33f;
    public static float pistolY = -0.27f;
    public static float pistolZ = -0.64f;
    public static float pistolYaw = 40.0f;
    public static float pistolPitch = 7.0f;
    public static float pistolRoll = 0.0f;
    public static float pistolScale = 0.56f;

    private static Hold hold(String id) {
        if (id.equals("pistol")) {
            Hold base = HOLDS.get("pistol");
            return new Hold(base.grip(), base.support(), base.sightHeight(), pistolScale, false, new Vector3f(pistolX, pistolY, pistolZ), pistolYaw);
        }
        return HOLDS.getOrDefault(id, DEFAULT);
    }

    /** For the development client: sets a tuning value by name; false if there is no such value. */
    public static boolean tune(String name, float value) {
        try {
            SurvivorHands.class.getField(name).setFloat(null, value);
            return true;
        } catch (ReflectiveOperationException | IllegalArgumentException e) {
            return false;
        }
    }

    private static final float AT_EYE_Z = -0.45f;
    private static final float HIP_PITCH = 3.0f;
    private static final Vector3f RIGHT_SHOULDER = new Vector3f(0.5f, -0.95f, 0.15f);
    private static final Vector3f LEFT_SHOULDER = new Vector3f(-0.5f, -0.95f, 0.15f);
    private static final Vector3f MAGAZINE = new Vector3f(0.0f, -5.0f, -1.0f);

    private SurvivorHands() {
    }

    /** Draws the gun and both hands instead of the game's own hands; true if it did. */
    public static boolean render(RenderHandEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!(minecraft.player instanceof AbstractClientPlayer player) || !Weapons.holdsSurvivorWeapon(player)
                || player.getVehicle() instanceof com.projectrebirth.powerarmor.PowerArmorEntity) {
            return false;
        }
        ItemStack stack = player.getMainHandItem();
        WeaponView view = WeaponView.of(player, stack.getItem());
        float partialTick = event.getPartialTick();
        view.update(player, partialTick);
        Hold hold = hold(view.id());
        boolean pistol = view.id().equals("pistol");
        // a two-handed gun takes the other hand too: whatever it holds stays out of sight
        if (event.getHand() != InteractionHand.MAIN_HAND) {
            return true;
        }
        float aim = view.aimAmount();
        float kick = view.kick();
        float side = player.getMainArm() == HumanoidArm.LEFT ? -1.0f : 1.0f;
        float unit = hold.scale() * WeaponRenderer.HELD_SCALE / 16.0f;
        // aimed, the line of sight is on the middle of the screen
        Vector3f eye = new Vector3f(0.0f, -hold.sightHeight() * unit - 0.02f, AT_EYE_Z);
        Vector3f place = new Vector3f(hold.hip()).lerp(eye, aim);
        place.x = (hold.hip().x * (1.0f - aim)) * side;
        float sway = Mth.sin((player.tickCount + partialTick) * 0.1f) * Math.min(1.0f, player.walkAnimation.speed()) * (1.0f - aim * 0.7f);
        place.add(sway * 0.012f, Math.abs(sway) * 0.01f, 0.0f);
        // aimed, the kick is short and straight back, so that the sight stays on the target
        place.z += kick * (0.06f - 0.03f * aim) + event.getEquipProgress() * 0.2f;
        place.y -= event.getEquipProgress() * 0.5f;
        float reload = reloadDip(player, stack);
        Matrix4f gun = new Matrix4f().translate(place)
                .rotateY(side * hold.hipYaw() * (1.0f - aim) * Mth.DEG_TO_RAD)
                .rotateX(((HIP_PITCH + (pistol ? pistolPitch : 0.0f)) * (1.0f - aim) + kick * (6.0f - 4.0f * aim)) * Mth.DEG_TO_RAD)
                .rotateZ(side * (pistol ? pistolRoll : 0.0f) * (1.0f - aim) * Mth.DEG_TO_RAD)
                // during a reload the gun tips over to show its magazine
                .rotateZ(side * reload * 25.0f * Mth.DEG_TO_RAD)
                .scale(hold.scale());

        PoseStack pose = event.getPoseStack();
        WeaponRenderer.INSTANCE.beginHand(pose);
        pose.pushPose();
        pose.mulPose(gun);
        WeaponRenderer.INSTANCE.draw(pose, view, event.getMultiBufferSource(), event.getPackedLight(), partialTick, WeaponRenderer.Space.VIEW);
        pose.popPose();

        Vector3f mainFist = gun.transformPosition(new Vector3f(hold.grip()).mul(WeaponRenderer.HELD_SCALE / 16.0f));
        Vector3f otherFist = gun.transformPosition(new Vector3f(hold.support()).mul(WeaponRenderer.HELD_SCALE / 16.0f));
        boolean twoHands = hold.twoHandsAtHip() || aim > 0.3f || reload > 0.0f;
        if (reload > 0.0f) {
            otherFist.lerp(gun.transformPosition(new Vector3f(MAGAZINE).mul(WeaponRenderer.HELD_SCALE / 16.0f)), reload);
        }
        HumanoidArm mainSide = player.getMainArm();
        Vector3f mainShoulder = new Vector3f(mainSide == HumanoidArm.RIGHT ? RIGHT_SHOULDER : LEFT_SHOULDER);
        Vector3f otherShoulder = new Vector3f(mainSide == HumanoidArm.RIGHT ? LEFT_SHOULDER : RIGHT_SHOULDER);
        arm(pose, event.getMultiBufferSource(), event.getPackedLight(), player, mainSide, mainFist, mainShoulder);
        if (twoHands) {
            arm(pose, event.getMultiBufferSource(), event.getPackedLight(), player, mainSide.getOpposite(), otherFist, otherShoulder);
        }
        return true;
    }

    /** 0 to 1 and back within the reload the server told this survivor. */
    private static float reloadDip(AbstractClientPlayer player, ItemStack stack) {
        long end = WeaponClient.survivorReloadEnd();
        RebirthConfig.WeaponStats stats = Weapons.statsOf(stack.getItem());
        long now = player.level().getGameTime();
        if (end <= now || stats == null) {
            return 0.0f;
        }
        float left = (end - now) / (float) stats.reloadTicks().get();
        return Mth.sin(Mth.clamp(1.0f - left, 0.0f, 1.0f) * Mth.PI);
    }

    /**
     * The player's arm (or the body's: the game's own hook draws it) with its fist at a point of the view, reaching there
     * from the shoulder at the edge of the screen.
     */
    private static void arm(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, HumanoidArm side, Vector3f fist,
                            Vector3f shoulder) {
        boolean right = side == HumanoidArm.RIGHT;
        Vector3f direction = new Vector3f(fist).sub(shoulder).normalize();
        pose.pushPose();
        pose.translate(fist.x, fist.y, fist.z);
        // the arm's box runs along +Y from the shoulder to the hand
        pose.mulPose(new Quaternionf().rotationTo(0.0f, 1.0f, 0.0f, direction.x, direction.y, direction.z));
        // from the part's pivot (-5, 2) or (5, 2) to the middle of its hand, one pixel short of its end
        pose.translate((right ? 6.0f : -6.0f) / 16.0f, -11.0f / 16.0f, 0.0f);
        if (!ClientHooks.renderSpecificFirstPersonArm(pose, buffers, light, player, side)
                && Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(player) instanceof PlayerRenderer renderer) {
            if (right) {
                renderer.renderRightHand(pose, buffers, light, player);
            } else {
                renderer.renderLeftHand(pose, buffers, light, player);
            }
        }
        pose.popPose();
    }
}
