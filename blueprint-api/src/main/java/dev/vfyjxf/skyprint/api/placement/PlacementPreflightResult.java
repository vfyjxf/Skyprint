package dev.vfyjxf.skyprint.api.placement;

import dev.vfyjxf.skyprint.api.material.MaterialPlan;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.Objects;

public record PlacementPreflightResult<C>(
        PlacementContext<C> context,
        MaterialPlan materialPlan,
        ValidationReport diagnostics) {
    public PlacementPreflightResult {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(materialPlan, "materialPlan");
        Objects.requireNonNull(diagnostics, "diagnostics");
    }

    public boolean ready() {
        return !diagnostics.hasErrors();
    }
}
