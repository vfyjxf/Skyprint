package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class MaterialAvailabilityChecker<C> {
    private final MaterialSource<C> materialSource;

    public MaterialAvailabilityChecker(MaterialSource<C> materialSource) {
        this.materialSource = Objects.requireNonNull(materialSource, "materialSource");
    }

    public MaterialAvailability check(PlacementContext<C> context, MaterialPlan materialPlan) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(materialPlan, "materialPlan");
        if (context.plan() != materialPlan.placementPlan()) {
            throw new IllegalArgumentException(
                    "Material availability context and material plan must reference the same placement plan");
        }
        try {
            MaterialAvailability availability = materialSource.availability(context, materialPlan.report());
            if (availability == null) {
                return failed(materialPlan.report(), "material_source_failed",
                        "Material source returned null availability");
            }
            ValidationReport diagnostics = copyDiagnostics(materialPlan.diagnostics());
            copyDiagnostics(availability.diagnostics(), diagnostics);
            availability.missingConsumed().forEach((item, quantity) -> diagnostics.add(error(
                    "missing_material",
                    "Missing " + quantity + " of " + item,
                    "material:" + item)));
            return new MaterialAvailability(materialPlan.report(), availability.available(), diagnostics);
        } catch (RuntimeException exception) {
            return failed(
                    materialPlan.report(),
                    "material_source_failed",
                    "Material source failed: " + exception.getMessage());
        }
    }

    public MaterialAvailability fromAvailable(MaterialPlan materialPlan, Map<ResourceKey, Long> available) {
        Objects.requireNonNull(materialPlan, "materialPlan");
        MaterialAvailability availability = MaterialAvailability.available(materialPlan.report(),
                new LinkedHashMap<>(available));
        ValidationReport diagnostics = copyDiagnostics(materialPlan.diagnostics());
        availability.missingConsumed().forEach((item, quantity) -> diagnostics.add(error(
                "missing_material",
                "Missing " + quantity + " of " + item,
                "material:" + item)));
        return new MaterialAvailability(materialPlan.report(), availability.available(), diagnostics);
    }

    private static MaterialAvailability failed(MaterialReport required, String code, String message) {
        ValidationReport diagnostics = ValidationReport.empty();
        diagnostics.add(error(code, message, "materials"));
        return new MaterialAvailability(required, Map.of(), diagnostics);
    }

    private static ValidationReport copyDiagnostics(ValidationReport source) {
        ValidationReport copy = ValidationReport.empty();
        source.diagnostics().forEach(copy::add);
        return copy;
    }

    private static void copyDiagnostics(ValidationReport source, ValidationReport target) {
        source.diagnostics().forEach(target::add);
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
