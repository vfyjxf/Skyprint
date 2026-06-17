package dev.vfyjxf.skyprint.api.config;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.Objects;

public record ConfigSerializationResult(
        BlueprintData config,
        ValidationReport diagnostics) {
    public ConfigSerializationResult {
        Objects.requireNonNull(config, "config");
        diagnostics = copyDiagnostics(Objects.requireNonNull(diagnostics, "diagnostics"));
    }

    public boolean hasErrors() {
        return diagnostics.hasErrors();
    }

    private static ValidationReport copyDiagnostics(ValidationReport source) {
        ValidationReport copy = ValidationReport.empty();
        source.diagnostics().forEach(copy::add);
        return copy;
    }
}
