package dev.vfyjxf.skyprint.core.validation;

import java.util.ArrayList;
import java.util.List;

public final class ValidationReport {
    private final List<Diagnostic> diagnostics = new ArrayList<>();

    public static ValidationReport empty() {
        return new ValidationReport();
    }

    public void add(Diagnostic diagnostic) {
        if (diagnostic == null) {
            throw new IllegalArgumentException("Diagnostic must not be null");
        }
        diagnostics.add(diagnostic);
    }

    public List<Diagnostic> diagnostics() {
        return List.copyOf(diagnostics);
    }

    public boolean hasErrors() {
        return diagnostics.stream().anyMatch(diagnostic -> diagnostic.severity() == DiagnosticSeverity.error);
    }
}
