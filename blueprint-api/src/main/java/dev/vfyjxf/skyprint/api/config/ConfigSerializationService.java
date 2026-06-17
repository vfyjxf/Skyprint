package dev.vfyjxf.skyprint.api.config;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

public final class ConfigSerializationService {
    private final List<ConfigSerializer> serializers;

    public ConfigSerializationService(List<ConfigSerializer> serializers) {
        Objects.requireNonNull(serializers, "serializers");
        this.serializers = List.copyOf(serializers);
        this.serializers.forEach(serializer -> Objects.requireNonNull(serializer, "serializer"));
    }

    public List<ConfigSerializer> serializers() {
        return serializers;
    }

    public Optional<ConfigSerializer> serializer(ResourceKey nodeType, int schemaVersion) {
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("Schema version must be positive");
        }
        Objects.requireNonNull(nodeType, "nodeType");
        return serializers.stream()
                .filter(serializer -> serializer.nodeType().equals(nodeType))
                .filter(serializer -> serializer.schemaVersion() == schemaVersion)
                .findFirst();
    }

    public ConfigSerializationResult normalize(ResourceKey nodeType, int schemaVersion, BlueprintData config) {
        return process(nodeType, schemaVersion, config, serializer -> serializer.normalize(config), "normalize");
    }

    public ConfigSerializationResult transform(
            ResourceKey nodeType,
            int schemaVersion,
            BlueprintData config,
            Transform transform) {
        Objects.requireNonNull(transform, "transform");
        return process(nodeType, schemaVersion, config, serializer -> serializer.transform(config, transform),
                "transform");
    }

    public ConfigSerializationResult validate(ResourceKey nodeType, int schemaVersion, BlueprintData config) {
        Objects.requireNonNull(config, "config");
        Optional<ConfigSerializer> serializer = serializer(nodeType, schemaVersion);
        if (serializer.isEmpty()) {
            return new ConfigSerializationResult(config, missingSerializerReport(nodeType, schemaVersion));
        }
        try {
            ValidationReport report = serializer.get().validate(config);
            if (report == null) {
                return new ConfigSerializationResult(config, report(error(
                        "config_serializer_failed",
                        "Config serializer returned null validation report for " + nodeType + " version "
                                + schemaVersion,
                        location(nodeType, schemaVersion))));
            }
            return new ConfigSerializationResult(config, report);
        } catch (RuntimeException exception) {
            return new ConfigSerializationResult(config, report(error(
                    "config_serializer_failed",
                    "Config serializer failed to validate " + nodeType + " version " + schemaVersion + ": "
                            + exception.getMessage(),
                    location(nodeType, schemaVersion))));
        }
    }

    private ConfigSerializationResult process(
            ResourceKey nodeType,
            int schemaVersion,
            BlueprintData config,
            SerializerOperation operation,
            String operationName) {
        Objects.requireNonNull(config, "config");
        Optional<ConfigSerializer> serializer = serializer(nodeType, schemaVersion);
        if (serializer.isEmpty()) {
            return new ConfigSerializationResult(config, missingSerializerReport(nodeType, schemaVersion));
        }
        try {
            BlueprintData processed = operation.apply(serializer.get());
            if (processed == null) {
                return new ConfigSerializationResult(config, report(error(
                        "config_serializer_failed",
                        "Config serializer returned null while trying to " + operationName + " "
                                + nodeType + " version " + schemaVersion,
                        location(nodeType, schemaVersion))));
            }
            return new ConfigSerializationResult(processed, serializer.get().validate(processed));
        } catch (RuntimeException exception) {
            return new ConfigSerializationResult(config, report(error(
                    "config_serializer_failed",
                    "Config serializer failed to " + operationName + " " + nodeType + " version " + schemaVersion
                            + ": " + exception.getMessage(),
                    location(nodeType, schemaVersion))));
        }
    }

    private static ValidationReport missingSerializerReport(ResourceKey nodeType, int schemaVersion) {
        return report(error(
                "missing_config_serializer",
                "No config serializer for " + nodeType + " version " + schemaVersion,
                location(nodeType, schemaVersion)));
    }

    private static ValidationReport report(Diagnostic diagnostic) {
        ValidationReport report = ValidationReport.empty();
        report.add(diagnostic);
        return report;
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }

    private static String location(ResourceKey nodeType, int schemaVersion) {
        return "config:" + nodeType + "#" + schemaVersion;
    }

    @FunctionalInterface
    private interface SerializerOperation {
        BlueprintData apply(ConfigSerializer serializer);
    }
}
