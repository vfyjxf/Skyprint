package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.ElementRequirement;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;

import java.util.List;

public interface MaterialResolver extends ElementResolver {
    ResourceKey nodeType();

    boolean supports(PlacementRequest request, PlacementStep step);

    List<MaterialRequirement> resolve(PlacementRequest request, PlacementStep step);

    @Override
    default List<ElementRequirement> resolveElements(PlacementRequest request, PlacementStep step) {
        return resolve(request, step).stream()
                .map(MaterialRequirement::elementRequirement)
                .toList();
    }
}
