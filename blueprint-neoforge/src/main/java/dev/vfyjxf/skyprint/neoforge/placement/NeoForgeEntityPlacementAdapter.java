package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.adapter.PlacementAdapter;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.api.placement.PlacementResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;

import java.util.Map;

public final class NeoForgeEntityPlacementAdapter implements PlacementAdapter<NeoForgePlacementTarget> {
    @Override
    public ResourceKey nodeType() {
        return NeoForgeEntityBlueprint.nodeTypeKey;
    }

    @Override
    public boolean supports(PlacementStep step) {
        return step.nodeType().equals(nodeType());
    }

    @Override
    public ValidationReport dryRun(PlacementContext<NeoForgePlacementTarget> context, PlacementStep step) {
        return ValidationReport.empty();
    }

    @Override
    public PlacementResult apply(PlacementContext<NeoForgePlacementTarget> context, PlacementStep step) {
        if (step.type() == PlacementStepType.verifyNode) {
            return PlacementResult.skipped(ValidationReport.empty());
        }
        return new PlacementResult(
                false,
                ValidationReport.empty(),
                Map.of(
                        "entityPlacement",
                        BlueprintData.string("skipped_reserved_api"),
                        "nodeType",
                        BlueprintData.string(nodeType().toString())));
    }

    @Override
    public ValidationReport verify(PlacementContext<NeoForgePlacementTarget> context, PlacementStep step) {
        return ValidationReport.empty();
    }
}
