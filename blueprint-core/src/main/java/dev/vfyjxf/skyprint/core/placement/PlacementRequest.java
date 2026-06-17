package dev.vfyjxf.skyprint.core.placement;

import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.Map;
import java.util.Objects;

public record PlacementRequest(
        BlueprintDocument document,
        String rootModuleId,
        Vec3i anchor,
        Transform transform,
        PlacementExecutionMode mode,
        Map<Integer, Integer> layerOffsets) {
    public PlacementRequest {
        Objects.requireNonNull(document, "document");
        if (rootModuleId == null || rootModuleId.isBlank()) {
            throw new IllegalArgumentException("Placement root module id must not be blank");
        }
        Objects.requireNonNull(anchor, "anchor");
        transform = transform == null ? Transform.identity : transform;
        mode = mode == null ? PlacementExecutionMode.preview : mode;
        layerOffsets = Map.copyOf(layerOffsets == null ? Map.of() : layerOffsets);
    }

    public PlacementRequest(
            BlueprintDocument document,
            String rootModuleId,
            Vec3i anchor,
            Transform transform,
            PlacementExecutionMode mode) {
        this(document, rootModuleId, anchor, transform, mode, Map.of());
    }

    public int layerOffsetFor(int sourceLayer) {
        return layerOffsets.getOrDefault(sourceLayer, 0);
    }
}
