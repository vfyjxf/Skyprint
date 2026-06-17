package dev.vfyjxf.skyprint.api.capture;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.BlueprintPort;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record CaptureResult(
        List<BlueprintNode> nodes,
        List<BlueprintPort> ports,
        ValidationReport report,
        Map<String, BlueprintData> metadata) {
    public CaptureResult {
        nodes = List.copyOf(Objects.requireNonNull(nodes, "nodes"));
        ports = List.copyOf(Objects.requireNonNull(ports, "ports"));
        Objects.requireNonNull(report, "report");
        metadata = Map.copyOf(metadata == null ? Map.of() : metadata);
        metadata.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Capture result metadata key must not be blank");
            }
            Objects.requireNonNull(value, "metadata value");
        });
    }

    public static CaptureResult captured(
            List<BlueprintNode> nodes,
            List<BlueprintPort> ports,
            ValidationReport report,
            Map<String, BlueprintData> metadata) {
        return new CaptureResult(nodes, ports, report, metadata);
    }

    public static CaptureResult empty(ValidationReport report) {
        return new CaptureResult(List.of(), List.of(), report, Map.of());
    }

    public boolean isEmpty() {
        return nodes.isEmpty() && ports.isEmpty();
    }
}
