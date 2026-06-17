package dev.vfyjxf.skyprint.api.preview;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record PreviewContext<C>(
        C target,
        PlacementRequest request,
        PlacementStep step,
        BlueprintNode node,
        Map<String, BlueprintData> options) {
    public PreviewContext {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(request, "request");
        Objects.requireNonNull(step, "step");
        options = Map.copyOf(options == null ? Map.of() : options);
        options.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Preview context option key must not be blank");
            }
            Objects.requireNonNull(value, "option value");
        });
    }

    public PreviewContext(C target, PlacementRequest request, PlacementStep step) {
        this(target, request, step, null, Map.of());
    }

    public Optional<BlueprintNode> nodeOptional() {
        return Optional.ofNullable(node);
    }
}
