package com.projectrebirth.client;

import java.util.EnumMap;
import java.util.Map;

import org.lwjgl.glfw.GLFW;

import com.mojang.blaze3d.platform.InputConstants;
import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.bodies.BodyClass;
import com.projectrebirth.bodies.BodyEntities;
import com.projectrebirth.bodies.CapsuleNetwork;
import com.projectrebirth.bodies.ReturnToHumanPayload;
import com.projectrebirth.bodies.TransferService;
import com.projectrebirth.client.render.ArtificialBodyRenderer;
import com.projectrebirth.client.render.BodyArmRenderer;
import com.projectrebirth.client.render.HumanShellRenderer;
import com.projectrebirth.client.render.PossessedPlayerRenderer;
import com.projectrebirth.client.screen.ArmorMountingScreen;
import com.projectrebirth.client.render.WindowPose;
import com.projectrebirth.client.screen.BodyInventoryScreen;
import com.projectrebirth.client.screen.BodyModificationScreen;
import com.projectrebirth.client.screen.CapsuleScreen;
import com.projectrebirth.client.screen.FactionScreen;
import com.projectrebirth.client.screen.GeneratorScreen;
import com.projectrebirth.client.screen.MaintenanceScreen;
import com.projectrebirth.client.screen.StationScreen;
import com.projectrebirth.technology.TechMenus;
import com.projectrebirth.factions.ClientFactionCache;
import com.projectrebirth.client.screen.HudSettingsScreen;
import com.projectrebirth.config.RebirthClientConfig;

import net.minecraft.client.DeltaTracker;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderArmEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Client-only entry point. NeoForge never loads this class on a dedicated server,
 * so rendering, models, key bindings and HUD are registered from here.
 */
@Mod(value = ProjectRebirth.MOD_ID, dist = Dist.CLIENT)
public class ProjectRebirthClient {
    private static final KeyMapping RETURN_KEY = new KeyMapping("key.projectrebirth.return_to_human",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_Z, "key.categories.projectrebirth");
    private static final KeyMapping FACTION_KEY = new KeyMapping("key.projectrebirth.factions",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_G, "key.categories.projectrebirth");
    private static final KeyMapping HUD_SETTINGS_KEY = new KeyMapping("key.projectrebirth.hud_settings",
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_H, "key.categories.projectrebirth");

    private final Map<BodyClass, PossessedPlayerRenderer> possessedRenderers = new EnumMap<>(BodyClass.class);
    private BodyArmRenderer armRenderer;

