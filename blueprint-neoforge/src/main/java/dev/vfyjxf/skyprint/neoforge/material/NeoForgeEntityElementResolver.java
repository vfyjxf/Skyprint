package dev.vfyjxf.skyprint.neoforge.material;

import dev.vfyjxf.skyprint.api.material.MaterialResolver;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;

import java.util.List;

public final class NeoForgeEntityElementResolver implements MaterialResolver {
    @Override
    public ResourceKey nodeType() {
        return NeoForgeEntityBlueprint.nodeTypeKey;
    }

    @Override
    public boolean supports(PlacementRequest request, PlacementStep step) {
        return step.nodeType().equals(nodeType())
                && (step.type() == PlacementStepType.placeNode || step.type() == PlacementStepType.configureNode);
    }

    @Override
    public List<MaterialRequirement> resolve(PlacementRequest request, PlacementStep step) {
        return List.of();
    }
}
