package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Map;
import java.util.Objects;

public record SelectionSummary(
        SelectionBox box,
        Vec3i dimensions,
        long volume,
        int nodeCount,
        Map<ResourceKey, Integer> nodeTypeCounts) {
    public SelectionSummary(SelectionBox box, int nodeCount, Map<ResourceKey, Integer> nodeTypeCounts) {
        this(box, box.size(), box.volume(), nodeCount, nodeTypeCounts);
    }

    public SelectionSummary {
        Objects.requireNonNull(box, "box");
        Objects.requireNonNull(dimensions, "dimensions");
        dimensions = box.size();
        volume = box.volume();
        if (nodeCount < 0) {
            throw new IllegalArgumentException("Selection node count must not be negative");
        }
        nodeTypeCounts = Map.copyOf(nodeTypeCounts == null ? Map.of() : nodeTypeCounts);
        nodeTypeCounts.forEach((type, count) -> {
            Objects.requireNonNull(type, "node type");
            Objects.requireNonNull(count, "node type count");
            if (count < 0) {
                throw new IllegalArgumentException("Selection node type count must not be negative");
            }
        });
    }
}
