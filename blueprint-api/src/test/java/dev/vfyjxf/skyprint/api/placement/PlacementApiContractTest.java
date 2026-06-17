package dev.vfyjxf.skyprint.api.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.adapter.PlacementAdapter;
import dev.vfyjxf.skyprint.api.material.MaterialResolver;
import dev.vfyjxf.skyprint.api.policy.PlacementPolicy;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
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

import java.util.List;
import java.util.Map;
import java.util.Set;

final class PlacementApiContractTest {
    @Test
    void contextPreservesTargetRequestAndPlan() {
        Object target = new Object();
        PlacementRequest request = request(PlacementExecutionMode.preview);
        PlacementPlan plan = new PlacementPlan(request, "root", List.of(step(PlacementStepType.placeNode)),
                ValidationReport.empty());

        PlacementContext<Object> context = new PlacementContext<>(target, request, plan);

        assertSame(target, context.target());
        assertSame(request, context.request());
        assertSame(plan, context.plan());
        assertThrows(NullPointerException.class, () -> new PlacementContext<>(null, request, plan));
        assertThrows(NullPointerException.class, () -> new PlacementContext<>(target, null, plan));
        assertThrows(NullPointerException.class, () -> new PlacementContext<>(target, request, null));
    }

    @Test
    void resultFactoriesExposeAppliedSkippedAndFailedSemantics() {
        ValidationReport report = ValidationReport.empty();
        report.add(new Diagnostic(DiagnosticSeverity.warning, "policy", "Policy warning", "plan"));

        PlacementResult applied = PlacementResult.applied(Map.of("step", BlueprintData.string("machine#place")));
        PlacementResult skipped = PlacementResult.skipped(report);
        PlacementResult failed = PlacementResult.failed(report);

        assertTrue(applied.isApplied());
        assertEquals("machine#place", applied.metadata().get("step").asText());
        assertFalse(skipped.isApplied());
        assertFalse(failed.isApplied());
        assertEquals(report.diagnostics(), skipped.report().diagnostics());
        assertEquals(report.diagnostics(), failed.report().diagnostics());
        assertThrows(UnsupportedOperationException.class,
                () -> failed.metadata().put("key", BlueprintData.emptyObject()));
        assertThrows(IllegalArgumentException.class,
                () -> new PlacementResult(true, ValidationReport.empty(), Map.of(" ", BlueprintData.emptyObject())));
    }

    @Test
    void fakeAdapterCanDryRunApplyAndVerifyPlannedStep() {
        PlacementAdapter<Object> adapter = new PlacementAdapter<>() {
            @Override
            public ResourceKey nodeType() {
                return ResourceKey.parse("blueprint:block");
            }

            @Override
            public boolean supports(PlacementStep step) {
                return nodeType().equals(step.nodeType());
            }

            @Override
            public ValidationReport dryRun(PlacementContext<Object> context, PlacementStep step) {
                return ValidationReport.empty();
            }

            @Override
            public PlacementResult apply(PlacementContext<Object> context, PlacementStep step) {
                return PlacementResult.applied(Map.of("step", BlueprintData.string(step.id())));
            }

            @Override
            public ValidationReport verify(PlacementContext<Object> context, PlacementStep step) {
                return ValidationReport.empty();
            }
        };
        PlacementRequest request = request(PlacementExecutionMode.creative);
        PlacementStep placeStep = step(PlacementStepType.placeNode);
        PlacementPlan plan = new PlacementPlan(request, "root", List.of(placeStep), ValidationReport.empty());
        PlacementContext<Object> context = new PlacementContext<>(new Object(), request, plan);

        assertTrue(adapter.supports(placeStep));
        assertTrue(adapter.dryRun(context, placeStep).diagnostics().isEmpty());
        assertEquals("machine#place", adapter.apply(context, placeStep).metadata().get("step").asText());
        assertTrue(adapter.verify(context, placeStep).diagnostics().isEmpty());
    }

    @Test
    void policyAndMaterialsCanUseFullPlacementContext() {
        PlacementPolicy<Object> policy = context -> {
            ValidationReport report = ValidationReport.empty();
            if (context.request().mode() == PlacementExecutionMode.batchSurvival) {
                report.add(new Diagnostic(DiagnosticSeverity.info, "survival", "Survival policy checked", "plan"));
            }
            return report;
        };
        MaterialResolver resolver = new MaterialResolver() {
            @Override
            public ResourceKey nodeType() {
                return ResourceKey.parse("blueprint:block");
            }

            @Override
            public boolean supports(PlacementRequest request, PlacementStep step) {
                return nodeType().equals(step.nodeType());
            }

            @Override
            public List<MaterialRequirement> resolve(PlacementRequest request, PlacementStep step) {
                ResourceKey item = request.mode() == PlacementExecutionMode.creative
                        ? ResourceKey.parse("blueprint:creative_marker")
                        : ResourceKey.parse("minecraft:stone");
                long quantity = step.type() == PlacementStepType.placeNode ? 4 : 1;
                return List
                        .of(new MaterialRequirement(item, quantity, request.mode() == PlacementExecutionMode.creative));
            }
        };
        PlacementRequest survivalRequest = request(PlacementExecutionMode.batchSurvival);
        PlacementStep placeStep = step(PlacementStepType.placeNode);
        PlacementPlan survivalPlan = new PlacementPlan(survivalRequest, "root", List.of(placeStep),
                ValidationReport.empty());

        assertEquals("survival", policy.check(new PlacementContext<>(new Object(), survivalRequest, survivalPlan))
                .diagnostics().getFirst().code());
        assertEquals(ResourceKey.parse("minecraft:stone"),
                resolver.resolve(survivalRequest, placeStep).getFirst().item());
        assertEquals(4, resolver.resolve(survivalRequest, placeStep).getFirst().quantity());
        assertTrue(resolver.resolve(request(PlacementExecutionMode.creative), step(PlacementStepType.configureNode))
                .getFirst().nonConsumed());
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

    private static PlacementStep step(PlacementStepType type) {
        PlacementPhase phase = switch (type) {
            case placeNode -> PlacementPhase.place;
            case configureNode -> PlacementPhase.configure;
            case verifyNode -> PlacementPhase.verify;
        };
        String suffix = switch (type) {
            case placeNode -> "place";
            case configureNode -> "configure";
            case verifyNode -> "verify";
        };
        return new PlacementStep(
                "machine#" + suffix,
                type,
                phase,
                "machine",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                List.of());
    }
}
