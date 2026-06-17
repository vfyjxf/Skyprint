package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class MaterialPlanner {
    private final List<MaterialResolver> resolvers;

    public MaterialPlanner(List<MaterialResolver> resolvers) {
        Objects.requireNonNull(resolvers, "resolvers");
        this.resolvers = List.copyOf(resolvers);
        this.resolvers.forEach(resolver -> Objects.requireNonNull(resolver, "resolver"));
    }

    public MaterialPlan plan(PlacementPlan placementPlan) {
        Objects.requireNonNull(placementPlan, "placementPlan");

        ValidationReport diagnostics = copyDiagnostics(placementPlan.diagnostics());
        Map<String, List<MaterialRequirement>> byStep = new LinkedHashMap<>();
        List<MaterialRequirement> allRequirements = new ArrayList<>();
        for (PlacementStep step : placementPlan.steps()) {
            List<MaterialResolver> supported = supportedResolvers(placementPlan, step, diagnostics);
            if (supported.isEmpty()) {
                if (requiresResolver(step)) {
                    diagnostics.add(error(
                            "missing_material_resolver",
                            "No material resolver for placement step " + step.id(),
                            "step:" + step.id()));
                }
                continue;
            }

            List<MaterialRequirement> stepRequirements = new ArrayList<>();
            for (MaterialResolver resolver : supported) {
                try {
                    List<MaterialRequirement> resolved = resolver.resolve(placementPlan.request(), step);
                    if (resolved == null) {
                        diagnostics.add(error(
                                "material_resolver_failed",
                                "Material resolver " + resolver.nodeType() + " returned null for " + step.id(),
                                "step:" + step.id()));
                        continue;
                    }
                    stepRequirements.addAll(resolved);
                } catch (RuntimeException exception) {
                    diagnostics.add(error(
                            "material_resolver_failed",
                            "Material resolver " + resolver.nodeType() + " failed for " + step.id() + ": "
                                    + exception.getMessage(),
                            "step:" + step.id()));
                }
            }
            if (!stepRequirements.isEmpty()) {
                List<MaterialRequirement> copied = List.copyOf(stepRequirements);
                byStep.put(step.id(), copied);
                allRequirements.addAll(copied);
            }
        }

        return new MaterialPlan(
                placementPlan,
                MaterialReport.of(allRequirements),
                byStep,
                diagnostics);
    }

    private List<MaterialResolver> supportedResolvers(
            PlacementPlan placementPlan,
            PlacementStep step,
            ValidationReport diagnostics) {
        List<MaterialResolver> supported = new ArrayList<>();
        for (MaterialResolver resolver : resolvers) {
            try {
                if (resolver.supports(placementPlan.request(), step)) {
                    supported.add(resolver);
                }
            } catch (RuntimeException exception) {
                diagnostics.add(error(
                        "material_resolver_failed",
                        "Material resolver " + resolver.nodeType() + " support check failed for " + step.id() + ": "
                                + exception.getMessage(),
                        "step:" + step.id()));
            }
        }
        return supported;
    }

    private static boolean requiresResolver(PlacementStep step) {
        return step.type() == PlacementStepType.placeNode || step.type() == PlacementStepType.configureNode;
    }

    private static ValidationReport copyDiagnostics(ValidationReport source) {
        Objects.requireNonNull(source, "source");
        ValidationReport copy = ValidationReport.empty();
        source.diagnostics().forEach(copy::add);
        return copy;
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
