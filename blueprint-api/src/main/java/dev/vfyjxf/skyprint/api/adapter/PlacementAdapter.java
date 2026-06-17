package dev.vfyjxf.skyprint.api.adapter;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.api.placement.PlacementResult;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

public interface PlacementAdapter<C> {
    ResourceKey nodeType();

    boolean supports(PlacementStep step);

    ValidationReport dryRun(PlacementContext<C> context, PlacementStep step);

    PlacementResult apply(PlacementContext<C> context, PlacementStep step);

    ValidationReport verify(PlacementContext<C> context, PlacementStep step);
}
