package dev.vfyjxf.skyprint.api.placement;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.Map;
import java.util.Objects;

public record PlacementResult(
        boolean isApplied,
        ValidationReport report,
        Map<String, BlueprintData> metadata) {
    public PlacementResult {
        Objects.requireNonNull(report, "report");
        metadata = Map.copyOf(metadata == null ? Map.of() : metadata);
        metadata.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Placement result metadata key must not be blank");
            }
            Objects.requireNonNull(value, "metadata value");
        });
    }

    public static PlacementResult applied() {
        return applied(Map.of());
    }

    public static PlacementResult applied(Map<String, BlueprintData> metadata) {
        return new PlacementResult(true, ValidationReport.empty(), metadata);
    }

    public static PlacementResult skipped(ValidationReport report) {
        return new PlacementResult(false, report, Map.of());
    }

    public static PlacementResult failed(ValidationReport report) {
        return new PlacementResult(false, report, Map.of());
    }
}
