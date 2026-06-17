package dev.vfyjxf.skyprint.api.registry;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record BlueprintApiCompatibilityResult(
        ValidationReport diagnostics,
        Map<ResourceKey, Integer> declaredSchemaVersions) {
    public BlueprintApiCompatibilityResult {
        diagnostics = copyDiagnostics(Objects.requireNonNull(diagnostics, "diagnostics"));
        declaredSchemaVersions = Collections.unmodifiableMap(new LinkedHashMap<>(Objects.requireNonNull(
                declaredSchemaVersions,
                "declaredSchemaVersions")));
        declaredSchemaVersions.forEach((nodeType, schemaVersion) -> {
            Objects.requireNonNull(nodeType, "nodeType");
            Objects.requireNonNull(schemaVersion, "schemaVersion");
            if (schemaVersion < 1) {
                throw new IllegalArgumentException("Declared schema version must be positive");
            }
        });
    }

    public boolean compatible() {
        return !diagnostics.hasErrors();
    }

    private static ValidationReport copyDiagnostics(ValidationReport source) {
        ValidationReport copy = ValidationReport.empty();
        source.diagnostics().forEach(copy::add);
        return copy;
    }
}
