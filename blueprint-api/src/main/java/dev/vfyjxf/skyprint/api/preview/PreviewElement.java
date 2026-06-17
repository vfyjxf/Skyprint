package dev.vfyjxf.skyprint.api.preview;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Map;
import java.util.Objects;

public record PreviewElement(
        String id,
        PreviewLayer layer,
        ResourceKey renderType,
        Vec3i position,
        Transform transform,
        int colorArgb,
        boolean translucent,
        String sourceStepId,
        String candidateKey,
        Map<String, BlueprintData> metadata) {
    public PreviewElement {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Preview element id must not be blank");
        }
        Objects.requireNonNull(layer, "layer");
        Objects.requireNonNull(renderType, "renderType");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(transform, "transform");
        sourceStepId = sourceStepId == null || sourceStepId.isBlank() ? id : sourceStepId;
        candidateKey = candidateKey == null || candidateKey.isBlank() ? id : candidateKey;
        metadata = Map.copyOf(metadata == null ? Map.of() : metadata);
        metadata.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Preview element metadata key must not be blank");
            }
            Objects.requireNonNull(value, "metadata value");
        });
    }

    public PreviewElement(
            String id,
            PreviewLayer layer,
            ResourceKey renderType,
            Vec3i position,
            Transform transform,
            int colorArgb,
            boolean translucent,
            Map<String, BlueprintData> metadata) {
        this(id, layer, renderType, position, transform, colorArgb, translucent, id, id, metadata);
    }
}
