package dev.vfyjxf.skyprint.api.execution;

import dev.vfyjxf.skyprint.api.adapter.PlacementAdapter;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.api.placement.PlacementResult;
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
import java.util.Optional;
import java.util.function.Predicate;

public final class PlacementSession<C> {
    private final PlacementContext<C> context;
    private final List<PlacementAdapter<C>> adapters;
    private final LinkedHashMap<String, PlacementStepExecution> executions = new LinkedHashMap<>();
    private final ValidationReport diagnostics = ValidationReport.empty();

    public PlacementSession(PlacementContext<C> context, List<PlacementAdapter<C>> adapters) {
        this.context = Objects.requireNonNull(context, "context");
        Objects.requireNonNull(adapters, "adapters");
        this.adapters = List.copyOf(adapters);
        this.adapters.forEach(adapter -> Objects.requireNonNull(adapter, "adapter"));
        copyDiagnostics(context.plan().diagnostics(), diagnostics);
        indexSteps();
        updateBlockedSteps();
    }

    public static <C> PlacementSession<C> start(PlacementContext<C> context, List<PlacementAdapter<C>> adapters) {
        return new PlacementSession<>(context, adapters);
    }

    public PlacementContext<C> context() {
        return context;
    }

    public List<PlacementAdapter<C>> adapters() {
        return adapters;
    }

    public PlacementSessionSnapshot snapshot() {
        return new PlacementSessionSnapshot(List.copyOf(executions.values()), diagnostics);
    }

    public Optional<PlacementStep> nextReadyStep() {
        return nextReadyStep(step -> true);
    }

    public Optional<PlacementStep> nextReadyStep(Predicate<PlacementStep> predicate) {
        Objects.requireNonNull(predicate, "predicate");
        return readySteps().stream().filter(predicate).findFirst();
    }

    public List<PlacementStep> readySteps() {
        if (diagnostics.hasErrors() && executions.values().stream().noneMatch(PlacementStepExecution::executed)) {
            return List.of();
        }
        return executions.values().stream()
                .filter(execution -> execution.status() == PlacementStepStatus.pending)
                .map(PlacementStepExecution::step)
                .filter(this::dependenciesSucceeded)
                .toList();
    }

    public Optional<PlacementStepExecution> advance() {
        return advance(step -> true);
    }

    public Optional<PlacementStepExecution> advance(Predicate<PlacementStep> predicate) {
        Optional<PlacementStep> readyStep = nextReadyStep(predicate);
        if (readyStep.isEmpty()) {
            updateBlockedSteps();
            return Optional.empty();
        }

        PlacementStep step = readyStep.get();
        PlacementStepExecution execution = execute(step);
        executions.put(step.id(), execution);
        copyDiagnostics(execution.diagnostics(), diagnostics);
        updateBlockedSteps();
        return Optional.of(execution);
    }

    private void indexSteps() {
        for (PlacementStep step : context.plan().steps()) {
            PlacementStepExecution previous = executions.putIfAbsent(step.id(), PlacementStepExecution.pending(step));
            if (previous != null) {
                diagnostics.add(error(
                        "duplicate_placement_step",
                        "Duplicate placement step id: " + step.id(),
                        stepLocation(step.id())));
            }
        }
    }

    private PlacementStepExecution execute(PlacementStep step) {
        Optional<PlacementAdapter<C>> adapter = adapterFor(step);
        if (adapter.isEmpty()) {
            return PlacementStepExecution.failed(step, report(error(
                    "missing_placement_adapter",
                    "No placement adapter for step " + step.id() + " with node type " + step.nodeType(),
                    stepLocation(step.id()))));
        }

        try {
            ValidationReport dryRun = adapter.get().dryRun(context, step);
            if (dryRun == null) {
                return PlacementStepExecution.failed(step, report(error(
                        "placement_adapter_failed",
                        "Placement adapter " + adapter.get().nodeType() + " returned null dry-run report for "
                                + step.id(),
                        stepLocation(step.id()))));
            }
            if (dryRun.hasErrors()) {
                return PlacementStepExecution.failed(step, dryRun);
            }

            if (step.type() == PlacementStepType.verifyNode) {
                ValidationReport verification = adapter.get().verify(context, step);
                if (verification == null) {
                    return PlacementStepExecution.failed(step, report(error(
                            "placement_adapter_failed",
                            "Placement adapter " + adapter.get().nodeType() + " returned null verification report for "
                                    + step.id(),
                            stepLocation(step.id()))));
                }
                if (verification.hasErrors()) {
                    return PlacementStepExecution.failed(step, verification);
                }
                return PlacementStepExecution.verified(step, verification);
            }

            PlacementResult result = adapter.get().apply(context, step);
            if (result == null) {
                return PlacementStepExecution.failed(step, report(error(
                        "placement_adapter_failed",
                        "Placement adapter " + adapter.get().nodeType() + " returned null placement result for "
                                + step.id(),
                        stepLocation(step.id()))));
            }
            if (result.report().hasErrors()) {
                return PlacementStepExecution.failed(step, result);
            }
            return result.isApplied()
                    ? PlacementStepExecution.applied(step, result)
                    : PlacementStepExecution.skipped(step, result);
        } catch (RuntimeException exception) {
            return PlacementStepExecution.failed(step, report(error(
                    "placement_adapter_failed",
                    "Placement adapter failed for " + step.id() + ": "
                            + exception.getClass().getSimpleName()
                            + (exception.getMessage() == null ? "" : ": " + exception.getMessage()),
                    stepLocation(step.id()))));
        }
    }

