package dev.vfyjxf.skyprint.api.node;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;

import java.util.Objects;
import java.util.Set;

public record BlueprintNodeType(
        ResourceKey id,
        String displayName,
        Set<BlueprintNodeCapability> capabilities,
        Set<PlacementStepType> supportedStepTypes) {
    public BlueprintNodeType {
        Objects.requireNonNull(id, "id");
        displayName = displayName == null || displayName.isBlank() ? id.toString() : displayName;
        capabilities = Set.copyOf(capabilities == null ? Set.of() : capabilities);
        capabilities.forEach(capability -> Objects.requireNonNull(capability, "capability"));
        supportedStepTypes = Set.copyOf(supportedStepTypes == null ? Set.of() : supportedStepTypes);
        supportedStepTypes.forEach(stepType -> Objects.requireNonNull(stepType, "stepType"));
    }

    public boolean supports(BlueprintNodeCapability capability) {
        return capabilities.contains(Objects.requireNonNull(capability, "capability"));
    }

    public boolean supports(PlacementStepType stepType) {
        return supportedStepTypes.contains(Objects.requireNonNull(stepType, "stepType"));
    }
}