    public ProjectRebirthClient(IEventBus modEventBus, ModContainer modContainer) {
        modContainer.registerConfig(ModConfig.Type.CLIENT, RebirthClientConfig.CLIENT_SPEC);
        modContainer.registerExtensionPoint(IConfigScreenFactory.class, (container, parent) -> new HudSettingsScreen(parent));
        modEventBus.addListener(this::clientSetup);
        modEventBus.addListener(this::registerRenderers);
        modEventBus.addListener(com.projectrebirth.client.render.MindRenderers::registerModels);
        modEventBus.addListener(this::createPossessedRenderers);
        modEventBus.addListener(this::registerKeys);
        HostileClient.init();
        modEventBus.addListener(this::registerGuiLayers);
        modEventBus.addListener(this::registerScreens);
        NeoForge.EVENT_BUS.addListener(this::onClientTick);
        NeoForge.EVENT_BUS.addListener(this::onRenderPlayer);
        NeoForge.EVENT_BUS.addListener(this::onRenderArm);
        WindowPose.register();
        NeoForge.EVENT_BUS.addListener(BodyInventoryScreen::onScreenOpening);
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> ClientFactionCache.clear());
        NeoForge.EVENT_BUS.addListener((ClientPlayerNetworkEvent.LoggingOut event) -> com.projectrebirth.client.codex.CodexScreen.setArchiveMask(0));
        PowerArmorClient.register(modEventBus);
        WeaponClient.register(modEventBus);
        // the 3D models of the respirator and the protective suits
        com.projectrebirth.client.render.GearModels.register(modEventBus);
        EnvironmentClient.register(modEventBus);
        CatastropheClient.register(modEventBus);
        ForecastClient.register();
        MonitoringClient.register();
        ScoutingClient.register(modEventBus);
        com.projectrebirth.client.multiblock.MultiblockClient.register();
        com.projectrebirth.client.garrison.TabletMarks.register();
        ItemTooltipStyle.register();
        com.projectrebirth.client.garrison.MachineWindow.register();
        com.projectrebirth.client.hud.BodyVisor.register(modEventBus);
        com.projectrebirth.client.hud.ArmorHelmet.register(modEventBus);
        BodyHud.register(modEventBus);
        com.projectrebirth.client.garrison.GarrisonHud.register(modEventBus);
        com.projectrebirth.client.garrison.TabletClient.register(modEventBus);
        JetpackClient.register();
        TransferAnimation.register();
        BodySounds.register();
        TechSoundsClient.register();
        com.projectrebirth.codex.CodexItem.opener = () -> net.minecraft.client.Minecraft.getInstance().setScreen(new com.projectrebirth.client.codex.CodexScreen());
        com.projectrebirth.codex.CodexArchive.Update.client = mask -> net.minecraft.client.Minecraft.getInstance().execute(
                () -> com.projectrebirth.client.codex.CodexScreen.setArchiveMask(mask));
    }

    private void registerScreens(RegisterMenuScreensEvent event) {
        event.register(TechMenus.STATION.get(), StationScreen::new);
        event.register(TechMenus.MAINTENANCE.get(), MaintenanceScreen::new);
        event.register(com.projectrebirth.garrison.GarrisonRegistry.MACHINE_MOUNTING.get(), com.projectrebirth.client.screen.MachineMountingScreen::new);
        event.register(com.projectrebirth.garrison.GarrisonRegistry.CONSOLE_MENU.get(), com.projectrebirth.client.garrison.ConsoleScreen::new);
        event.register(com.projectrebirth.logistics.LogisticsRegistry.STORAGE_MENU.get(), com.projectrebirth.client.logistics.StorageScreen::new);
        event.register(com.projectrebirth.garrison.GarrisonRegistry.ANDROID_GEAR.get(), com.projectrebirth.client.screen.AndroidGearScreen::new);
        event.register(com.projectrebirth.garrison.GarrisonRegistry.TURRET_MOUNT_MENU.get(), com.projectrebirth.client.garrison.TurretMountScreen::new);
        event.register(com.projectrebirth.garrison.GarrisonRegistry.SERVICE_POST_MENU.get(), com.projectrebirth.client.garrison.ServicePostScreen::new);
        event.register(TechMenus.GENERATOR.get(), GeneratorScreen::new);
        event.register(com.projectrebirth.wanderers.WandererRegistry.TRADE_MENU.get(), com.projectrebirth.client.screen.WandererTradeScreen::new);
        event.register(TechMenus.ENERGY_PANEL.get(), com.projectrebirth.client.screen.EnergyPanelScreen::new);
        event.register(com.projectrebirth.shelter.ShelterRegistry.AIR_FILTRATION_MENU.get(), com.projectrebirth.client.screen.AirFiltrationScreen::new);
        event.register(com.projectrebirth.water.WaterRegistry.WATER_PURIFIER_MENU.get(), com.projectrebirth.client.screen.WaterPurifierScreen::new);
        event.register(com.projectrebirth.weather.WeatherRegistry.WEATHER_STATION_MENU.get(), com.projectrebirth.client.screen.WeatherStationScreen::new);
        event.register(com.projectrebirth.monitoring.MonitoringRegistry.MONITORING_STATION_MENU.get(), com.projectrebirth.client.screen.MonitoringStationScreen::new);
        event.register(com.projectrebirth.multiblock.MultiblockRegistry.CONTROLLER_MENU.get(), com.projectrebirth.client.screen.MultiblockScreen::new);
        event.register(com.projectrebirth.shelter.ShelterRegistry.SHELTER_PANEL_MENU.get(), com.projectrebirth.client.screen.ShelterPanelScreen::new);
        event.register(TechMenus.BODY_MODIFICATION.get(), BodyModificationScreen::new);
        event.register(TechMenus.ARMOR_MOUNTING.get(), ArmorMountingScreen::new);
        event.register(TechMenus.WEAPON_MODDING.get(), com.projectrebirth.client.screen.WeaponModdingScreen::new);
    }

    private void clientSetup(FMLClientSetupEvent event) {
        ProjectRebirth.LOGGER.info("Project: Rebirth client setup complete");
    }

    private void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        // 1.9.0, block E: the wanderers
        event.registerEntityRenderer(com.projectrebirth.wanderers.WandererRegistry.ARMORED.get(), c -> new com.projectrebirth.client.render.WandererRenderer.Geo(c, 0.8f));
        event.registerEntityRenderer(com.projectrebirth.wanderers.WandererRegistry.ANDROID.get(), c -> new com.projectrebirth.client.render.WandererRenderer.Geo(c, 0.4f));
        event.registerEntityRenderer(com.projectrebirth.wanderers.WandererRegistry.ROBOT.get(), c -> new com.projectrebirth.client.render.WandererRenderer.Geo(c, 0.6f));
        event.registerEntityRenderer(com.projectrebirth.wanderers.WandererRegistry.SURVIVOR.get(), com.projectrebirth.client.render.WandererRenderer.Survivor::new);
        // 1.10.0: grenades, rockets and energy balls of the weapons look like their rounds
        event.registerEntityRenderer(com.projectrebirth.weapons.WeaponRegistry.PROJECTILE.get(), com.projectrebirth.client.render.WeaponProjectileRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.weapons.WeaponRegistry.SHIELD_WALL.get(), com.projectrebirth.client.render.ShieldWallRenderer::new);
        // 1.9.0, block D: the new mutants; the hunter is drawn almost clear when hidden
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.CRAWLER.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "crawler", 0.6f, false));
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.SCREAMER.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "screamer", 0.45f, false));
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.RAT.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "rat", 0.2f, false));
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.HUNTER.get(), com.projectrebirth.client.render.HunterRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.DROWNER.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "drowner", 0.5f, false));
        // 1.9.0, block C: the mutated animals, GeckoLib models of blockbench/tools/build_models.js like the other mutants
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.MUTATED_COW.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "mutated_cow", 0.7f, false));
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.MUTATED_PIG.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "mutated_pig", 0.6f, false));
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.MUTATED_CHICKEN.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "mutated_chicken", 0.3f, false));
        for (BodyClass bodyClass : BodyClass.values()) {
            event.registerEntityRenderer(BodyEntities.type(bodyClass), context -> new ArtificialBodyRenderer(context, bodyClass));
            event.registerEntityRenderer(com.projectrebirth.garrison.Androids.type(bodyClass),
                    context -> new com.projectrebirth.client.render.AndroidRenderer(context, bodyClass));
        }
        event.registerEntityRenderer(BodyEntities.HUMAN_SHELL.get(), HumanShellRenderer::new);
        // the stand-in machine of the automated tests has no look of its own
        event.registerEntityRenderer(com.projectrebirth.garrison.GarrisonRegistry.TEST_MACHINE.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.GUARD_TURRET.get(), com.projectrebirth.client.render.GuardTurretRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.garrison.GarrisonRegistry.MACHINE_GUN_TURRET.get(), com.projectrebirth.client.render.DefenceTurretRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.garrison.GarrisonRegistry.ROCKET_TURRET.get(), com.projectrebirth.client.render.DefenceTurretRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.garrison.GarrisonRegistry.GUARD_MECH.get(), com.projectrebirth.client.render.GuardMechRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.garrison.GarrisonRegistry.SMALL_ROBOT.get(),
                context -> new com.projectrebirth.client.render.GuardMechRenderer(context, "small_robot", 0.6f));
        event.registerEntityRenderer(com.projectrebirth.garrison.GarrisonRegistry.TURRET_CRATE.get(), com.projectrebirth.client.render.TurretCrateRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.PATROL_ROBOT.get(), com.projectrebirth.client.render.WalkingGunnerRenderer::robot);
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.MECH.get(), com.projectrebirth.client.render.WalkingGunnerRenderer::mech);
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.MECH_ROCKET.get(), com.projectrebirth.client.render.MechRocketRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.machinemind.MindRegistry.CALAMITY_ORB.get(), com.projectrebirth.client.render.CalamityOrbRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.MUTATED_HOUND.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "mutated_hound", 0.4f, false));
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.GLOWING_GHOUL.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "glowing_ghoul", 0.45f, true));
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.REMAINS.get(), com.projectrebirth.client.render.RemainsRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.TOXIC_SPIT.get(), net.minecraft.client.renderer.entity.NoopRenderer::new);
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.BRUTE.get(), c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "brute", 0.9f, false));
        event.registerEntityRenderer(com.projectrebirth.hostile.HostileRegistry.BEHEMOTH.get(),
                c -> new com.projectrebirth.client.render.MutantRenderer<>(c, "behemoth", 2.0f, false, com.projectrebirth.hostile.BehemothEntity.MODEL_SCALE));
        // 1.7.0, block B: the machine under assembly and the manipulators
        event.registerBlockEntityRenderer(com.projectrebirth.machinemind.MindRegistry.MODULE_ENTITY.get(), c -> new com.projectrebirth.client.render.MindRenderers.Module<>(c));
        event.registerBlockEntityRenderer(com.projectrebirth.machinemind.MindRegistry.COMPUTER_ENTITY.get(), c -> new com.projectrebirth.client.render.MindRenderers.Module<>(c));
        com.projectrebirth.machinemind.MindRegistry.RANGED.forEach(robot -> event.registerEntityRenderer(robot.entity().get(), com.projectrebirth.client.render.MindRenderers.Robot::new));
        event.registerEntityRenderer(com.projectrebirth.machinemind.MindRegistry.RATTLER.get(), com.projectrebirth.client.render.MindRenderers.Robot::new);
        event.registerEntityRenderer(com.projectrebirth.machinemind.MindRegistry.SIEGE_CRAB.get(), com.projectrebirth.client.render.MindRenderers.Robot::new);
        event.registerEntityRenderer(com.projectrebirth.machinemind.MindRegistry.CALAMITY.get(), c -> {
            var renderer = new com.projectrebirth.client.render.MindRenderers.Robot<com.projectrebirth.machinemind.MindCalamityEntity>(c);
            renderer.withScale(com.projectrebirth.machinemind.MindCalamityEntity.MODEL_SCALE);
            return renderer;
        });
        event.registerEntityRenderer(com.projectrebirth.machinemind.MindRegistry.REAPER.get(), com.projectrebirth.client.render.MindRenderers.Robot::new);
        event.registerEntityRenderer(com.projectrebirth.machinemind.MindRegistry.DRONE.get(), com.projectrebirth.client.render.MindRenderers.Drone::new);
        event.registerBlockEntityRenderer(com.projectrebirth.logistics.LogisticsRegistry.STORAGE_ENTITY.get(),
                com.projectrebirth.client.logistics.StorageRenderer::new);
        event.registerBlockEntityRenderer(com.projectrebirth.multiblock.MultiblockRegistry.CONTROLLER_ENTITY.get(),
                com.projectrebirth.client.multiblock.MultiblockControllerRenderer::new);
        event.registerBlockEntityRenderer(com.projectrebirth.multiblock.MultiblockRegistry.MANIPULATOR_ENTITY.get(),
                com.projectrebirth.client.multiblock.ManipulatorRenderer::new);
    }

    /** Fired on every resource reload, with a fresh renderer context. */
    private void createPossessedRenderers(EntityRenderersEvent.AddLayers event) {
        for (BodyClass bodyClass : BodyClass.values()) {
            possessedRenderers.put(bodyClass, new PossessedPlayerRenderer(event.getContext(), bodyClass));
        }
        armRenderer = new BodyArmRenderer(event.getContext());
    }

    private void registerKeys(RegisterKeyMappingsEvent event) {
        event.register(RETURN_KEY);
        event.register(FACTION_KEY);
        event.register(HUD_SETTINGS_KEY);
    }

    private void registerGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, ProjectRebirth.id("body_status"), this::renderBodyStatus);
    }

    private void onClientTick(ClientTickEvent.Post event) {
        Player player = Minecraft.getInstance().player;
        updateCapsuleScreen(player);
        while (RETURN_KEY.consumeClick()) {
            if (player != null && TransferService.isInArtificialBody(player)) {
                TransferAnimation.requestTransfer(() -> PacketDistributor.sendToServer(ReturnToHumanPayload.INSTANCE));
            }
        }
        while (HUD_SETTINGS_KEY.consumeClick()) {
            if (Minecraft.getInstance().screen == null) {
                // 1.8.0: H opens the HUD editor; its "Settings" button opens the old settings
                Minecraft.getInstance().setScreen(new com.projectrebirth.client.hud.HudEditorScreen());
            }
        }
        while (FACTION_KEY.consumeClick()) {
            if (player != null && Minecraft.getInstance().screen == null) {
                Minecraft.getInstance().setScreen(new FactionScreen());
            }
        }
    }

    /** Opens or refreshes the capsule window from the server's data, and closes it once the transfer has happened. */
    private static void updateCapsuleScreen(Player player) {
        Minecraft minecraft = Minecraft.getInstance();
        CapsuleNetwork.OpenPayload data = CapsuleNetwork.received;
        if (data != null) {
            CapsuleNetwork.received = null;
            // The server answers with the window when the transfer failed.
            TransferAnimation.cancel();
            if (minecraft.screen instanceof CapsuleScreen screen && screen.capsule().equals(data.capsule())) {
                screen.update(data);
            } else if (minecraft.screen == null || minecraft.screen instanceof CapsuleScreen) {
                minecraft.setScreen(new CapsuleScreen(data));
            }
        }
        if (minecraft.screen instanceof CapsuleScreen && player != null && TransferService.isInArtificialBody(player)) {
            minecraft.setScreen(null);
        }
    }

    private void onRenderPlayer(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        TransferService.state(player).body().ifPresent(bodyClass -> {
            PossessedPlayerRenderer renderer = possessedRenderers.get(bodyClass);
            if (renderer != null) {
                event.setCanceled(true);
                // a pilot in a power armor is placed in it like a normal player (PowerArmorClient.shrinkCabPilot)
                boolean pushed = PowerArmorClient.pushPilotPose(player, event.getPoseStack());
                // owner's change after 1.9.0: the rifle stance turns the body (the vanilla drawing that would do it is cancelled)
                com.projectrebirth.client.render.SurvivorStance.turnBody(player);
                try {
                    renderer.render(player, player.getViewYRot(event.getPartialTick()), event.getPartialTick(),
                            event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
                } finally {
                    com.projectrebirth.client.render.SurvivorStance.restoreBody(player);
                }
                if (pushed) {
                    event.getPoseStack().popPose();
                }
            }
        });
    }

    /** First-person hand: draw the arm of the controlled body instead of the player's own arm. */
    private void onRenderArm(RenderArmEvent event) {
        if (armRenderer == null) {
            return;
        }
        TransferService.state(event.getPlayer()).body().ifPresent(bodyClass -> {
            event.setCanceled(true);
            armRenderer.render(event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight(),
                    event.getPlayer(), event.getArm(), bodyClass);
        });
    }

    /** Small line in the top-left corner: which body is controlled and how to leave it. */
    private void renderBodyStatus(GuiGraphics graphics, DeltaTracker deltaTracker) {
        Minecraft minecraft = Minecraft.getInstance();
        Player player = minecraft.player;
        if (player == null || !HudLayout.enabled() || minecraft.options.hideGui) {
            return;
        }
        TransferService.state(player).body().ifPresent(bodyClass -> {
            Component line = Component.translatable("hud.projectrebirth.body",
                    Component.translatable(bodyClass.translationKey()), RETURN_KEY.getTranslatedKeyMessage());
            HudLayout.pushPanel(graphics);
            graphics.drawString(minecraft.font, line, 0, 0, 0x7FE8FF);
            graphics.pose().popPose();
        });
    }
}
