package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record MaterialPlan(
        PlacementPlan placementPlan,
        MaterialReport report,
        Map<String, List<MaterialRequirement>> requirementsByStep,
        ValidationReport diagnostics) {
    public MaterialPlan {
        Objects.requireNonNull(placementPlan, "placementPlan");
        Objects.requireNonNull(report, "report");
        requirementsByStep = copyRequirements(requirementsByStep);
        Objects.requireNonNull(diagnostics, "diagnostics");
    }

    public boolean hasErrors() {
        return diagnostics.hasErrors();
    }

    private static Map<String, List<MaterialRequirement>> copyRequirements(
            Map<String, List<MaterialRequirement>> requirementsByStep) {
        Objects.requireNonNull(requirementsByStep, "requirementsByStep");
        Map<String, List<MaterialRequirement>> copy = new LinkedHashMap<>();
        requirementsByStep.forEach((stepId, requirements) -> {
            if (stepId == null || stepId.isBlank()) {
                throw new IllegalArgumentException("Material step id must not be blank");
            }
            copy.put(stepId, List.copyOf(Objects.requireNonNull(requirements, "requirements")));
        });
        return Collections.unmodifiableMap(copy);
    }
}
