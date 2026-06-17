package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record MaterialReservation(
        boolean reserved,
        List<MaterialRequirement> requirements,
        ValidationReport diagnostics,
        Map<String, BlueprintData> metadata) {
    public MaterialReservation {
        requirements = List.copyOf(Objects.requireNonNull(requirements, "requirements"));
        requirements.forEach(requirement -> Objects.requireNonNull(requirement, "requirement"));
        diagnostics = copyDiagnostics(Objects.requireNonNull(diagnostics, "diagnostics"));
        metadata = Map.copyOf(metadata == null ? Map.of() : metadata);
        metadata.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Material reservation metadata key must not be blank");
            }
            Objects.requireNonNull(value, "metadata value");
        });
    }

    public static MaterialReservation reserved(List<MaterialRequirement> requirements,
            Map<String, BlueprintData> metadata) {
        return new MaterialReservation(true, requirements, ValidationReport.empty(), metadata);
    }

    public static MaterialReservation rejected(List<MaterialRequirement> requirements, ValidationReport diagnostics) {
        return new MaterialReservation(false, requirements, diagnostics, Map.of());
    }

    private static ValidationReport copyDiagnostics(ValidationReport source) {
        ValidationReport copy = ValidationReport.empty();
        source.diagnostics().forEach(copy::add);
        return copy;
    }
}
