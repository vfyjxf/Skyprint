package dev.vfyjxf.skyprint.api.execution;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.adapter.PlacementAdapter;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.api.placement.PlacementResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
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

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class PlacementSessionTest {
    private static final ResourceKey blockKey = ResourceKey.parse("blueprint:block");
    private static final ResourceKey machineKey = ResourceKey.parse("mod:machine");

    @Test
    void advancesPlaceConfigureAndVerifyStepsThroughAdapterLifecycle() {
        RecordingAdapter adapter = new RecordingAdapter(blockKey);
        PlacementStep place = step("machine#place", PlacementStepType.placeNode, List.of());
        PlacementStep configure = step("machine#configure", PlacementStepType.configureNode, List.of(place.id()));
        PlacementStep verify = step("machine#verify", PlacementStepType.verifyNode, List.of(configure.id()));
        PlacementSession<Object> session = PlacementSession.start(context(plan(List.of(place, configure, verify))),
                List.of(adapter));

        assertEquals(place, session.nextReadyStep().orElseThrow());
        assertEquals(PlacementStepStatus.applied, session.advance().orElseThrow().status());
        assertEquals(configure, session.nextReadyStep().orElseThrow());
        assertEquals(PlacementStepStatus.applied, session.advance().orElseThrow().status());
        assertEquals(verify, session.nextReadyStep().orElseThrow());
        assertEquals(PlacementStepStatus.verified, session.advance().orElseThrow().status());

        PlacementSessionSnapshot snapshot = session.snapshot();
        assertTrue(snapshot.successful());
        assertEquals(3, snapshot.completedCount());
        assertTrue(session.advance().isEmpty());
        assertEquals(List.of(
                "dryRun:machine#place",
                "apply:machine#place",
                "dryRun:machine#configure",
                "apply:machine#configure",
                "dryRun:machine#verify",
                "verify:machine#verify"), adapter.calls);
    }

    @Test
    void skippedApplyCountsAsSuccessfulAndAllowsDependents() {
        RecordingAdapter adapter = new RecordingAdapter(blockKey);
        adapter.skipSteps.add("machine#place");
        PlacementStep place = step("machine#place", PlacementStepType.placeNode, List.of());
        PlacementStep verify = step("machine#verify", PlacementStepType.verifyNode, List.of(place.id()));
        PlacementSession<Object> session = PlacementSession.start(context(plan(List.of(place, verify))),
                List.of(adapter));

        assertEquals(PlacementStepStatus.skipped, session.advance().orElseThrow().status());
        assertEquals(PlacementStepStatus.verified, session.advance().orElseThrow().status());

        assertTrue(session.snapshot().successful());
    }

    @Test
    void failedStepBlocksDependentsButIndependentBranchStillRuns() {
        RecordingAdapter adapter = new RecordingAdapter(blockKey);
        adapter.failDryRunSteps.add("machine#place");
        PlacementStep machinePlace = step("machine#place", PlacementStepType.placeNode, List.of());
        PlacementStep machineVerify = step("machine#verify", PlacementStepType.verifyNode, List.of(machinePlace.id()));
        PlacementStep lampPlace = step("lamp#place", PlacementStepType.placeNode, List.of());
        PlacementStep lampVerify = step("lamp#verify", PlacementStepType.verifyNode, List.of(lampPlace.id()));
        PlacementSession<Object> session = PlacementSession.start(
                context(plan(List.of(machinePlace, machineVerify, lampPlace, lampVerify))),
                List.of(adapter));

        assertEquals(PlacementStepStatus.failed, session.advance().orElseThrow().status());
        assertEquals(PlacementStepStatus.applied, session.advance().orElseThrow().status());
        assertEquals(PlacementStepStatus.verified, session.advance().orElseThrow().status());

        PlacementSessionSnapshot snapshot = session.snapshot();
        assertFalse(snapshot.successful());
        assertTrue(snapshot.complete());
        assertEquals(PlacementStepStatus.blocked, snapshot.step("machine#verify").orElseThrow().status());
        assertEquals(PlacementStepStatus.verified, snapshot.step("lamp#verify").orElseThrow().status());
        assertEquals(List.of(
                "dry_run_failed",
                "blocked_placement_step"),
                snapshot.diagnostics().diagnostics().stream()
                        .filter(diagnostic -> diagnostic.location().contains("machine"))
                        .map(Diagnostic::code)
                        .toList());
    }

    @Test
    void missingDependencyBlocksStepWithoutRunningAdapter() {
        RecordingAdapter adapter = new RecordingAdapter(blockKey);
        PlacementStep place = step("machine#place", PlacementStepType.placeNode, List.of("support#verify"));
        PlacementSession<Object> session = PlacementSession.start(context(plan(List.of(place))), List.of(adapter));

        assertTrue(session.nextReadyStep().isEmpty());
        assertTrue(session.advance().isEmpty());

        PlacementSessionSnapshot snapshot = session.snapshot();
        assertTrue(snapshot.complete());
        assertFalse(snapshot.successful());
        assertEquals(PlacementStepStatus.blocked, snapshot.step(place.id()).orElseThrow().status());
        assertTrue(adapter.calls.isEmpty());
    }

    @Test
    void advancesOnlyReadyStepsMatchingPredicate() {
        RecordingAdapter adapter = new RecordingAdapter(blockKey);
        PlacementStep roundZero = step("machine#place", PlacementStepType.placeNode, List.of());
        PlacementStep roundTwo = new PlacementStep(
                "machine#configure@2",
                PlacementStepType.configureNode,
                PlacementPhase.configure,
                "machine",
                blockKey,
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                0,
                2,
                1,
                List.of());
        PlacementSession<Object> session = PlacementSession.start(context(plan(List.of(roundZero, roundTwo))),
                List.of(adapter));

        assertEquals(List.of(roundZero, roundTwo), session.readySteps());
        assertTrue(session.advance(step -> step.round() == 1).isEmpty());
        assertEquals(PlacementStepStatus.applied, session.advance(step -> step.round() == 2).orElseThrow().status());
        assertEquals(PlacementStepStatus.applied, session.advance().orElseThrow().status());
    }

    @Test
    void planDiagnosticsBlockEveryStepBeforeExecution() {
        RecordingAdapter adapter = new RecordingAdapter(blockKey);
        ValidationReport diagnostics = ValidationReport.empty();
        diagnostics.add(new Diagnostic(DiagnosticSeverity.error, "bad_plan", "Bad plan", "plan"));
        PlacementStep place = step("machine#place", PlacementStepType.placeNode, List.of());
        PlacementSession<Object> session = PlacementSession.start(
                context(new PlacementPlan(request(), "root", List.of(place), diagnostics)),
                List.of(adapter));

        assertTrue(session.nextReadyStep().isEmpty());
        assertEquals(PlacementStepStatus.blocked, session.snapshot().step(place.id()).orElseThrow().status());
        assertEquals(List.of("bad_plan", "blocked_placement_step"), session.snapshot().diagnostics().diagnostics()
                .stream()
                .map(Diagnostic::code)
                .toList());
        assertTrue(adapter.calls.isEmpty());
    }

    @Test
    void reportsMissingAmbiguousAndThrowingAdaptersAsDiagnostics() {
        PlacementStep block = step("block#place", PlacementStepType.placeNode, List.of());
        PlacementStep machine = step("machine#place", PlacementStepType.placeNode, machineKey, List.of());
        PlacementStep throwing = step("throwing#place", PlacementStepType.placeNode, ResourceKey.parse("mod:throwing"),
                List.of());
        PlacementSession<Object> missingSession = PlacementSession.start(context(plan(List.of(machine))),
                List.of(placementAdapter(blockKey)));
        PlacementSession<Object> ambiguousSession = PlacementSession.start(
                context(plan(List.of(block))),
                List.of(placementAdapter(blockKey), placementAdapter(blockKey)));
        PlacementSession<Object> throwingSession = PlacementSession.start(
                context(plan(List.of(throwing))),
                List.of(throwingSupportAdapter(ResourceKey.parse("mod:throwing")), placementAdapter(blockKey)));

        assertEquals(PlacementStepStatus.failed, missingSession.advance().orElseThrow().status());
        assertEquals("missing_placement_adapter",
                missingSession.snapshot().diagnostics().diagnostics().getFirst().code());
        assertEquals(PlacementStepStatus.failed, ambiguousSession.advance().orElseThrow().status());
        assertEquals("ambiguous_placement_adapter",
                ambiguousSession.snapshot().diagnostics().diagnostics().getFirst().code());
        assertEquals(PlacementStepStatus.failed, throwingSession.advance().orElseThrow().status());
        assertEquals(List.of(
                "placement_adapter_failed",
                "missing_placement_adapter"),
                throwingSession.snapshot().diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
    }

    @Test
    void adapterNullsAndExceptionsBecomeFailedExecutions() {
        PlacementStep place = step("machine#place", PlacementStepType.placeNode, List.of());

        assertFailureCode(new NullDryRunAdapter(), place, "placement_adapter_failed");
        assertFailureCode(new NullApplyAdapter(), place, "placement_adapter_failed");
        assertFailureCode(new ThrowingApplyAdapter(), place, "placement_adapter_failed");
        assertFailureCode(new NullVerifyAdapter(), step("machine#verify", PlacementStepType.verifyNode, List.of()),
                "placement_adapter_failed");
    }

    @Test
    void snapshotsAndExecutionsAreImmutableCopies() {
        ValidationReport diagnostics = ValidationReport.empty();
        diagnostics.add(new Diagnostic(DiagnosticSeverity.warning, "first", "First", "step"));
        PlacementStep place = step("machine#place", PlacementStepType.placeNode, List.of());
        PlacementStepExecution execution = PlacementStepExecution.failed(place, diagnostics);
        diagnostics.add(new Diagnostic(DiagnosticSeverity.error, "later", "Later", "step"));
        PlacementSessionSnapshot snapshot = new PlacementSessionSnapshot(List.of(execution), diagnostics);

        assertEquals(List.of("first"), execution.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
        assertEquals(List.of("first", "later"),
                snapshot.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
        assertThrows(UnsupportedOperationException.class,
                () -> snapshot.steps().add(PlacementStepExecution.pending(place)));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.diagnostics().diagnostics().add(
                new Diagnostic(DiagnosticSeverity.info, "x", "x", "x")));
        assertThrows(IllegalArgumentException.class, () -> snapshot.step(" "));
    }

    @Test
    void rejectsInvalidInputs() {
        PlacementContext<Object> context = context(plan(List.of()));
        PlacementAdapter<Object> adapter = placementAdapter(blockKey);

        assertThrows(NullPointerException.class, () -> new PlacementSession<>(null, List.of(adapter)));
        assertThrows(NullPointerException.class, () -> new PlacementSession<>(context, null));
        assertThrows(NullPointerException.class,
                () -> new PlacementSession<>(context, Arrays.asList(adapter, null)));
        assertThrows(NullPointerException.class, () -> new PlacementSessionSnapshot(null, ValidationReport.empty()));
        assertThrows(NullPointerException.class, () -> new PlacementSessionSnapshot(List.of(), null));
        assertThrows(NullPointerException.class,
                () -> new PlacementStepExecution(null, PlacementStepStatus.pending, null, ValidationReport.empty()));
        assertThrows(NullPointerException.class,
                () -> new PlacementStepExecution(step("machine#place", PlacementStepType.placeNode, List.of()), null,
                        null, ValidationReport.empty()));
        assertThrows(NullPointerException.class,
                () -> new PlacementStepExecution(step("machine#place", PlacementStepType.placeNode, List.of()),
                        PlacementStepStatus.pending, null, null));
    }

    private static void assertFailureCode(PlacementAdapter<Object> adapter, PlacementStep step, String expectedCode) {
        PlacementSession<Object> session = PlacementSession.start(context(plan(List.of(step))), List.of(adapter));

        PlacementStepExecution execution = session.advance().orElseThrow();

        assertEquals(PlacementStepStatus.failed, execution.status());
        assertEquals(expectedCode, execution.diagnostics().diagnostics().getFirst().code());
    }

    private static PlacementAdapter<Object> placementAdapter(ResourceKey nodeType) {
        return new RecordingAdapter(nodeType);
    }

    private static PlacementAdapter<Object> throwingSupportAdapter(ResourceKey nodeType) {
        return new RecordingAdapter(nodeType) {
            @Override
            public boolean supports(PlacementStep step) {
                throw new IllegalStateException("support failed");
            }
        };
    }

    private static PlacementContext<Object> context(PlacementPlan plan) {
        return new PlacementContext<>(new Object(), plan.request(), plan);
    }

    private static PlacementPlan plan(List<PlacementStep> steps) {
        return new PlacementPlan(request(), "root", steps, ValidationReport.empty());
    }

    private static PlacementRequest request() {
        BlueprintNode node = new BlueprintNode(
                "machine",
                blockKey,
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
        return new PlacementRequest(document, "root", new Vec3i(0, 0, 0), Transform.identity,
                PlacementExecutionMode.preview);
    }

    private static PlacementStep step(String id, PlacementStepType type, List<String> dependsOn) {
        return step(id, type, blockKey, dependsOn);
    }

    private static PlacementStep step(String id, PlacementStepType type, ResourceKey nodeType, List<String> dependsOn) {
        PlacementPhase phase = switch (type) {
            case placeNode -> PlacementPhase.place;
            case configureNode -> PlacementPhase.configure;
            case verifyNode -> PlacementPhase.verify;
        };
        return new PlacementStep(
                id,
                type,
                phase,
                id.substring(0, id.indexOf('#')),
                nodeType,
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                dependsOn);
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }

    private static class RecordingAdapter implements PlacementAdapter<Object> {
        private final ResourceKey nodeType;
        private final List<String> calls = new ArrayList<>();
        private final List<String> skipSteps = new ArrayList<>();
        private final List<String> failDryRunSteps = new ArrayList<>();

        private RecordingAdapter(ResourceKey nodeType) {
            this.nodeType = nodeType;
        }

        @Override
        public ResourceKey nodeType() {
            return nodeType;
        }

        @Override
        public boolean supports(PlacementStep step) {
            return nodeType.equals(step.nodeType());
        }

        @Override
        public ValidationReport dryRun(PlacementContext<Object> context, PlacementStep step) {
            calls.add("dryRun:" + step.id());
            if (failDryRunSteps.contains(step.id())) {
                ValidationReport report = ValidationReport.empty();
                report.add(error("dry_run_failed", "Dry run failed", "step:" + step.id()));
                return report;
            }
            return ValidationReport.empty();
        }

        @Override
        public PlacementResult apply(PlacementContext<Object> context, PlacementStep step) {
            calls.add("apply:" + step.id());
            if (skipSteps.contains(step.id())) {
                return PlacementResult.skipped(ValidationReport.empty());
            }
            return PlacementResult.applied(Map.of("step", BlueprintData.string(step.id())));
        }

        @Override
        public ValidationReport verify(PlacementContext<Object> context, PlacementStep step) {
            calls.add("verify:" + step.id());
            return ValidationReport.empty();
        }
    }

    private static final class NullDryRunAdapter extends RecordingAdapter {
        private NullDryRunAdapter() {
            super(blockKey);
        }

        @Override
        public ValidationReport dryRun(PlacementContext<Object> context, PlacementStep step) {
            return null;
        }
    }

    private static final class NullApplyAdapter extends RecordingAdapter {
        private NullApplyAdapter() {
            super(blockKey);
        }

        @Override
        public PlacementResult apply(PlacementContext<Object> context, PlacementStep step) {
            return null;
        }
    }

    private static final class ThrowingApplyAdapter extends RecordingAdapter {
        private ThrowingApplyAdapter() {
            super(blockKey);
        }

        @Override
        public PlacementResult apply(PlacementContext<Object> context, PlacementStep step) {
            throw new IllegalStateException("apply failed");
        }
    }

    private static final class NullVerifyAdapter extends RecordingAdapter {
        private NullVerifyAdapter() {
            super(blockKey);
        }

        @Override
        public ValidationReport verify(PlacementContext<Object> context, PlacementStep step) {
            return null;
        }
    }
}
