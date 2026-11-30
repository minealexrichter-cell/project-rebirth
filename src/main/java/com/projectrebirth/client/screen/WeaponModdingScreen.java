package com.projectrebirth.client.screen;

import java.util.ArrayList;
import java.util.List;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.projectrebirth.client.render.WeaponRenderer;
import com.projectrebirth.client.render.WeaponView;
import com.projectrebirth.client.ui.UiColors;
import com.projectrebirth.client.ui.UiMachineScreen;
import com.projectrebirth.client.ui.UiPanels;
import com.projectrebirth.client.ui.UiSlots;
import com.projectrebirth.client.ui.UiText;
import com.projectrebirth.client.ui.UiTooltip;
import com.projectrebirth.weapons.WeaponModItem;
import com.projectrebirth.weapons.WeaponModSlot;
import com.projectrebirth.weapons.WeaponModType;
import com.projectrebirth.weapons.WeaponModding;
import com.projectrebirth.weapons.WeaponModdingMenu;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.cache.object.GeoQuad;
import software.bernie.geckolib.cache.object.GeoVertex;

/**
 * The modification window of the weapon workshop (1.10.0, block G) in the style "Industrial terminal": the weapon seen from
 * its side on a screen, muzzle to the left, with a slot for each of its places at the edge and a line from it to its place on
 * the model; the weapon's slot in the corner, the inventory and what the fitted parts do below.
 */
public class WeaponModdingScreen extends UiMachineScreen<WeaponModdingMenu> {
    private static final int W = 300;
    private static final int H = 235;
    private static final int SCREEN_Y = 25;
    private static final int SCREEN_H = 113;
    /** The part of the screen the model is fitted into (relative to the window). */
    private static final int MODEL_X = 46;
    private static final int MODEL_Y = 52;
    private static final int MODEL_W = 236;
    private static final int MODEL_H = 56;

