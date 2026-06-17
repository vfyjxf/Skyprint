package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.material.ElementRequirement;
import dev.vfyjxf.skyprint.core.material.MaterialReport;

import java.util.List;

public interface ElementSource<C> {
    ElementAvailability elementAvailability(PlacementContext<C> context, MaterialReport requirements);

    MaterialReservation reserveElements(PlacementContext<C> context, List<ElementRequirement> requirements);
}
