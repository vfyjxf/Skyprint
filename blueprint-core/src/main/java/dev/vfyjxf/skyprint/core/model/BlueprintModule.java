package dev.vfyjxf.skyprint.core.model;

import java.util.List;
import java.util.Map;

public record BlueprintModule(
        String id,
        String name,
        List<BlueprintNode> nodes,
        List<BlueprintPort> ports,
        List<ModuleInstance> instances,
        Map<String, String> parameters) {
    public BlueprintModule {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Module id must not be blank");
        }
        name = name == null || name.isBlank() ? id : name;
        nodes = List.copyOf(nodes == null ? List.of() : nodes);
        ports = List.copyOf(ports == null ? List.of() : ports);
        instances = List.copyOf(instances == null ? List.of() : instances);
        parameters = Map.copyOf(parameters == null ? Map.of() : parameters);
    }
}
