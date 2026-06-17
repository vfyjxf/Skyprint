package dev.vfyjxf.skyprint.core.placement;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;

import java.util.List;
import java.util.Objects;

public record PlacementStep(
        String id,
        PlacementStepType type,
        PlacementPhase phase,
        String nodeId,
        ResourceKey nodeType,
        Vec3i position,
        Transform transform,
        PlacementStrategy strategy,
        int sourceLayer,
        int round,
        int minDelayTicks,
        List<String> dependsOn) {
    public PlacementStep {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Placement step id must not be blank");
        }
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(phase, "phase");
        if (nodeId == null || nodeId.isBlank()) {
            throw new IllegalArgumentException("Placement step node id must not be blank");
        }
        Objects.requireNonNull(nodeType, "nodeType");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(transform, "transform");
        Objects.requireNonNull(strategy, "strategy");
        if (round < 0) {
            throw new IllegalArgumentException("Placement step round must not be negative");
        }
        if (minDelayTicks < 0) {
            throw new IllegalArgumentException("Placement step delay must not be negative");
        }
        dependsOn = List.copyOf(dependsOn == null ? List.of() : dependsOn);
        dependsOn.forEach(dependency -> {
            if (dependency == null || dependency.isBlank()) {
                throw new IllegalArgumentException("Placement step dependency id must not be blank");
            }
        });
    }

    public PlacementStep(
            String id,
            PlacementStepType type,
            PlacementPhase phase,
            String nodeId,
            ResourceKey nodeType,
            Vec3i position,
            Transform transform,
            PlacementStrategy strategy,
            List<String> dependsOn) {
        this(id, type, phase, nodeId, nodeType, position, transform, strategy, 0, 0, 0, dependsOn);
    }

    public PlacementStep(
            String id,
            PlacementStepType type,
            PlacementPhase phase,
            String nodeId,
            ResourceKey nodeType,
            Vec3i position,
            Transform transform,
            PlacementStrategy strategy,
            int sourceLayer,
            List<String> dependsOn) {
        this(id, type, phase, nodeId, nodeType, position, transform, strategy, sourceLayer, 0, 0, dependsOn);
    }
}
