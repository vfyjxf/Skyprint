package dev.vfyjxf.skyprint.api.execution;

import dev.vfyjxf.skyprint.api.placement.PlacementResult;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.Objects;
import java.util.Optional;

public record PlacementStepExecution(
        PlacementStep step,
        PlacementStepStatus status,
        Optional<PlacementResult> result,
        ValidationReport diagnostics) {
    public PlacementStepExecution {
        Objects.requireNonNull(step, "step");
        Objects.requireNonNull(status, "status");
        result = result == null ? Optional.empty() : result;
        diagnostics = copyDiagnostics(Objects.requireNonNull(diagnostics, "diagnostics"));
    }

    public static PlacementStepExecution pending(PlacementStep step) {
        return new PlacementStepExecution(step, PlacementStepStatus.pending, Optional.empty(),
                ValidationReport.empty());
    }

    public static PlacementStepExecution applied(PlacementStep step, PlacementResult result) {
        return completed(step, PlacementStepStatus.applied, result);
    }

    public static PlacementStepExecution skipped(PlacementStep step, PlacementResult result) {
        return completed(step, PlacementStepStatus.skipped, result);
    }

    public static PlacementStepExecution verified(PlacementStep step, ValidationReport diagnostics) {
        return new PlacementStepExecution(step, PlacementStepStatus.verified, Optional.empty(), diagnostics);
    }

    public static PlacementStepExecution failed(PlacementStep step, PlacementResult result) {
        return new PlacementStepExecution(step, PlacementStepStatus.failed, Optional.of(result), result.report());
    }

    public static PlacementStepExecution failed(PlacementStep step, ValidationReport diagnostics) {
        return new PlacementStepExecution(step, PlacementStepStatus.failed, Optional.empty(), diagnostics);
    }

    public static PlacementStepExecution blocked(PlacementStep step, ValidationReport diagnostics) {
        return new PlacementStepExecution(step, PlacementStepStatus.blocked, Optional.empty(), diagnostics);
    }

    public boolean terminal() {
        return status != PlacementStepStatus.pending;
    }

    public boolean executed() {
        return status == PlacementStepStatus.applied
                || status == PlacementStepStatus.skipped
                || status == PlacementStepStatus.verified
                || status == PlacementStepStatus.failed;
    }

    public boolean successful() {
        return status == PlacementStepStatus.applied
                || status == PlacementStepStatus.skipped
                || status == PlacementStepStatus.verified;
    }

    private static PlacementStepExecution completed(
            PlacementStep step,
            PlacementStepStatus status,
            PlacementResult result) {
        return new PlacementStepExecution(step, status, Optional.of(Objects.requireNonNull(result, "result")),
                result.report());
    }

    private static ValidationReport copyDiagnostics(ValidationReport source) {
        ValidationReport copy = ValidationReport.empty();
        source.diagnostics().forEach(copy::add);
        return copy;
    }
}
