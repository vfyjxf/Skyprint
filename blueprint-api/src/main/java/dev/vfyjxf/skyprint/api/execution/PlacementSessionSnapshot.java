package dev.vfyjxf.skyprint.api.execution;

import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public record PlacementSessionSnapshot(
        List<PlacementStepExecution> steps,
        ValidationReport diagnostics) {
    public PlacementSessionSnapshot {
        steps = List.copyOf(Objects.requireNonNull(steps, "steps"));
        diagnostics = copyDiagnostics(Objects.requireNonNull(diagnostics, "diagnostics"));
    }

    public Optional<PlacementStepExecution> step(String stepId) {
        if (stepId == null || stepId.isBlank()) {
            throw new IllegalArgumentException("Placement step id must not be blank");
        }
        return steps.stream()
                .filter(step -> step.step().id().equals(stepId))
                .findFirst();
    }

    public boolean complete() {
        return steps.stream().allMatch(PlacementStepExecution::terminal);
    }

    public boolean successful() {
        return complete() && !diagnostics.hasErrors() && steps.stream().allMatch(PlacementStepExecution::successful);
    }

    public long completedCount() {
        return steps.stream().filter(PlacementStepExecution::terminal).count();
    }

    private static ValidationReport copyDiagnostics(ValidationReport source) {
        ValidationReport copy = ValidationReport.empty();
        source.diagnostics().forEach(copy::add);
        return copy;
    }
}
