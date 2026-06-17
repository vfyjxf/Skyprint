package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.core.interaction.PlacementIntent;

import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

public final class NeoForgePlacementScheduler {
    private static final Map<UUID, ScheduledRun> runs = new LinkedHashMap<>();

    private NeoForgePlacementScheduler() {
    }

    public static NeoForgePlacementSummary start(
            ServerPlayer player,
            NeoForgePlacementTarget target,
            PlacementIntent intent) {
        Objects.requireNonNull(player, "player");
        NeoForgePlacementExecutor executor = new NeoForgePlacementExecutor();
        NeoForgePlacementSummary preflight = new NeoForgePlacementPreflight().check(target, intent);
        if (!preflight.successful()) {
            return preflight;
        }
        NeoForgePlacementRun run = executor.start(target, intent);
        run.tick(player.serverLevel().getGameTime());
        if (!run.complete()) {
            runs.put(player.getUUID(), new ScheduledRun(player.getUUID(), run));
        }
        return run.summary();
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        long gameTime = server.overworld().getGameTime();
        Iterator<ScheduledRun> iterator = runs.values().iterator();
        while (iterator.hasNext()) {
            ScheduledRun scheduled = iterator.next();
            scheduled.run.tick(gameTime);
            if (scheduled.run.complete()) {
                ServerPlayer player = server.getPlayerList().getPlayer(scheduled.playerId);
                if (player != null) {
                    NeoForgePlacementSummary summary = scheduled.run.summary();
                    NeoForgePlacementMessages.send(player, summary, "Blueprint built: ", "Blueprint blocked: ");
                }
                iterator.remove();
            }
        }
    }

    @SubscribeEvent
    public static void onServerStopping(ServerStoppingEvent event) {
        runs.clear();
    }

    private record ScheduledRun(
            UUID playerId,
            NeoForgePlacementRun run) {
    }
}
