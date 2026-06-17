package dev.vfyjxf.skyprint.api.placement;

import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;

import java.util.Objects;

public record PlacementContext<C>(C target, PlacementRequest request, PlacementPlan plan) {
    public PlacementContext {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(plan, "plan");
    }
}
