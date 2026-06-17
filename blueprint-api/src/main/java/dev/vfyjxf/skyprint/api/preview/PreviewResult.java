package dev.vfyjxf.skyprint.api.preview;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record PreviewResult(
        boolean visible,
        List<PreviewElement> elements,
        ValidationReport report,
        Map<String, BlueprintData> metadata) {
    public PreviewResult {
        elements = List.copyOf(Objects.requireNonNull(elements, "elements"));
        Objects.requireNonNull(report, "report");
        metadata = Map.copyOf(metadata == null ? Map.of() : metadata);
        metadata.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Preview result metadata key must not be blank");
            }
            Objects.requireNonNull(value, "metadata value");
        });
    }

    public static PreviewResult visible(
            List<PreviewElement> elements,
            ValidationReport report,
            Map<String, BlueprintData> metadata) {
        return new PreviewResult(true, elements, report, metadata);
    }

    public static PreviewResult hidden(ValidationReport report) {
        return new PreviewResult(false, List.of(), report, Map.of());
    }
}
