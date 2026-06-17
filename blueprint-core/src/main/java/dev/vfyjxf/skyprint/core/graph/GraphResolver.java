package dev.vfyjxf.skyprint.core.graph;

import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.BlueprintPort;
import dev.vfyjxf.skyprint.core.model.ModuleInstance;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

public final class GraphResolver {
    public ResolvedBlueprintGraph resolve(BlueprintDocument document, String rootModuleId) {
        if (document == null) {
            throw new IllegalArgumentException("Document must not be null");
        }
        if (rootModuleId == null || rootModuleId.isBlank()) {
            throw new IllegalArgumentException("Root module id must not be blank");
        }
        List<BlueprintNode> nodes = new ArrayList<>();
        List<BlueprintPort> ports = new ArrayList<>();
        expand(document, document.module(rootModuleId), "", Transform.identity, nodes, ports, new HashSet<>());
        return new ResolvedBlueprintGraph(rootModuleId, nodes, ports);
    }

    private void expand(
            BlueprintDocument document,
            BlueprintModule module,
            String prefix,
            Transform accumulatedTransform,
            List<BlueprintNode> nodes,
            List<BlueprintPort> ports,
            Set<String> stack) {
        if (!stack.add(module.id())) {
            throw new IllegalArgumentException("Cyclic module reference involving " + module.id());
        }
        for (BlueprintNode node : module.nodes()) {
            Transform nodeTransform = accumulatedTransform.then(node.localTransform());
            nodes.add(new BlueprintNode(
                    prefix + node.id(),
                    node.nodeType(),
                    accumulatedTransform.apply(node.position()),
                    new Transform(new Vec3i(0, 0, 0), nodeTransform.rotation(), nodeTransform.mirror()),
                    node.config(),
                    node.tags(),
                    node.placementStrategy(),
                    prefixDependencies(prefix, node.dependsOn())));
        }
        for (BlueprintPort port : module.ports()) {
            ports.add(new BlueprintPort(
                    prefix + port.id(),
                    port.type(),
                    accumulatedTransform.apply(port.position()),
                    accumulatedTransform.apply(port.direction()),
                    port.tags(),
                    port.config()));
        }
        for (ModuleInstance instance : module.instances()) {
            BlueprintModule child = document.module(instance.moduleId());
            expand(
                    document,
                    child,
                    prefix + instance.id() + "/",
                    accumulatedTransform.then(instance.transform()),
                    nodes,
                    ports,
                    stack);
        }
        stack.remove(module.id());
    }

    private static List<String> prefixDependencies(String prefix, List<String> dependsOn) {
        Objects.requireNonNull(dependsOn, "dependsOn");
        return dependsOn.stream()
                .map(dependency -> prefix + dependency)
                .toList();
    }
}
