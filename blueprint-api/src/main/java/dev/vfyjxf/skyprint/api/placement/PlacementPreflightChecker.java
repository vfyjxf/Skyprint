package dev.vfyjxf.skyprint.api.placement;

import dev.vfyjxf.skyprint.api.material.MaterialPlan;
import dev.vfyjxf.skyprint.api.policy.PlacementPolicy;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.List;
import java.util.Objects;

public final class PlacementPreflightChecker<C> {
    private final List<PlacementPolicy<C>> policies;

    public PlacementPreflightChecker(List<PlacementPolicy<C>> policies) {
        Objects.requireNonNull(policies, "policies");
        this.policies = List.copyOf(policies);
        this.policies.forEach(policy -> Objects.requireNonNull(policy, "policy"));
    }

    public List<PlacementPolicy<C>> policies() {
        return policies;
    }

    public PlacementPreflightResult<C> check(PlacementContext<C> context, MaterialPlan materialPlan) {
        Objects.requireNonNull(context, "context");
        Objects.requireNonNull(materialPlan, "materialPlan");
        if (context.plan() != materialPlan.placementPlan()) {
            throw new IllegalArgumentException(
                    "Preflight context and material plan must reference the same placement plan");
        }

        ValidationReport diagnostics = ValidationReport.empty();
        copyDiagnostics(context.plan().diagnostics(), diagnostics);
        copyDiagnostics(materialPlan.diagnostics(), diagnostics);
        for (PlacementPolicy<C> policy : policies) {
            try {
                ValidationReport policyReport = policy.check(context);
                copyDiagnostics(policyReport, diagnostics);
            } catch (RuntimeException exception) {
                diagnostics.add(new Diagnostic(
                        DiagnosticSeverity.error,
                        "placement_policy_failed",
                        "Placement policy failed: " + exception.getMessage(),
                        "policy"));
            }
        }
        return new PlacementPreflightResult<>(context, materialPlan, diagnostics);
    }

    private static void copyDiagnostics(ValidationReport source, ValidationReport target) {
        Objects.requireNonNull(source, "source");
        Objects.requireNonNull(target, "target");
        source.diagnostics().forEach(target::add);
    }
}