    public WeaponModdingScreen(WeaponModdingMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title, W, H, "weapon_mods");
    }

    @Override
    protected void drawBody(GuiGraphics graphics, int x, int y, int mouseX, int mouseY) {
        UiPanels.screen(graphics, x + 7, y + SCREEN_Y, W - 14, SCREEN_H);
        ItemStack weapon = menu.weapon();
        // the weapon's own slot
        UiSlots.frame(graphics, UiSlots.Kind.UPGRADE, x + WeaponModdingMenu.WEAPON_X, y + WeaponModdingMenu.WEAPON_Y);
        UiText.centred(graphics, Component.translatable("screen.projectrebirth.weapon_modding.weapon"), x + WeaponModdingMenu.WEAPON_X + 8,
                y + WeaponModdingMenu.WEAPON_Y + 18, 40, UiColors.AMBER_DIM);
        if (weapon.isEmpty()) {
            UiText.wrapped(graphics, Component.translatable("screen.projectrebirth.weapon_modding.empty"), x + MODEL_X, y + MODEL_Y + 14, MODEL_W, 30,
                    UiColors.SCREEN_TEXT);
        } else {
            Placed placed = drawWeapon(graphics, weapon, x, y);
            for (WeaponModSlot slot : WeaponModSlot.values()) {
                if (!menu.hasSlot(slot)) {
                    continue;
                }
                int sx = x + WeaponModdingMenu.slotX(slot);
                int sy = y + WeaponModdingMenu.slotY(slot);
                int[] point = placed == null ? null : placed.point(slot);
                if (point != null) {
                    // from the edge of the slot that faces the place
                    boolean above = point[1] < sy;
                    boolean below = point[1] > sy + 16;
                    int fromX = point[0] < sx ? sx - 2 : point[0] > sx + 16 ? sx + 17 : sx + 8;
                    int fromY = above || below ? (above ? sy - 2 : sy + 17) : sy + 8;
                    if (above || below) {
                        // a vertical line first, then along to the place
                        graphics.fill(sx + 8, Math.min(fromY, point[1]), sx + 9, Math.max(fromY, point[1]) + 1, 0xFF8E7A55);
                        graphics.fill(Math.min(sx + 8, point[0]), point[1], Math.max(sx + 8, point[0]) + 1, point[1] + 1, 0xFF8E7A55);
                        graphics.fill(point[0] - 1, point[1] - 1, point[0] + 2, point[1] + 2, UiColors.AMBER);
                    } else {
                        Silhouette.leader(graphics, fromX, fromY, point[0], point[1]);
                    }
                }
                UiSlots.frame(graphics, UiSlots.Kind.UPGRADE, sx, sy);
                Component name = Component.translatable(slot.translationKey());
                int labelY = slot == WeaponModSlot.SCOPE ? sy - 9 : sy + 18;
                UiText.centred(graphics, name, sx + 8, labelY, 60, UiColors.TEXT_SECONDARY);
                if (menu.getSlot(WeaponModdingMenu.FIRST_MOD + slot.ordinal()).getItem().isEmpty()) {
                    tooltip(sx, sy, 16, 16, () -> UiTooltip.of(name).text(Component.translatable("screen.projectrebirth.weapon_modding.slot_hint." + slot.getSerializedName()),
                            UiColors.TEXT_SECONDARY));
                }
            }
        }
        inventory(graphics, x + 8, y + WeaponModdingMenu.INVENTORY_Y);
        drawSummary(graphics, weapon, x + 176, y + WeaponModdingMenu.INVENTORY_Y - 11);
    }

    /** What the fitted parts do, or how the window is used. */
    private void drawSummary(GuiGraphics graphics, ItemStack weapon, int ix, int iy) {
        int width = W - 7 - 176;
        UiPanels.screen(graphics, ix, iy, width, H - 7 - (WeaponModdingMenu.INVENTORY_Y - 11));
        text(graphics, UiText.upper(Component.translatable("screen.projectrebirth.weapon_modding.fitted")), ix + 5, iy + 5, width - 10, UiColors.AMBER);
        var fitted = weapon.isEmpty() ? null : WeaponModding.of(weapon);
        if (fitted == null || fitted.isEmpty()) {
            UiText.wrapped(graphics, Component.translatable("screen.projectrebirth.weapon_modding.help"), ix + 5, iy + 17, width - 10, 64, UiColors.SCREEN_TEXT);
            return;
        }
        // one line per part, its numbers under the mouse
        int line = iy + 17;
        for (WeaponModSlot slot : WeaponModSlot.values()) {
            WeaponModType type = fitted.in(slot);
            if (type == null) {
                continue;
            }
            Component name = Component.translatable(type.translationKey());
            text(graphics, Component.literal("• ").append(name), ix + 5, line, width - 10, UiColors.SCREEN_TEXT);
            tooltip(ix + 3, line - 1, width - 6, 10, () -> {
                List<Component> effects = new ArrayList<>();
                WeaponModItem.effectLines(type, effects);
                UiTooltip tip = UiTooltip.of(name);
                for (Component effect : effects) {
                    tip = tip.text(effect, UiColors.ENERGY_TEXT);
                }
                return tip;
            });
            line += 11;
        }
        text(graphics, Component.translatable("screen.projectrebirth.weapon_modding.hover"), ix + 5, iy + 62, width - 10, UiColors.TEXT_DIM);
        if (!WeaponModding.enabled()) {
            text(graphics, Component.translatable("message.projectrebirth.weapon_mod.disabled"), ix + 5, iy + 72, width - 10, UiColors.ERROR);
        }
    }

    /** Where the model was drawn: its origin on the screen and pixels per block, and its bones. */
    private record Placed(float originX, float originY, float scale, BakedGeoModel model) {
        /** The place of a slot's bone on the screen; null when the model has no such bone. */
        int[] point(WeaponModSlot slot) {
            GeoBone bone = model.getBone(slot.bone()).orElse(null);
            if (bone == null) {
                return null;
            }
            // the bone pivots are in pixels of the model; the muzzle (-Z) points left
            return new int[] {Math.round(originX + bone.getPivotZ() / 16.0f * scale), Math.round(originY - bone.getPivotY() / 16.0f * scale)};
        }
    }

    /** The weapon from its side, fitted into the middle of the screen; null if its model is not loaded. */
    private Placed drawWeapon(GuiGraphics graphics, ItemStack weapon, int x, int y) {
        WeaponView view = WeaponView.of(null, weapon.getItem()).useMods(weapon);
        BakedGeoModel model;
        try {
            model = WeaponRenderer.INSTANCE.getGeoModel().getBakedModel(WeaponRenderer.INSTANCE.getGeoModel().getModelResource(view));
        } catch (RuntimeException missing) {
            return null;
        }
        float[] bounds = {Float.MAX_VALUE, -Float.MAX_VALUE, Float.MAX_VALUE, -Float.MAX_VALUE};
        for (GeoBone bone : model.topLevelBones()) {
            measure(bone, bounds);
        }
        if (bounds[0] > bounds[1]) {
            return null;
        }
        float length = Math.max(0.1f, bounds[1] - bounds[0]);
        float height = Math.max(0.1f, bounds[3] - bounds[2]);
        float scale = Math.min(Math.min(MODEL_W / length, MODEL_H / height), 120.0f);
        float originX = x + MODEL_X + MODEL_W / 2.0f - (bounds[0] + bounds[1]) / 2.0f * scale;
        float originY = y + MODEL_Y + MODEL_H / 2.0f + (bounds[2] + bounds[3]) / 2.0f * scale;
        PoseStack pose = graphics.pose();
        pose.pushPose();
        pose.translate(originX, originY, 120.0f);
        pose.scale(scale, -scale, scale);
        pose.mulPose(Axis.YP.rotationDegrees(90.0f));
        Lighting.setupForEntityInInventory();
        view.update(null, 0.0f);
        WeaponRenderer.INSTANCE.draw(pose, view, graphics.bufferSource(), LightTexture.FULL_BRIGHT, 0.0f, WeaponRenderer.Space.NONE);
        graphics.flush();
        Lighting.setupFor3DItems();
        pose.popPose();
        return new Placed(originX, originY, scale, model);
    }

    /** Grows the bounds (z from, z to, y from, y to, in blocks) by the cubes of a bone and its children. */
    private static void measure(GeoBone bone, float[] bounds) {
        if (bone.getName().equals("muzzle_flash")) {
            return;
        }
        for (GeoCube cube : bone.getCubes()) {
            for (GeoQuad quad : cube.quads()) {
                if (quad == null) {
                    continue;
                }
                for (GeoVertex vertex : quad.vertices()) {
                    bounds[0] = Math.min(bounds[0], vertex.position().z);
                    bounds[1] = Math.max(bounds[1], vertex.position().z);
                    bounds[2] = Math.min(bounds[2], vertex.position().y);
                    bounds[3] = Math.max(bounds[3], vertex.position().y);
                }
            }
        }
        for (GeoBone child : bone.getChildBones()) {
            measure(child, bounds);
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
