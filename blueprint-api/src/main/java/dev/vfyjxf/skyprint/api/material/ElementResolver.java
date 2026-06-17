package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.ElementRequirement;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;

import java.util.List;

public interface ElementResolver {
    ResourceKey nodeType();

    boolean supports(PlacementRequest request, PlacementStep step);

    List<ElementRequirement> resolveElements(PlacementRequest request, PlacementStep step);
}
