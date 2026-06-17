package dev.vfyjxf.skyprint.api.schema;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.Objects;

public record NodeSchemaValidationResult(
        BlueprintData normalizedConfig,
        ValidationReport report) {
    public NodeSchemaValidationResult {
        Objects.requireNonNull(normalizedConfig, "normalizedConfig");
        Objects.requireNonNull(report, "report");
    }

    public boolean hasErrors() {
        return report.hasErrors();
    }
}
