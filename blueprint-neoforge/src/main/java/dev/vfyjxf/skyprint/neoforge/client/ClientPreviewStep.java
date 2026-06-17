package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.api.preview.PreviewElement;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;

import java.util.List;
import java.util.Objects;

public record ClientPreviewStep(
        PlacementStep step,
        int sourceLayer,
        boolean activeLayer,
        boolean blocked,
        List<PreviewElement> elements) {
    public ClientPreviewStep {
        Objects.requireNonNull(step, "step");
        elements = List.copyOf(elements == null ? List.of() : elements);
    }

    public ClientPreviewStep(
            PlacementStep step,
            int sourceLayer,
            boolean activeLayer,
            boolean blocked) {
        this(step, sourceLayer, activeLayer, blocked, List.of());
    }
}
