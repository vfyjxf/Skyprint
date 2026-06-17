package dev.vfyjxf.skyprint.api.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.material.MaterialPlan;
import dev.vfyjxf.skyprint.api.policy.PlacementPolicy;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.placement.PlacementExecutionMode;
import dev.vfyjxf.skyprint.core.placement.PlacementPhase;
import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PlacementPreflightCheckerTest {
    @Test
    void readyWhenPlacementMaterialsAndPoliciesHaveNoErrors() {
        Object target = new Object();
        PlacementPlan placementPlan = placementPlan(ValidationReport.empty());
        MaterialPlan materialPlan = materialPlan(placementPlan, ValidationReport.empty());
        PlacementPolicy<Object> policy = context -> ValidationReport.empty();

        PlacementPreflightResult<Object> result = new PlacementPreflightChecker<>(List.of(policy))
                .check(new PlacementContext<>(target, placementPlan.request(), placementPlan), materialPlan);

        assertTrue(result.ready());
        assertSame(target, result.context().target());
        assertSame(materialPlan, result.materialPlan());
        assertTrue(result.diagnostics().diagnostics().isEmpty());
    }

    @Test
    void notReadyWhenPlacementMaterialOrPolicyDiagnosticsContainErrors() {
        ValidationReport placementDiagnostics = ValidationReport.empty();
        placementDiagnostics.add(new Diagnostic(DiagnosticSeverity.error, "placement", "Placement error", "plan"));
        PlacementPlan placementPlan = placementPlan(placementDiagnostics);
        ValidationReport materialDiagnostics = ValidationReport.empty();
        materialDiagnostics.add(new Diagnostic(DiagnosticSeverity.error, "materials", "Material error", "materials"));
        MaterialPlan materialPlan = materialPlan(placementPlan, materialDiagnostics);
        PlacementPolicy<Object> policy = context -> {
            ValidationReport report = ValidationReport.empty();
            report.add(new Diagnostic(DiagnosticSeverity.warning, "policy_warning", "Policy warning", "policy"));
            return report;
        };

        PlacementPreflightResult<Object> result = new PlacementPreflightChecker<>(List.of(policy))
                .check(new PlacementContext<>(new Object(), placementPlan.request(), placementPlan), materialPlan);

        assertFalse(result.ready());
        assertEquals(List.of(
                "placement",
                "materials",
                "policy_warning"), result.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
    }

    @Test
    void policyErrorsMakePreflightNotReady() {
        PlacementPlan placementPlan = placementPlan(ValidationReport.empty());
        MaterialPlan materialPlan = materialPlan(placementPlan, ValidationReport.empty());
        PlacementPolicy<Object> policy = context -> {
            ValidationReport report = ValidationReport.empty();
            report.add(new Diagnostic(DiagnosticSeverity.error, "claim_denied", "Claim denied", "policy"));
            return report;
        };

        PlacementPreflightResult<Object> result = new PlacementPreflightChecker<>(List.of(policy))
                .check(new PlacementContext<>(new Object(), placementPlan.request(), placementPlan), materialPlan);

        assertFalse(result.ready());
        assertEquals("claim_denied", result.diagnostics().diagnostics().getFirst().code());
    }

    @Test
    void policyFailuresBecomeDiagnosticsAndOtherPoliciesStillRun() {
        PlacementPlan placementPlan = placementPlan(ValidationReport.empty());
        MaterialPlan materialPlan = materialPlan(placementPlan, ValidationReport.empty());
        PlacementPolicy<Object> throwingPolicy = context -> {
            throw new IllegalStateException("policy failed");
        };
        PlacementPolicy<Object> warningPolicy = context -> {
            ValidationReport report = ValidationReport.empty();
            report.add(new Diagnostic(DiagnosticSeverity.warning, "late_policy", "Late policy", "policy"));
            return report;
        };

        PlacementPreflightResult<Object> result = new PlacementPreflightChecker<>(
                List.of(throwingPolicy, warningPolicy))
                .check(new PlacementContext<>(new Object(), placementPlan.request(), placementPlan), materialPlan);

        assertFalse(result.ready());
        assertEquals(List.of(
                "placement_policy_failed",
                "late_policy"), result.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
    }

    @Test
    void rejectsMismatchedPlacementAndMaterialPlans() {
        PlacementPlan placementPlan = placementPlan(ValidationReport.empty());
        PlacementPlan otherPlacementPlan = new PlacementPlan(
                request(PlacementExecutionMode.creative),
                "root",
                List.of(step("other#place")),
                ValidationReport.empty());
        MaterialPlan materialPlan = materialPlan(otherPlacementPlan, ValidationReport.empty());

        assertThrows(IllegalArgumentException.class,
                () -> new PlacementPreflightChecker<>(List.<PlacementPolicy<Object>>of())
                        .check(new PlacementContext<>(new Object(), placementPlan.request(), placementPlan),
                                materialPlan));
    }

    @Test
    void exposesImmutablePoliciesAndDiagnostics() {
        PlacementPolicy<Object> policy = context -> ValidationReport.empty();
        PlacementPreflightChecker<Object> checker = new PlacementPreflightChecker<>(List.of(policy));
        PlacementPlan placementPlan = placementPlan(ValidationReport.empty());
        MaterialPlan materialPlan = materialPlan(placementPlan, ValidationReport.empty());

        PlacementPreflightResult<Object> result = checker.check(
                new PlacementContext<>(new Object(), placementPlan.request(), placementPlan),
                materialPlan);

        assertThrows(UnsupportedOperationException.class, () -> checker.policies().add(policy));
        assertThrows(UnsupportedOperationException.class, () -> result.diagnostics().diagnostics().add(
                new Diagnostic(DiagnosticSeverity.info, "x", "x", "x")));
    }

    @Test
    void rejectsNullInputs() {
        PlacementPreflightChecker<Object> checker = new PlacementPreflightChecker<>(List.of());
        PlacementPlan placementPlan = placementPlan(ValidationReport.empty());
        MaterialPlan materialPlan = materialPlan(placementPlan, ValidationReport.empty());

        assertThrows(NullPointerException.class, () -> new PlacementPreflightChecker<Object>(null));
        assertThrows(NullPointerException.class, () -> new PlacementPreflightChecker<>(
                Collections.<PlacementPolicy<Object>>singletonList(null)));
        assertThrows(NullPointerException.class, () -> checker.check(null, materialPlan));
        assertThrows(NullPointerException.class, () -> checker.check(
                new PlacementContext<>(new Object(), placementPlan.request(), placementPlan),
                null));
    }

    private static MaterialPlan materialPlan(PlacementPlan placementPlan, ValidationReport diagnostics) {
        MaterialRequirement requirement = new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 1, false);
        return new MaterialPlan(
                placementPlan,
                MaterialReport.of(List.of(requirement)),
                Map.of("machine#place", List.of(requirement)),
                diagnostics);
    }

    private static PlacementPlan placementPlan(ValidationReport diagnostics) {
        PlacementRequest request = request(PlacementExecutionMode.batchSurvival);
        return new PlacementPlan(request, "root", List.of(step("machine#place")), diagnostics);
    }

    private static PlacementRequest request(PlacementExecutionMode mode) {
        BlueprintNode node = new BlueprintNode(
                "machine",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.requireEmpty,
                List.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(node), List.of(), List.of(), Map.of())),
                Map.of());
        return new PlacementRequest(document, "root", new Vec3i(0, 0, 0), Transform.identity, mode);
    }

    private static PlacementStep step(String id) {
        return new PlacementStep(
                id,
                PlacementStepType.placeNode,
                PlacementPhase.place,
                id.substring(0, id.indexOf('#')),
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                List.of());
    }
}
