package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.execution.PlacementSession;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.graph.GraphResolver;
import dev.vfyjxf.skyprint.core.interaction.PlacementIntent;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.placement.PlacementPlanner;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;

import java.util.List;
import java.util.Objects;

public final class NeoForgePlacementExecutor {
    public NeoForgePlacementSummary execute(NeoForgePlacementTarget target, PlacementIntent intent) {
        NeoForgePlacementRun run = start(target, intent);
        while (!run.complete()) {
            run.tick(Long.MAX_VALUE);
        }
        return run.summary();
    }

    public NeoForgePlacementRun start(NeoForgePlacementTarget target, PlacementIntent intent) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(intent, "intent");

        PlacementRequest request = new PlacementRequest(
                intent.document(),
                "root",
                intent.anchor(),
                intent.transform(),
                target.executionMode(),
                intent.layerOffsets());
        PlacementPlan plan = new PlacementPlanner().plan(request);
        List<BlueprintNode> nodes = new GraphResolver().resolve(intent.document(), "root").nodes();
        PlacementContext<NeoForgePlacementTarget> context = new PlacementContext<>(target, request, plan);
        PlacementSession<NeoForgePlacementTarget> session = PlacementSession.start(
                context,
                List.of(
                        new NeoForgeBlockPlacementAdapter(nodes),
                        new NeoForgeBlockConfigurationAdapter(nodes),
                        new NeoForgeEntityPlacementAdapter()));
        return new NeoForgePlacementRun(session);
    }
}
