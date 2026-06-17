package dev.vfyjxf.skyprint.api.capture;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.SelectionBox;

import java.util.Map;
import java.util.Objects;

public record CaptureContext<C>(
        C target,
        SelectionBox selection,
        ClipboardMode mode,
        Map<String, BlueprintData> options) {
    public CaptureContext {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(selection, "selection");
        Objects.requireNonNull(mode, "mode");
        options = Map.copyOf(options == null ? Map.of() : options);
        options.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Capture option key must not be blank");
            }
            Objects.requireNonNull(value, "option value");
        });
    }
}
