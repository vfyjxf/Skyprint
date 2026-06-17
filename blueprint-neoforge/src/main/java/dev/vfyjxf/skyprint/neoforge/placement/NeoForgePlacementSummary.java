package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.execution.PlacementSessionSnapshot;
import dev.vfyjxf.skyprint.api.execution.PlacementStepExecution;
import dev.vfyjxf.skyprint.api.execution.PlacementStepStatus;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.ArrayList;
import java.util.List;

public record NeoForgePlacementSummary(
        int applied,
        int skipped,
        int verified,
        int failed,
        int blocked,
        String message) {
    public static NeoForgePlacementSummary from(PlacementSessionSnapshot snapshot) {
        return from(snapshot, ValidationReport.empty());
    }

    public static NeoForgePlacementSummary from(
            PlacementSessionSnapshot snapshot,
            ValidationReport extraDiagnostics) {
        int applied = count(snapshot, PlacementStepStatus.applied);
        int skipped = count(snapshot, PlacementStepStatus.skipped);
        int verified = count(snapshot, PlacementStepStatus.verified);
        int failed = count(snapshot, PlacementStepStatus.failed);
        int blocked = count(snapshot, PlacementStepStatus.blocked);
        List<Diagnostic> diagnostics = new ArrayList<>(snapshot.diagnostics().diagnostics());
        diagnostics.addAll(extraDiagnostics.diagnostics());
        String message = diagnostics.stream()
                .filter(diagnostic -> diagnostic.severity() == DiagnosticSeverity.error)
                .findFirst()
                .map(diagnostic -> formatError(diagnostic, applied, skipped, verified, failed, blocked))
                .orElseGet(() -> "Applied " + applied + " placement steps, verified " + verified);
        return new NeoForgePlacementSummary(applied, skipped, verified, failed, blocked, message);
    }

    public static NeoForgePlacementSummary preflight(int checkedSteps, ValidationReport diagnostics) {
        boolean failed = diagnostics.hasErrors();
        String message = diagnostics.diagnostics().stream()
                .filter(diagnostic -> diagnostic.severity() == DiagnosticSeverity.error)
                .findFirst()
                .map(diagnostic -> formatError(diagnostic, 0, 0, 0, 1, 0))
                .orElse("Preflight passed for " + checkedSteps + " placement steps");
        return new NeoForgePlacementSummary(0, 0, 0, failed ? 1 : 0, 0, message);
    }

    public boolean successful() {
        return failed == 0 && blocked == 0;
    }

    private static int count(PlacementSessionSnapshot snapshot, PlacementStepStatus status) {
        return (int) snapshot.steps().stream()
                .map(PlacementStepExecution::status)
                .filter(status::equals)
                .count();
    }

    private static String formatError(
            Diagnostic diagnostic,
            int applied,
            int skipped,
            int verified,
            int failed,
            int blocked) {
        return "[" + diagnostic.code() + "] " + diagnostic.message()
                + (diagnostic.location().isBlank() ? "" : " @ " + diagnostic.location())
                + " (applied=" + applied
                + ", skipped=" + skipped
                + ", verified=" + verified
                + ", failed=" + failed
                + ", blocked=" + blocked
                + ")";
    }
}
