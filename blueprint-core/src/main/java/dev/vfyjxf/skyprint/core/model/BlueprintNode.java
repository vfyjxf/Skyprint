package dev.vfyjxf.skyprint.core.model;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.List;
import java.util.Objects;
import java.util.Set;

public record BlueprintNode(
        String id,
        ResourceKey nodeType,
        Vec3i position,
        Transform localTransform,
        BlueprintData config,
        Set<String> tags,
        PlacementStrategy placementStrategy,
        List<String> dependsOn) {
    public BlueprintNode {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Node id must not be blank");
        }
        Objects.requireNonNull(nodeType, "nodeType");
        Objects.requireNonNull(position, "position");
        localTransform = localTransform == null ? Transform.identity : localTransform;
        config = config == null ? BlueprintData.emptyObject() : config;
        tags = Set.copyOf(tags == null ? Set.of() : tags);
        placementStrategy = placementStrategy == null ? PlacementStrategy.requireEmpty : placementStrategy;
        dependsOn = List.copyOf(dependsOn == null ? List.of() : dependsOn);
    }
}
