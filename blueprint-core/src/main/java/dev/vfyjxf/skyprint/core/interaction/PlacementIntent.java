package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.Map;
import java.util.Objects;

public record PlacementIntent(
        BlueprintDocument document,
        Vec3i anchor,
        Transform transform,
        ClipboardMode sourceMode,
        Map<Integer, Integer> layerOffsets) {
    public PlacementIntent {
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(anchor, "anchor");
        Objects.requireNonNull(transform, "transform");
        Objects.requireNonNull(sourceMode, "sourceMode");
        layerOffsets = Map.copyOf(layerOffsets == null ? Map.of() : layerOffsets);
    }

    public PlacementIntent(BlueprintDocument document, Vec3i anchor, Transform transform, ClipboardMode sourceMode) {
        this(document, anchor, transform, sourceMode, Map.of());
    }

    public int layerOffsetFor(int sourceLayer) {
        return layerOffsets.getOrDefault(sourceLayer, 0);
    }
}
