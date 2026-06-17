package dev.vfyjxf.skyprint.core.model;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.math.Transform;

import java.util.Map;
import java.util.Objects;

public record ModuleInstance(
        String id,
        String moduleId,
        Transform transform,
        Map<String, BlueprintData> parameterBindings,
        Map<String, String> portConnections) {
    public ModuleInstance {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Module instance id must not be blank");
        }
        if (moduleId == null || moduleId.isBlank()) {
            throw new IllegalArgumentException("Referenced module id must not be blank");
        }
        transform = Objects.requireNonNullElse(transform, Transform.identity);
        parameterBindings = Map.copyOf(parameterBindings == null ? Map.of() : parameterBindings);
        portConnections = Map.copyOf(portConnections == null ? Map.of() : portConnections);
    }
}
