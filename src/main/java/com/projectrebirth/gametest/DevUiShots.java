package com.projectrebirth.gametest;

import java.nio.file.Files;
import java.nio.file.Path;

import com.projectrebirth.ProjectRebirth;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;

/**
 * Development only (the gametest package is not in the jar), 1.8.0: screenshots of windows on request, without touching
 * the game window. Write a name into {@code <game dir>/ui_shot.txt}; on the next tick the client saves the frame as
 * {@code screenshots/<name>.png} and deletes the request. Used for the window gallery (docs/screenshots/ui/).
 * A command (without "/") written into {@code <game dir>/ui_cmd.txt} runs as if typed in the chat: a client command such as
 * {@code rbdev ui check}, or else a server command.
 */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID, value = Dist.CLIENT)
public final class DevUiShots {
    private DevUiShots() {
    }

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null || minecraft.level.getGameTime() % 7 != 0) {
            return;
        }
        // only in the game folder of the second test client: the owner plays in run/, and a command meant for a check must not reach that world
        if (!minecraft.gameDirectory.toPath().toAbsolutePath().normalize().endsWith("run-client2")) {
            return;
        }
        Path command = minecraft.gameDirectory.toPath().resolve("ui_cmd.txt");
        if (Files.exists(command)) {
            try {
                String text = Files.readString(command).trim();
                Files.delete(command);
                if (text.equals("hud_editor")) {
                    minecraft.setScreen(new com.projectrebirth.client.hud.HudEditorScreen());
                    return;
                }
                if (text.equals("close")) {
                    if (minecraft.player != null) {
                        minecraft.player.closeContainer();
                    }
                    minecraft.setScreen(null);
                    return;
                }
                // 1.8.0, block K: the frame time of the HUD and the console's map (no frame limit, no vsync; the frames of the
                // last second; the HUD hidden or shown as with F1)
                if (text.equals("perf")) {
                    minecraft.options.framerateLimit().set(260);
                    minecraft.options.enableVsync().set(false);
                    minecraft.getWindow().updateVsync(false);
                    return;
                }
                if (text.startsWith("fps")) {
                    ProjectRebirth.LOGGER.info("UI fps {}: {} ({})", text.substring(3).trim(), minecraft.getFps(), minecraft.fpsString);
                    return;
                }
                // 1.10.0: hold or let go of the right or left button, as a player would (key use|attack down|up)
                if (text.startsWith("key ")) {
                    String[] parts = text.split(" ");
                    var mapping = parts[1].equals("use") ? minecraft.options.keyUse : minecraft.options.keyAttack;
                    net.minecraft.client.KeyMapping.set(mapping.getKey(), parts.length > 2 && parts[2].equals("down"));
                    return;
                }
                // 1.10.0: reload the resources (models, textures) after a change of the built resources
                // 1.10.0: the camera: first, back (third person from behind) or front
                if (text.startsWith("camera ")) {
                    String which = text.substring(7).trim();
                    minecraft.options.setCameraType(which.equals("back") ? net.minecraft.client.CameraType.THIRD_PERSON_BACK
                            : which.equals("front") ? net.minecraft.client.CameraType.THIRD_PERSON_FRONT : net.minecraft.client.CameraType.FIRST_PERSON);
                    return;
                }
                // owner's change after 1.9.0: tune a value of the rifle stance while the game runs (stance <name> <value>)
                if (text.startsWith("stance ")) {
                    String[] parts = text.split(" ");
                    boolean set = parts.length == 3 && com.projectrebirth.client.render.SurvivorStance.tune(parts[1], Float.parseFloat(parts[2]));
                    ProjectRebirth.LOGGER.info("UI stance {} = {}: {}", parts.length > 1 ? parts[1] : "?", parts.length > 2 ? parts[2] : "?", set ? "set" : "no such value");
                    return;
                }
                // the mod's HUD off or on, to see what is under it (hud on|off)
                if (text.startsWith("hud ")) {
                    com.projectrebirth.config.RebirthClientConfig.HUD_ENABLED.set(text.endsWith("on"));
                    return;
                }
                if (text.equals("reloadres")) {
                    minecraft.reloadResourcePacks();
                    return;
                }
                if (text.startsWith("hidegui ")) {
                    minecraft.options.hideGui = Boolean.parseBoolean(text.substring(8).trim());
                    return;
                }
                if (text.startsWith("click ") && minecraft.screen != null) {
                    // a left click on the open window at GUI coordinates (x y), as the mouse would give it
                    String[] at = text.split(" ");
                    double x = Double.parseDouble(at[1]), y = Double.parseDouble(at[2]);
                    minecraft.screen.mouseClicked(x, y, 0);
                    minecraft.screen.mouseReleased(x, y, 0);
                    ProjectRebirth.LOGGER.info("UI click at {} {} (window {}x{}, scale {})", x, y, minecraft.getWindow().getGuiScaledWidth(),
                            minecraft.getWindow().getGuiScaledHeight(), minecraft.getWindow().getGuiScale());
                    return;
                }
                // 1.9.0: the player's inventory, and the mouse put at GUI coordinates (x y) for a tooltip
                if (text.equals("inventory") && minecraft.player != null) {
                    minecraft.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(minecraft.player));
                    return;
                }
                // 1.9.0: the Codex on an entry, and a key pressed in the open window (262 = right arrow, to turn a page)
                if (text.startsWith("codex ")) {
                    minecraft.setScreen(com.projectrebirth.client.codex.CodexScreen.openFrom(null, text.substring(6).trim()));
                    return;
                }
                if (text.startsWith("key ") && minecraft.screen != null) {
                    minecraft.screen.keyPressed(Integer.parseInt(text.substring(4).trim()), 0, 0);
                    return;
                }
                if (text.startsWith("mouse ")) {
                    String[] at = text.split(" ");
                    double scale = minecraft.getWindow().getGuiScale();
                    org.lwjgl.glfw.GLFW.glfwSetCursorPos(minecraft.getWindow().getWindow(), Double.parseDouble(at[1]) * scale, Double.parseDouble(at[2]) * scale);
                    return;
                }
                // 1.9.0, block E: a right click on the creature under the crosshair (a wanderer's trade)
                if (text.equals("use") && minecraft.player != null && minecraft.gameMode != null && minecraft.crosshairPickEntity != null) {
                    minecraft.gameMode.interact(minecraft.player, minecraft.crosshairPickEntity, net.minecraft.world.InteractionHand.MAIN_HAND);
                    return;
                }
                // the same on the block under the crosshair with the held item (a spawn egg)
                if (text.equals("useblock") && minecraft.player != null && minecraft.gameMode != null
                        && minecraft.hitResult instanceof net.minecraft.world.phys.BlockHitResult hit) {
                    minecraft.gameMode.useItemOn(minecraft.player, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
                    return;
                }
                if (text.equals("respawn")) {
                    if (minecraft.player != null && minecraft.player.isDeadOrDying()) {
                        minecraft.player.respawn();
                        minecraft.setScreen(null);
                    }
                    return;
                }
                if (!net.neoforged.neoforge.client.ClientCommandHandler.runCommand(text) && minecraft.getConnection() != null) {
                    minecraft.getConnection().sendCommand(text);
                }
            } catch (Exception e) {
                ProjectRebirth.LOGGER.warn("UI command failed", e);
            }
        }
        Path request = minecraft.gameDirectory.toPath().resolve("ui_shot.txt");
        if (!Files.exists(request)) {
            return;
        }
        try {
            String name = Files.readString(request).trim().replaceAll("[^A-Za-z0-9_\\-]", "_");
            Files.delete(request);
            minecraft.execute(() -> Screenshot.grab(minecraft.gameDirectory, name.isEmpty() ? "ui" : name + ".png",
                    minecraft.getMainRenderTarget(), message -> ProjectRebirth.LOGGER.info("UI shot: {}", message.getString())));
        } catch (Exception e) {
            ProjectRebirth.LOGGER.warn("UI shot failed", e);
        }
    }
}
