package dev.vfyjxf.skyprint.core.placement;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.graph.GraphResolver;
import dev.vfyjxf.skyprint.core.graph.ResolvedBlueprintGraph;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class PlacementPlanner {
    public static final String configureKey = "configure";
    public static final String placementRoundKey = "placementRound";
    public static final String configureRoundKey = "configureRound";
    public static final String configureDelayTicksKey = "configureDelayTicks";
    public static final String placementDependenciesKey = "placementDependencies";
    public static final String inferSupportBelowKey = "inferSupportBelow";

    public PlacementPlan plan(PlacementRequest request) {
        Objects.requireNonNull(request, "request");

        ValidationReport diagnostics = ValidationReport.empty();
        ResolvedBlueprintGraph graph;
        try {
            graph = new GraphResolver().resolve(request.document(), request.rootModuleId());
        } catch (IllegalArgumentException exception) {
            boolean unknownRoot = exception.getMessage() != null
                    && exception.getMessage().equals("Unknown module: " + request.rootModuleId());
            diagnostics.add(error(
                    unknownRoot ? "unknown_root_module" : "module_resolution_error",
                    exception.getMessage(),
                    "module:" + request.rootModuleId()));
            return new PlacementPlan(request, request.rootModuleId(), List.of(), diagnostics);
        }

        Map<String, BlueprintNode> byId = indexNodes(graph.nodes(), diagnostics);
        if (diagnostics.hasErrors()) {
            return new PlacementPlan(request, request.rootModuleId(), List.of(), diagnostics);
        }

        Map<String, List<String>> dependenciesById = planDependencies(byId, request);
        Set<String> invalidNodes = findDependencyProblems(byId, dependenciesById, diagnostics);

        List<PlacementStep> steps = new ArrayList<>();
        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        for (BlueprintNode node : graph.nodes()) {
            if (!invalidNodes.contains(node.id())) {
                visit(node, byId, dependenciesById, request, invalidNodes, visiting, visited, steps);
            }
        }
        return new PlacementPlan(request, request.rootModuleId(), steps, diagnostics);
    }

    private static Map<String, BlueprintNode> indexNodes(List<BlueprintNode> graphNodes, ValidationReport diagnostics) {
        Map<String, BlueprintNode> byId = new LinkedHashMap<>();
        for (BlueprintNode node : graphNodes) {
            if (byId.putIfAbsent(node.id(), node) != null) {
                diagnostics.add(error(
                        "duplicate_placement_node",
                        "Duplicate placement node id: " + node.id(),
                        "node:" + node.id()));
            }
        }
        return byId;
    }

    private static Map<String, List<String>> planDependencies(
            Map<String, BlueprintNode> byId,
            PlacementRequest request) {
        Map<String, List<String>> dependenciesById = new LinkedHashMap<>();
        Map<Vec3i, String> occupancy = new LinkedHashMap<>();
        for (BlueprintNode node : byId.values()) {
            occupancy.putIfAbsent(placementPosition(node, request), node.id());
        }

        for (BlueprintNode node : byId.values()) {
            List<String> dependencies = new ArrayList<>(node.dependsOn());
            if (inferSupportBelow(node)) {
                Vec3i position = placementPosition(node, request);
                String supportId = occupancy.get(new Vec3i(
                        position.x(),
                        position.y() - 1,
                        position.z()));
                if (supportId != null && !supportId.equals(node.id()) && !dependencies.contains(supportId)) {
                    dependencies.add(supportId);
                }
            }
            dependenciesById.put(node.id(), List.copyOf(dependencies));
        }
        return dependenciesById;
    }

    private static boolean inferSupportBelow(BlueprintNode node) {
        if (!node.config().isObject()
                || !node.config().has(placementDependenciesKey)) {
            return true;
        }
        BlueprintData placementDependencies = node.config().required(placementDependenciesKey);
        if (!placementDependencies.isObject()
                || !placementDependencies.has(inferSupportBelowKey)) {
            return true;
        }
        return placementDependencies.required(inferSupportBelowKey).asBoolean();
    }

    private static Set<String> findDependencyProblems(
            Map<String, BlueprintNode> byId,
            Map<String, List<String>> dependenciesById,
            ValidationReport diagnostics) {
        Set<String> invalidNodes = new HashSet<>();
        for (BlueprintNode node : byId.values()) {
            for (String dependencyId : dependenciesById.getOrDefault(node.id(), List.of())) {
                if (!byId.containsKey(dependencyId)) {
                    invalidNodes.add(node.id());
                    diagnostics.add(error(
                            "missing_placement_dependency",
                            "Missing placement dependency " + dependencyId + " for " + node.id(),
                            "node:" + node.id()));
                }
            }
        }

        Set<String> visiting = new HashSet<>();
        Set<String> visited = new HashSet<>();
        for (BlueprintNode node : byId.values()) {
            detectCycle(node, byId, dependenciesById, visiting, visited, invalidNodes, diagnostics);
        }
        expandInvalidDependents(byId, dependenciesById, invalidNodes);
        return invalidNodes;
    }

    private static void detectCycle(
            BlueprintNode node,
            Map<String, BlueprintNode> byId,
            Map<String, List<String>> dependenciesById,
            Set<String> visiting,
            Set<String> visited,
            Set<String> invalidNodes,
            ValidationReport diagnostics) {
        if (visited.contains(node.id()) || invalidNodes.contains(node.id())) {
            return;
        }
        if (!visiting.add(node.id())) {
            invalidNodes.addAll(visiting);
            diagnostics.add(error(
                    "cyclic_placement_dependency",
                    "Cyclic placement dependency at node " + node.id(),
                    "node:" + node.id()));
            return;
        }
        for (String dependencyId : dependenciesById.getOrDefault(node.id(), List.of())) {
            BlueprintNode dependency = byId.get(dependencyId);
            if (dependency != null) {
                detectCycle(dependency, byId, dependenciesById, visiting, visited, invalidNodes, diagnostics);
            }
        }
        visiting.remove(node.id());
        visited.add(node.id());
    }

    private static void expandInvalidDependents(
            Map<String, BlueprintNode> byId,
            Map<String, List<String>> dependenciesById,
            Set<String> invalidNodes) {
        boolean changed;
        do {
            changed = false;
            for (BlueprintNode node : byId.values()) {
                if (invalidNodes.contains(node.id())) {
                    continue;
                }
                for (String dependencyId : dependenciesById.getOrDefault(node.id(), List.of())) {
                    if (invalidNodes.contains(dependencyId)) {
                        invalidNodes.add(node.id());
                        changed = true;
                        break;
                    }
                }
            }
        } while (changed);
    }

    private void visit(
            BlueprintNode node,
            Map<String, BlueprintNode> nodes,
            Map<String, List<String>> dependenciesById,
            PlacementRequest request,
            Set<String> invalidNodes,
            Set<String> visiting,
            Set<String> visited,
            List<PlacementStep> steps) {
        if (visited.contains(node.id())) {
            return;
        }
        if (!visiting.add(node.id())) {
            return;
        }
        for (String dependencyId : dependenciesById.getOrDefault(node.id(), List.of())) {
            BlueprintNode dependency = nodes.get(dependencyId);
            if (dependency != null && !invalidNodes.contains(dependency.id())) {
                visit(dependency, nodes, dependenciesById, request, invalidNodes, visiting, visited, steps);
            }
        }
        visiting.remove(node.id());
        visited.add(node.id());
        addSteps(node, dependenciesById.getOrDefault(node.id(), List.of()), request, steps);
    }

    private static void addSteps(
            BlueprintNode node,
            List<String> dependencies,
            PlacementRequest request,
            List<PlacementStep> steps) {
        Vec3i position = placementPosition(node, request);
        Transform transform = stepTransform(node, request, position);
        List<String> placeDependencies = dependencies.stream()
                .map(dependencyId -> dependencyId + "#verify")
                .toList();
        int placementRound = placementRound(node);

        PlacementStep place = new PlacementStep(
                node.id() + "#place",
                PlacementStepType.placeNode,
                PlacementPhase.place,
                node.id(),
                node.nodeType(),
                position,
                transform,
                node.placementStrategy(),
                node.position().y(),
                placementRound,
                0,
                placeDependencies);
        steps.add(place);

        String previousStepId = place.id();
        if (hasConfiguration(node)) {
            PlacementStep configure = new PlacementStep(
                    configureStepId(node),
                    PlacementStepType.configureNode,
                    PlacementPhase.configure,
                    node.id(),
                    node.nodeType(),
                    position,
                    transform,
                    node.placementStrategy(),
                    node.position().y(),
                    configureRound(node, placementRound),
                    configureDelayTicks(node),
                    List.of(previousStepId));
            steps.add(configure);
            previousStepId = configure.id();
        }

        steps.add(new PlacementStep(
                node.id() + "#verify",
                PlacementStepType.verifyNode,
                PlacementPhase.verify,
                node.id(),
                node.nodeType(),
                position,
                transform,
                node.placementStrategy(),
                node.position().y(),
                List.of(previousStepId)));
    }

    private static boolean hasConfiguration(BlueprintNode node) {
        return node.config().isObject() && node.config().has(configureKey);
    }

    private static Vec3i placementPosition(BlueprintNode node, PlacementRequest request) {
        Vec3i layerAdjustedNodePosition = node.position().add(new Vec3i(
                0,
                request.layerOffsetFor(node.position().y()),
                0));
        return request.anchor().add(request.transform().apply(layerAdjustedNodePosition));
    }

    private static Transform stepTransform(BlueprintNode node, PlacementRequest request, Vec3i position) {
        return new Transform(
                position,
                request.transform().rotation(),
                request.transform().mirror()).then(
                        new Transform(
                                new Vec3i(0, 0, 0),
                                node.localTransform().rotation(),
                                node.localTransform().mirror()));
    }

    private static String configureStepId(BlueprintNode node) {
        int round = configureRound(node, placementRound(node));
        return node.id() + "#configure" + (round == 0 ? "" : "@" + round);
    }

    private static int placementRound(BlueprintNode node) {
        if (node.config().isObject() && node.config().has(placementRoundKey)) {
            return optionalNonNegativeInt(node, placementRoundKey);
        }
        return inferredPlacementRound(node);
    }

    private static int configureRound(BlueprintNode node, int placementRound) {
        if (node.config().isObject() && node.config().has(configureRoundKey)) {
            return Math.max(placementRound, optionalNonNegativeInt(node, configureRoundKey));
        }
        return placementRound;
    }

    private static int configureDelayTicks(BlueprintNode node) {
        if (!node.config().isObject()) {
            return 0;
        }
        return optionalNonNegativeInt(node, configureDelayTicksKey);
    }

    private static int optionalNonNegativeInt(BlueprintNode node, String field) {
        if (!node.config().has(field)) {
            return 0;
        }
        int value = node.config().required(field).asInt();
        if (value < 0) {
            throw new IllegalArgumentException("Node " + node.id() + " has negative " + field);
        }
        return value;
    }

    private static int inferredPlacementRound(BlueprintNode node) {
        if (!node.config().isObject() || !node.config().has("state")) {
            return 0;
        }
        String state = node.config().required("state").asText();
        String block = blockId(state);
        if (state.contains("waterlogged=true")
                || block.equals("minecraft:water")
                || block.equals("minecraft:lava")
                || block.equals("minecraft:redstone_wire")
                || block.equals("minecraft:rail")
                || block.equals("minecraft:powered_rail")
                || block.equals("minecraft:detector_rail")
                || block.equals("minecraft:activator_rail")
                || block.endsWith("_carpet")
                || block.endsWith(":lantern")
                || block.endsWith("_lantern")
                || block.endsWith(":torch")
                || block.endsWith("_torch")) {
            return 1;
        }
        return 0;
    }

    private static String blockId(String state) {
        int propertiesStart = state.indexOf('[');
        return propertiesStart < 0 ? state : state.substring(0, propertiesStart);
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
