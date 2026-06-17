package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

public interface NeoForgeConstructionExecutor {
    ValidationReport validateConstruction(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConstructionRequest request);

    NeoForgeConstructionResult build(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConstructionRequest request);

    ValidationReport validateConfiguration(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConfigurationRequest request);

    NeoForgeConstructionResult configure(
            PlacementContext<NeoForgePlacementTarget> context,
            NeoForgeConfigurationRequest request);
}
