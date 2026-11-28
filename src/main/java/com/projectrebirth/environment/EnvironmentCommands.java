package com.projectrebirth.environment;

import java.util.List;
import java.util.Locale;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.FloatArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.projectrebirth.ProjectRebirth;
import com.projectrebirth.config.RebirthConfig;

import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** Operator commands: /rebirth environment status [player], event &lt;type&gt; [intensity], warn &lt;type&gt; [intensity], clear, body &lt;player&gt; &lt;dose&gt; &lt;toxin&gt;. They act on the dimension of whoever calls them. */
@EventBusSubscriber(modid = ProjectRebirth.MOD_ID)
public final class EnvironmentCommands {
    private static final float MIN_INTENSITY = 0.1f;
    private static final float MAX_INTENSITY = 10.0f;

    private EnvironmentCommands() {
    }

    @SubscribeEvent
    static void onRegisterCommands(RegisterCommandsEvent event) {
        register(event.getDispatcher());
    }

    private static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("rebirth")
                .requires(source -> source.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .then(Commands.literal("environment")
                        .then(Commands.literal("status")
                                .executes(ctx -> status(ctx, ctx.getSource().getPlayerOrException()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> status(ctx, EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("event")
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .suggests(LocalEvents.suggestions())
                                        .executes(ctx -> startEvent(ctx, StringArgumentType.getString(ctx, "type"), -1.0f))
                                        .then(Commands.argument("intensity", FloatArgumentType.floatArg(MIN_INTENSITY, MAX_INTENSITY))
                                                .executes(ctx -> startEvent(ctx, StringArgumentType.getString(ctx, "type"),
                                                        FloatArgumentType.getFloat(ctx, "intensity"))))))
                        .then(Commands.literal("warn")
                                .then(Commands.argument("type", StringArgumentType.word())
                                        .suggests(LocalEvents.suggestions())
                                        .executes(ctx -> warnEvent(ctx, StringArgumentType.getString(ctx, "type"), -1.0f))
                                        .then(Commands.argument("intensity", FloatArgumentType.floatArg(MIN_INTENSITY, MAX_INTENSITY))
                                                .executes(ctx -> warnEvent(ctx, StringArgumentType.getString(ctx, "type"),
                                                        FloatArgumentType.getFloat(ctx, "intensity"))))))
                        .then(Commands.literal("clear").executes(EnvironmentCommands::clear))
                        .then(Commands.literal("next")
                                .then(Commands.argument("seconds", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1))
                                        .executes(ctx -> next(ctx, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "seconds")))))
                        .then(Commands.literal("room")
                                .then(Commands.argument("unit", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                        .executes(EnvironmentCommands::room)))
                        .then(Commands.literal("body")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("dose", FloatArgumentType.floatArg(0.0f))
                                                .then(Commands.argument("toxin", FloatArgumentType.floatArg(0.0f))
                                                        .executes(EnvironmentCommands::setBody)))))
                        .then(Commands.literal("zone")
                                .then(Commands.literal("list").executes(EnvironmentCommands::zoneList))
                                .then(Commands.literal("add")
                                        .then(Commands.argument("type", StringArgumentType.word())
                                                .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(List.of("radiation", "toxic"), builder))
                                                .then(Commands.argument("strength", FloatArgumentType.floatArg(0.1f, 1000.0f))
                                                        .then(Commands.argument("radius", IntegerArgumentType.integer(0, 8))
                                                                .executes(ctx -> zoneAdd(ctx, ctx.getSource().getPlayerOrException().blockPosition()))
                                                                .then(Commands.argument("pos", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                                        .executes(ctx -> zoneAdd(ctx, net.minecraft.commands.arguments.coordinates.BlockPosArgument.getBlockPos(ctx, "pos"))))))))
                                .then(Commands.literal("clear")
                                        .executes(ctx -> zoneClear(ctx, -1))
                                        .then(Commands.argument("radius", IntegerArgumentType.integer(0, 64))
                                                .executes(ctx -> zoneClear(ctx, IntegerArgumentType.getInteger(ctx, "radius"))))))
                        .then(Commands.literal("thermal")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("stress", FloatArgumentType.floatArg(-100.0f, 100.0f))
                                                .executes(EnvironmentCommands::setThermal))))
                        // 1.9.0: the stage of the Wasteland
                        .then(Commands.literal("stage")
                                .executes(EnvironmentCommands::stage)
                                .then(Commands.literal("set")
                                        .then(Commands.argument("stage", IntegerArgumentType.integer(1, Wasteland.MAX_STAGE))
                                                .executes(ctx -> setStage(ctx, IntegerArgumentType.getInteger(ctx, "stage")))))))
                // 1.9.0: the game rules of the mod in this world
                .then(Commands.literal("world").executes(EnvironmentCommands::world)));
    }

    private static int stage(CommandContext<CommandSourceStack> ctx) {
        net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
        int stage = Wasteland.stage(server);
        long next = Wasteland.daysToNextStage(server);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.wasteland.stage", Wasteland.roman(stage), Wasteland.stageName(stage),
                Wasteland.day(server)), false);
        ctx.getSource().sendSuccess(() -> next < 0 ? Component.translatable("message.projectrebirth.wasteland.stage_last")
                : Component.translatable("message.projectrebirth.wasteland.stage_next", Wasteland.roman(stage + 1), next), false);
        if (!com.projectrebirth.core.RebirthGameRules.on(server, com.projectrebirth.core.RebirthGameRules.WASTELAND_ESCALATION)) {
            ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.wasteland.no_escalation"), false);
        }
        return stage;
    }

    private static int setStage(CommandContext<CommandSourceStack> ctx, int stage) {
        net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
        Wasteland.setStage(server, stage);
        int now = Wasteland.stage(server);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.wasteland.stage_set", Wasteland.roman(stage), Wasteland.roman(now)), true);
        return now;
    }

    private static int world(CommandContext<CommandSourceStack> ctx) {
        net.minecraft.server.MinecraftServer server = ctx.getSource().getServer();
        net.minecraft.world.level.GameRules rules = server.getGameRules();
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.world.header",
                Component.translatable("message.projectrebirth.world.preset." + com.projectrebirth.config.WastelandConfig.PRESET.get().name().toLowerCase(Locale.ROOT))), false);
        for (net.minecraft.world.level.GameRules.Key<?> key : com.projectrebirth.core.RebirthGameRules.ALL) {
            String value = rules.getRule(key).serialize();
            ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.world.rule", key.getId(),
                    Component.translatable(key.getDescriptionId()), value), false);
        }
        return com.projectrebirth.core.RebirthGameRules.ALL.size();
    }

    /** How far (in chunks) around the caller the list looks. */
    private static final int LIST_RADIUS = 8;
    private static final int LIST_MAX_LINES = 12;

    /** The contaminated chunks around the caller, now, the strongest first. */
    private static int zoneList(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos here = ctx.getSource().getPlayerOrException().blockPosition();
        ContaminationMap map = ContaminationMap.get(level);
        List<ContaminationMap.Spot> spots = map.near(here, LIST_RADIUS, level.getGameTime());
        if (spots.isEmpty()) {
            ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.zone.list_empty", LIST_RADIUS, map.size()), false);
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.zone.list_header", spots.size(), LIST_RADIUS, map.size()), false);
        for (ContaminationMap.Spot spot : spots.subList(0, Math.min(LIST_MAX_LINES, spots.size()))) {
            ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.zone.list_entry", spot.chunkX() * 16 + 8, spot.chunkZ() * 16 + 8,
                    number(spot.radiation()), number(spot.toxin())), false);
        }
        return spots.size();
    }

    private static int zoneAdd(CommandContext<CommandSourceStack> ctx, BlockPos pos) {
        String type = StringArgumentType.getString(ctx, "type");
        boolean radiation = "radiation".equals(type);
        if (!radiation && !"toxic".equals(type)) {
            ctx.getSource().sendFailure(Component.translatable("message.projectrebirth.zone.unknown_type", type));
            return 0;
        }
        if (!ContaminationZones.enabled()) {
            ctx.getSource().sendFailure(Component.translatable("message.projectrebirth.zone.disabled"));
            return 0;
        }
        ServerLevel level = ctx.getSource().getLevel();
        float strength = FloatArgumentType.getFloat(ctx, "strength");
        int radius = IntegerArgumentType.getInteger(ctx, "radius");
        ContaminationMap.get(level).addSpot(pos, radius, radiation ? strength : 0.0f, radiation ? 0.0f : strength, level.getGameTime());
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.zone.added",
                Component.translatable("environment.projectrebirth.zone." + type), number(strength), radius, pos.getX(), pos.getZ()), true);
        return 1;
    }

    /** Forgets all the contamination of the dimension, or (with a radius in chunks) that around the caller. */
    private static int zoneClear(CommandContext<CommandSourceStack> ctx, int radius) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ContaminationMap map = ContaminationMap.get(ctx.getSource().getLevel());
        int removed = radius < 0 ? map.clearAll() : map.clearAround(ctx.getSource().getPlayerOrException().blockPosition(), radius);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.zone.cleared", removed), true);
        return removed;
    }

    /** Sets the heat (above 0) or cold (below 0) stress of a person (1.5.0), for tests and administration. */
    private static int setThermal(com.mojang.brigadier.context.CommandContext<net.minecraft.commands.CommandSourceStack> ctx)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        net.minecraft.server.level.ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        float stress = FloatArgumentType.getFloat(ctx, "stress");
        Temperature.setStress(player, stress);
        ctx.getSource().sendSuccess(() -> net.minecraft.network.chat.Component.translatable("message.projectrebirth.command.thermal",
                player.getDisplayName(), number(stress)), true);
        return 1;
    }

    private static String number(float value) {
        return String.format(Locale.ROOT, "%.2f", value);
    }

    private static Component eventName(String event) {
        return Component.translatable("environment.projectrebirth.event." + event);
    }

    private static int status(CommandContext<CommandSourceStack> ctx, ServerPlayer player) {
        CommandSourceStack source = ctx.getSource();
        if (!Environment.isEnabled()) {
            source.sendSuccess(() -> Component.translatable("message.projectrebirth.environment.disabled"), false);
            return 1;
        }
        ServerLevel level = player.serverLevel();
        EnvironmentState state = EnvironmentState.get(level);
        BlockPos pos = BlockPos.containing(player.getEyePosition());
        String biome = level.getBiome(pos).unwrapKey().map(key -> key.location().toString()).orElse("?");
        String profile = Environment.profileFor(level.registryAccess(), level.getBiome(pos))
                .flatMap(found -> level.registryAccess().registryOrThrow(EnvironmentRegistry.PROFILES).getResourceKey(found))
                .map(key -> key.location().getPath()).orElse("-");
        Environment.Shelter shelter = Environment.shelterAt(level, pos);
        com.projectrebirth.shelter.Room room = com.projectrebirth.shelter.Shelters.sealedRoomAt(level, pos);
        // what the player gets here, with the uranium they carry (1.6.0), as the HUD shows it
        Exposure exposure = Environment.exposureAt(level, pos).plus(Hazard.RADIATION, RadiationSources.carriedBy(player));
        Component phase = Component.translatable("environment.projectrebirth.phase." + state.phase().id());
        Component event = state.event() == null ? Component.literal("-") : eventName(state.event());
        source.sendSuccess(() -> Component.translatable("message.projectrebirth.environment.status_world", level.dimension().location().toString(),
                phase, event, number(state.intensity()), state.secondsLeft()), false);
        source.sendSuccess(() -> Component.translatable("message.projectrebirth.environment.status_place", player.getDisplayName(), biome, profile,
                Component.translatable(room != null ? "environment.projectrebirth.shelter.sealed"
                        : shelter.underground() ? "environment.projectrebirth.shelter.underground"
                        : shelter.underRoof() ? "environment.projectrebirth.shelter.roof" : "environment.projectrebirth.shelter.open")), false);
        source.sendSuccess(() -> Component.translatable("message.projectrebirth.environment.status_exposure", number(exposure.get(Hazard.POLLUTION)),
                number(exposure.get(Hazard.RADIATION)), number(exposure.get(Hazard.ACID))), false);
        Biology biology = HumanBody.biology(player);
        source.sendSuccess(() -> Component.translatable("message.projectrebirth.environment.status_body", number(biology.dose()), HumanBody.doseStage(biology.dose()),
                number(biology.toxin()), HumanBody.toxinStage(biology.toxin())), false);
        source.sendSuccess(() -> Component.translatable("message.projectrebirth.environment.status_contamination",
                number(com.projectrebirth.shelter.Contamination.of(player.getVehicle() instanceof com.projectrebirth.powerarmor.PowerArmorEntity armor ? armor : player))), false);
        return 1;
    }

    /** Scans the room of an air filtration unit now and tells it, with the time the scan took. */
    private static int room(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerLevel level = ctx.getSource().getLevel();
        BlockPos unit = net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "unit");
        if (!(level.getBlockState(unit).getBlock() instanceof com.projectrebirth.shelter.AirFiltrationUnitBlock)) {
            ctx.getSource().sendFailure(Component.translatable("message.projectrebirth.shelter.no_unit"));
            return 0;
        }
        com.projectrebirth.shelter.Shelters shelters = com.projectrebirth.shelter.Shelters.of(level);
        shelters.scanNow(unit);
        ctx.getSource().sendSuccess(() -> com.projectrebirth.shelter.AirFiltrationUnitBlock.status(level, unit), false);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.shelter.scan_time", shelters.lastScanBlocks(),
                String.format(Locale.ROOT, "%.2f", shelters.lastScanNanos() / 1_000_000.0)), false);
        return 1;
    }

    /** Sets the numbers of a person, for checking the symptoms. */
    private static int setBody(CommandContext<CommandSourceStack> ctx) throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer player = EntityArgument.getPlayer(ctx, "player");
        HumanBody.setBiology(player, new Biology(FloatArgumentType.getFloat(ctx, "dose"), FloatArgumentType.getFloat(ctx, "toxin"), HumanBody.biology(player).residual()));
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.environment.body_set", player.getDisplayName()), true);
        return 1;
    }

    private static int warnEvent(CommandContext<CommandSourceStack> ctx, String event, float givenIntensity) {
        return begin(ctx, event, givenIntensity, true);
    }

    private static int startEvent(CommandContext<CommandSourceStack> ctx, String event, float givenIntensity) {
        return begin(ctx, event, givenIntensity, false);
    }

    private static int begin(CommandContext<CommandSourceStack> ctx, String event, float givenIntensity, boolean warn) {
        CommandSourceStack source = ctx.getSource();
        ServerLevel level = source.getLevel();
        if (LocalEvents.known(event)) {
            int warning = warn ? com.projectrebirth.config.WastelandConfig.EVENT_WARNING_SECONDS.get() : 0;
            if (!LocalEvents.get(level).start(level, event, BlockPos.containing(source.getPosition()), warning, givenIntensity > 0 ? givenIntensity : 1)) {
                source.sendFailure(Component.translatable("wasteland.projectrebirth.refused", eventName(event)));
                return 0;
            }
            source.sendSuccess(() -> Component.translatable("wasteland.projectrebirth.scheduled", eventName(event)), false);
            return 1;
        }
        RebirthConfig.EnvironmentEventStats stats = RebirthConfig.environmentEvent(event);
        String refusal = !Environment.isEnabled() ? "disabled" : stats == null ? "unknown_event"
                : !stats.enabled().get() ? "event_disabled"
                : !Environment.hasCatastrophes(level.registryAccess(), level.dimension()) ? "no_catastrophes" : null;
        if (refusal != null) {
            source.sendFailure(Component.translatable("message.projectrebirth.environment." + refusal, event));
            return 0;
        }
        RandomSource random = level.getRandom();
        float min = stats.minIntensity().get().floatValue();
        float max = stats.maxIntensity().get().floatValue();
        float intensity = givenIntensity > 0.0f ? givenIntensity : (min + max) / 2.0f;
        int seconds = stats.minActiveSeconds().get() + random.nextInt(Math.max(1, stats.maxActiveSeconds().get() - stats.minActiveSeconds().get() + 1));
        EnvironmentState state = EnvironmentState.get(level);
        String was = state.event();
        if (was != null && !was.equals(event) && state.phase() != EventPhase.WARNING) {
            // The one going on gives way: its rain stops.
            Catastrophes.ended(level, was);
        }
        if (warn) {
            state.startWarning(event, intensity, seconds, RebirthConfig.ENVIRONMENT_WARNING_SECONDS.get());
        } else {
            state.startActive(event, intensity, seconds);
        }
        Catastrophes.onSecond(level, state, warn ? EnvironmentState.Change.WARNING : EnvironmentState.Change.ACTIVE, event);
        source.sendSuccess(() -> Component.translatable(warn ? "message.projectrebirth.environment.warned" : "message.projectrebirth.environment.started", eventName(event), number(intensity), seconds), true);
        return 1;
    }

    /** 1.6.0: the calm ends so that the next catastrophe (chosen as usual) begins in about this many seconds, the warning included. */
    private static int next(CommandContext<CommandSourceStack> ctx, int seconds) {
        ServerLevel level = ctx.getSource().getLevel();
        EnvironmentState state = EnvironmentState.get(level);
        String was = state.event();
        int calm = Math.max(1, seconds - RebirthConfig.ENVIRONMENT_WARNING_SECONDS.get());
        state.startCalm(calm);
        Catastrophes.cleared(level, was);
        int begins = calm + RebirthConfig.ENVIRONMENT_WARNING_SECONDS.get();
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.environment.next", begins), true);
        return 1;
    }

    private static int clear(CommandContext<CommandSourceStack> ctx) {
        ServerLevel level = ctx.getSource().getLevel();
        LocalEvents.get(level).clear(level, BlockPos.containing(ctx.getSource().getPosition()));
        EnvironmentState state = EnvironmentState.get(level);
        String was = state.event();
        state.clear();
        Catastrophes.cleared(level, was);
        ctx.getSource().sendSuccess(() -> Component.translatable("message.projectrebirth.environment.cleared"), true);
        return 1;
    }
}
