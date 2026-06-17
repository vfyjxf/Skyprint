package dev.vfyjxf.skyprint.core.validation;

public record Diagnostic(
        DiagnosticSeverity severity,
        String code,
        String message,
        String location) {
    public Diagnostic {
        if (severity == null) {
            throw new IllegalArgumentException("Diagnostic severity must not be null");
        }
        if (code == null || code.isBlank()) {
            throw new IllegalArgumentException("Diagnostic code must not be blank");
        }
        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException("Diagnostic message must not be blank");
        }
        location = location == null || location.isBlank() ? "" : location;
    }
}
