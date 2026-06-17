package dev.vfyjxf.skyprint.core.graph;

import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.BlueprintPort;

import java.util.List;

public record ResolvedBlueprintGraph(String rootModuleId, List<BlueprintNode> nodes, List<BlueprintPort> ports) {
    public ResolvedBlueprintGraph {
        nodes = List.copyOf(nodes);
        ports = List.copyOf(ports);
    }
}
