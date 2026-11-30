package com.projectrebirth.client.render;

import org.jetbrains.annotations.Nullable;

import com.mojang.blaze3d.vertex.PoseStack;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/**
 * What the game calls to draw a weapon in the hand of a carrier: the model of the item file brings the hold, this draws the
 * weapon. Icons (windows, the ground, item frames) never come here, the same file makes them flat.
 */
public final class WeaponItemRenderer extends BlockEntityWithoutLevelRenderer {
    /** Who is being drawn, since the game does not tell this class. */
    @Nullable
    private static LivingEntity holder;

    /** The pistol's hold in models/item/pistol.json (lift in pixels, scale) and the middle of its grip below the origin. */
    private static final float PISTOL_LIFT = 2.6f;
    private static final float PISTOL_SCALE = 0.8f;
    private static final float PISTOL_GRIP_MIDDLE = 3.5f;
    private static final float PISTOL_HIP_TURN = 90.0f;

    public WeaponItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    public static void setHolder(@Nullable LivingEntity entity) {
        holder = entity;
    }

    @Override
    public void renderByItem(ItemStack stack, ItemDisplayContext context, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        float partialTick = Minecraft.getInstance().getTimer().getGameTimeDeltaPartialTick(false);
        boolean loose = context == ItemDisplayContext.GROUND || context == ItemDisplayContext.FIXED;
        // 1.10.0, block E: a survivor's gun in first person: its muzzle is not tracked (the shot effects find it themselves)
        boolean firstPerson = context.firstPerson();
        LivingEntity who = loose ? null : holder;
        WeaponView view = WeaponView.of(who, stack.getItem());
        view.update(who, partialTick);
        poseStack.pushPose();
        // The game has moved the drawing to the corner of a block.
        poseStack.translate(0.5f, 0.5f, 0.5f);
        // owner's change: a pistol at the hip (arm hanging) has its grip in the fist, running down out of it, the slide on
        // top of the fist and the barrel forward;
        // aimed (arm held out) it lies along the arm as models/item/pistol.json places it
        boolean thirdPerson = context == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND || context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND;
        if (thirdPerson && who != null && SurvivorGunPose.isPistol(stack) && SurvivorGunPose.pose(who, net.minecraft.world.InteractionHand.MAIN_HAND, stack)
                == SurvivorGunPose.PISTOL_AIM.getValue() && SurvivorStance.enabled()) {
            // owner's change: held in both hands the arms turn in; the pistol turns back in the fist to point along the look
            float side = context == ItemDisplayContext.THIRD_PERSON_LEFT_HAND ? -1.0f : 1.0f;
            poseStack.mulPose(com.mojang.math.Axis.YP.rotationDegrees(side * SurvivorStance.pistolTurnBack));
        } else if (thirdPerson && who != null && SurvivorGunPose.isPistol(stack)
                && !(who.isUsingItem() && who.getUsedItemHand() == net.minecraft.world.InteractionHand.MAIN_HAND)) {
            // undo the lift of the hold (blocks, before its scale), turn about the hand, bring the middle of the grip to it
            poseStack.translate(0.0f, -PISTOL_LIFT / 16.0f / PISTOL_SCALE, 0.0f);
            poseStack.mulPose(com.mojang.math.Axis.XP.rotationDegrees(PISTOL_HIP_TURN));
            poseStack.translate(0.0f, PISTOL_GRIP_MIDDLE / 16.0f, 0.0f);
        }
        // lying on the ground or in a frame it is just the model; only a held weapon tells where its muzzle is
        WeaponRenderer.INSTANCE.draw(poseStack, view, buffers, light, partialTick,
                WindowPose.isDrawing() || loose || firstPerson ? WeaponRenderer.Space.NONE : WeaponRenderer.Space.WORLD);
        poseStack.popPose();
    }
}
