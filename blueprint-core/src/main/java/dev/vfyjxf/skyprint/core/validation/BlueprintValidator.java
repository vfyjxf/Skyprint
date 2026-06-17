package dev.vfyjxf.skyprint.core.validation;

import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.BlueprintPort;
import dev.vfyjxf.skyprint.core.model.ModuleInstance;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public final class BlueprintValidator {
    public ValidationReport validateStructure(BlueprintDocument document) {
        if (document == null) {
            throw new IllegalArgumentException("Document must not be null");
        }
        ValidationReport report = ValidationReport.empty();
        Set<String> moduleIds = document.modules().stream().map(BlueprintModule::id).collect(Collectors.toSet());
        Set<String> seen = new HashSet<>();
        for (BlueprintModule module : document.modules()) {
            if (!seen.add(module.id())) {
                report.add(error("duplicate_module", "Duplicate module id: " + module.id(), "module:" + module.id()));
            }
            validateModuleReferences(module, moduleIds, report);
            validateModuleContents(module, report);
        }
        return report;
    }

    private void validateModuleReferences(BlueprintModule module, Set<String> moduleIds, ValidationReport report) {
        for (ModuleInstance instance : module.instances()) {
            if (!moduleIds.contains(instance.moduleId())) {
                report.add(error(
                        "missing_module",
                        "Module instance " + instance.id() + " references missing module " + instance.moduleId(),
                        "module:" + module.id() + "/instance:" + instance.id()));
            }
        }
    }

    private void validateModuleContents(BlueprintModule module, ValidationReport report) {
        Map<String, BlueprintNode> nodes = new LinkedHashMap<>();
        for (BlueprintNode node : module.nodes()) {
            if (nodes.putIfAbsent(node.id(), node) != null) {
                report.add(error(
                        "duplicate_node",
                        "Duplicate node id " + node.id() + " in module " + module.id(),
                        "module:" + module.id() + "/node:" + node.id()));
            }
        }

        Set<String> ports = new HashSet<>();
        for (BlueprintPort port : module.ports()) {
            if (!ports.add(port.id())) {
                report.add(error(
                        "duplicate_port",
                        "Duplicate port id " + port.id() + " in module " + module.id(),
                        "module:" + module.id() + "/port:" + port.id()));
            }
        }

        Set<String> instances = new HashSet<>();
        for (ModuleInstance instance : module.instances()) {
            if (!instances.add(instance.id())) {
                report.add(error(
                        "duplicate_module_instance",
                        "Duplicate module instance id " + instance.id() + " in module " + module.id(),
                        "module:" + module.id() + "/instance:" + instance.id()));
            }
        }

        validateNodeDependencies(module, nodes, report);
    }

    private void validateNodeDependencies(
            BlueprintModule module,
            Map<String, BlueprintNode> nodes,
            ValidationReport report) {
        for (BlueprintNode node : nodes.values()) {
            for (String dependencyId : node.dependsOn()) {
                if (!nodes.containsKey(dependencyId)) {
                    report.add(error(
                            "missing_node_dependency",
                            "Node " + node.id() + " depends on missing node " + dependencyId,
                            "module:" + module.id() + "/node:" + node.id()));
                }
            }
        }

        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        Set<String> reported = new HashSet<>();
        for (BlueprintNode node : nodes.values()) {
            detectNodeCycle(module, node, nodes, visiting, visited, reported, report);
        }
    }

    private void detectNodeCycle(
            BlueprintModule module,
            BlueprintNode node,
            Map<String, BlueprintNode> nodes,
            Set<String> visiting,
            Set<String> visited,
            Set<String> reported,
            ValidationReport report) {
        if (visited.contains(node.id())) {
            return;
        }
        if (!visiting.add(node.id())) {
            if (reported.add(node.id())) {
                report.add(error(
                        "cyclic_node_dependency",
                        "Cyclic node dependency involving " + node.id(),
                        "module:" + module.id() + "/node:" + node.id()));
            }
            return;
        }
        for (String dependencyId : node.dependsOn()) {
            BlueprintNode dependency = nodes.get(dependencyId);
            if (dependency != null) {
                detectNodeCycle(module, dependency, nodes, visiting, visited, reported, report);
            }
        }
        visiting.remove(node.id());
        visited.add(node.id());
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
