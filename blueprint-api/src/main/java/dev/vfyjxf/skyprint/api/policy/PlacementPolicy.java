package dev.vfyjxf.skyprint.api.policy;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

public interface PlacementPolicy<C> {
    ValidationReport check(PlacementContext<C> context);
}