    private Optional<PlacementAdapter<C>> adapterFor(PlacementStep step) {
        List<PlacementAdapter<C>> supported = new ArrayList<>();
        ValidationReport supportDiagnostics = ValidationReport.empty();
        for (PlacementAdapter<C> adapter : adapters) {
            try {
                if (adapter.supports(step)) {
                    supported.add(adapter);
                }
            } catch (RuntimeException exception) {
                supportDiagnostics.add(error(
                        "placement_adapter_failed",
                        "Placement adapter " + adapter.nodeType() + " support check failed for " + step.id()
                                + ": " + exception.getClass().getSimpleName()
                                + (exception.getMessage() == null ? "" : ": " + exception.getMessage()),
                        stepLocation(step.id())));
            }
        }
        if (!supportDiagnostics.diagnostics().isEmpty()) {
            copyDiagnostics(supportDiagnostics, diagnostics);
        }
        if (supported.size() > 1) {
            diagnostics.add(error(
                    "ambiguous_placement_adapter",
                    "Multiple placement adapters support step " + step.id(),
                    stepLocation(step.id())));
            return Optional.empty();
        }
        return supported.stream().findFirst();
    }

    private boolean dependenciesSucceeded(PlacementStep step) {
        for (String dependencyId : step.dependsOn()) {
            PlacementStepExecution dependency = executions.get(dependencyId);
            if (dependency == null || !dependency.successful()) {
                return false;
            }
        }
        return true;
    }

    private void updateBlockedSteps() {
        boolean changed;
        do {
            changed = false;
            for (Map.Entry<String, PlacementStepExecution> entry : executions.entrySet()) {
                PlacementStepExecution execution = entry.getValue();
                if (execution.status() != PlacementStepStatus.pending) {
                    continue;
                }
                Optional<String> blocker = blockerFor(execution.step());
                if (blocker.isPresent()) {
                    PlacementStepExecution blocked = PlacementStepExecution.blocked(execution.step(), report(error(
                            "blocked_placement_step",
                            "Placement step " + execution.step().id() + " is blocked by " + blocker.get(),
                            stepLocation(execution.step().id()))));
                    entry.setValue(blocked);
                    copyDiagnostics(blocked.diagnostics(), diagnostics);
                    changed = true;
                }
            }
        } while (changed);
    }

    private Optional<String> blockerFor(PlacementStep step) {
        if (context.plan().diagnostics().hasErrors()) {
            return Optional.of("placement plan diagnostics");
        }
        for (String dependencyId : step.dependsOn()) {
            PlacementStepExecution dependency = executions.get(dependencyId);
            if (dependency == null) {
                return Optional.of(dependencyId);
            }
            if (dependency.status() == PlacementStepStatus.failed
                    || dependency.status() == PlacementStepStatus.blocked) {
                return Optional.of(dependencyId);
            }
        }
        return Optional.empty();
    }

    private static ValidationReport report(Diagnostic diagnostic) {
        ValidationReport report = ValidationReport.empty();
        report.add(diagnostic);
        return report;
    }

    private static void copyDiagnostics(ValidationReport source, ValidationReport target) {
        source.diagnostics().forEach(target::add);
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }

    private static String stepLocation(String stepId) {
        return "step:" + stepId;
    }
}
