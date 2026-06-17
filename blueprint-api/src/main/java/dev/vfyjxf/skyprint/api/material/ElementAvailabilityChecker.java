package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public final class ElementAvailabilityChecker<C> {
    private final ElementSource<C> elementSource;

    public ElementAvailabilityChecker(ElementSource<C> elementSource) {
        this.elementSource = Objects.requireNonNull(elementSource, "elementSource");
    }

    public ElementAvailability check(PlacementContext<C> context, MaterialPlan materialPlan) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(materialPlan, "materialPlan");
        if (context.plan() != materialPlan.placementPlan()) {
            throw new IllegalArgumentException(
                    "Element availability context and material plan must reference the same placement plan");
        }
        try {
            ElementAvailability availability = elementSource.elementAvailability(context, materialPlan.report());
            if (availability == null) {
                return failed(materialPlan.report(), "element_source_failed",
                        "Element source returned null availability");
            }
            ValidationReport diagnostics = copyDiagnostics(materialPlan.diagnostics());
            copyDiagnostics(availability.diagnostics(), diagnostics);
            availability.missingConsumed().forEach((element, quantity) -> diagnostics.add(error(
                    "missing_element",
                    "Missing " + quantity + " of " + element,
                    "element:" + element)));
            return new ElementAvailability(materialPlan.report(), availability.available(), diagnostics);
        } catch (RuntimeException exception) {
            return failed(
                    materialPlan.report(),
                    "element_source_failed",
                    "Element source failed: " + exception.getMessage());
        }
    }

    public ElementAvailability fromAvailable(MaterialPlan materialPlan, Map<ElementKey, Long> available) {
        Objects.requireNonNull(materialPlan, "materialPlan");
        ElementAvailability availability = ElementAvailability.available(materialPlan.report(),
                new LinkedHashMap<>(available));
        ValidationReport diagnostics = copyDiagnostics(materialPlan.diagnostics());
        availability.missingConsumed().forEach((element, quantity) -> diagnostics.add(error(
                "missing_element",
                "Missing " + quantity + " of " + element,
                "element:" + element)));
        return new ElementAvailability(materialPlan.report(), availability.available(), diagnostics);
    }

    private static ElementAvailability failed(MaterialReport required, String code, String message) {
        ValidationReport diagnostics = ValidationReport.empty();
        diagnostics.add(error(code, message, "elements"));
        return new ElementAvailability(required, Map.of(), diagnostics);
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
