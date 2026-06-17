package dev.vfyjxf.skyprint.neoforge.configuration;

import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.Objects;

public record ConfigurationResult(
        boolean applied,
        String action,
        ValidationReport report) {
    public ConfigurationResult {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(report, "report");
    }

    public static ConfigurationResult applied(String action) {
        return new ConfigurationResult(true, action, ValidationReport.empty());
    }

    public static ConfigurationResult skipped(String action) {
        return new ConfigurationResult(false, action, ValidationReport.empty());
    }

    public static ConfigurationResult failed(ValidationReport report) {
        return new ConfigurationResult(false, "failed", report);
    }
}
