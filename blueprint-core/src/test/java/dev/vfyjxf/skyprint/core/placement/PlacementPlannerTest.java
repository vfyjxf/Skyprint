package dev.vfyjxf.skyprint.core.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Direction;
import dev.vfyjxf.skyprint.core.math.Mirror;
import dev.vfyjxf.skyprint.core.math.Rotation;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.ModuleInstance;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class PlacementPlannerTest {
    @Test
    void requestDefaultsTransformAndMode() {
        PlacementRequest request = new PlacementRequest(
                document(node("machine", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of())),
                "root",
                new Vec3i(10, 64, 10),
                null,
                null);

        assertEquals(Transform.identity, request.transform());
        assertEquals(PlacementExecutionMode.preview, request.mode());
    }

    @Test
    void requestRejectsInvalidInputs() {
        BlueprintDocument document = document(
                node("machine", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of()));

        assertThrows(NullPointerException.class, () -> new PlacementRequest(null, "root", new Vec3i(0, 0, 0),
                Transform.identity, PlacementExecutionMode.preview));
        assertThrows(IllegalArgumentException.class, () -> new PlacementRequest(document, " ", new Vec3i(0, 0, 0),
                Transform.identity, PlacementExecutionMode.preview));
        assertThrows(NullPointerException.class,
                () -> new PlacementRequest(document, "root", null, Transform.identity, PlacementExecutionMode.preview));
        assertThrows(NullPointerException.class, () -> new PlacementPlanner().plan(null));
    }

    @Test
    void stepCarriesTypePhaseNodeTypeTransformAndStepDependencies() {
        PlacementStep step = new PlacementStep(
                "machine#place",
                PlacementStepType.placeNode,
                PlacementPhase.place,
                "machine",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(1, 2, 3),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                4,
                2,
                1,
                List.of("support#verify"));

        assertEquals("machine#place", step.id());
        assertEquals(PlacementStepType.placeNode, step.type());
        assertEquals(PlacementPhase.place, step.phase());
        assertEquals("machine", step.nodeId());
        assertEquals(ResourceKey.parse("blueprint:block"), step.nodeType());
        assertEquals(4, step.sourceLayer());
        assertEquals(2, step.round());
        assertEquals(1, step.minDelayTicks());
        assertEquals(List.of("support#verify"), step.dependsOn());
        assertThrows(UnsupportedOperationException.class, () -> step.dependsOn().add("other#verify"));
    }

    @Test
    void planCarriesRequestDiagnosticsAndFiltersStepsByNode() {
        PlacementRequest request = request(
                document(node("machine", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of())));
        PlacementStep place = step("machine#place", PlacementStepType.placeNode, PlacementPhase.place, "machine",
                List.of());
        PlacementStep verify = step("machine#verify", PlacementStepType.verifyNode, PlacementPhase.verify, "machine",
                List.of("machine#place"));
        PlacementPlan plan = new PlacementPlan(request, "root", List.of(place, verify), ValidationReport.empty());

        assertEquals(request, plan.request());
        assertEquals("root", plan.rootModuleId());
        assertEquals(List.of(place, verify), plan.stepsForNode("machine"));
        assertTrue(plan.diagnostics().diagnostics().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> plan.steps().add(place));
        assertThrows(IllegalArgumentException.class, () -> plan.stepsForNode(" "));
    }

    @Test
    void plannerAppliesRequestTransformAndAnchorToNestedModules() {
        BlueprintNode child = node(
                "machine",
                new Vec3i(1, 0, 2),
                BlueprintData.emptyObject(),
                List.of());
        BlueprintModule leaf = new BlueprintModule("leaf", "Leaf", List.of(child), List.of(), List.of(), Map.of());
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(new ModuleInstance(
                        "line",
                        "leaf",
                        new Transform(new Vec3i(0, 0, 5), Rotation.none, Mirror.none),
                        Map.of(),
                        Map.of())),
                Map.of());
        PlacementRequest request = new PlacementRequest(
                new BlueprintDocument(
                        ResourceKey.parse("blueprint:nested"),
                        "Nested",
                        "1",
                        "1.21.1",
                        "0.1.0",
                        List.of(root, leaf),
                        Map.of()),
                "root",
                new Vec3i(10, 64, 10),
                new Transform(new Vec3i(0, 0, 0), Rotation.clockwise90, Mirror.none),
                PlacementExecutionMode.guided);

        PlacementPlan plan = new PlacementPlanner().plan(request);

        assertTrue(plan.diagnostics().diagnostics().isEmpty());
        PlacementStep place = plan.stepsForNode("line/machine").stream()
                .filter(step -> step.type() == PlacementStepType.placeNode)
                .findFirst()
                .orElseThrow();
        assertEquals(new Vec3i(3, 64, 11), place.position());
        assertEquals(PlacementExecutionMode.guided, plan.request().mode());
    }

    @Test
    void plannerCombinesRequestModuleAndNodeTransformsInStepTransform() {
        BlueprintNode child = new BlueprintNode(
                "machine",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(1, 0, 0),
                new Transform(new Vec3i(0, 0, 0), Rotation.counterclockwise90, Mirror.none),
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.requireEmpty,
                List.of());
        BlueprintModule leaf = new BlueprintModule("leaf", "Leaf", List.of(child), List.of(), List.of(), Map.of());
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(new ModuleInstance(
                        "line",
                        "leaf",
                        new Transform(new Vec3i(0, 0, 0), Rotation.clockwise90, Mirror.none),
                        Map.of(),
                        Map.of())),
                Map.of());
        PlacementRequest request = new PlacementRequest(
                new BlueprintDocument(
                        ResourceKey.parse("blueprint:transforms"),
                        "Transforms",
                        "1",
                        "1.21.1",
                        "0.1.0",
                        List.of(root, leaf),
                        Map.of()),
                "root",
                new Vec3i(10, 64, 10),
                new Transform(new Vec3i(0, 0, 0), Rotation.clockwise90, Mirror.none),
                PlacementExecutionMode.preview);

        PlacementStep place = new PlacementPlanner().plan(request).stepsForNode("line/machine").stream()
                .filter(step -> step.type() == PlacementStepType.placeNode)
                .findFirst()
                .orElseThrow();

        assertEquals(place.position(), place.transform().translation());
        assertEquals(Direction.east, place.transform().apply(Direction.north));
    }

    @Test
    void plannerGeneratesPlaceConfigureAndVerifyStepsWithStrictOrdering() {
        BlueprintNode support = node("support", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of());
        BlueprintNode machine = node(
                "machine",
                new Vec3i(1, 0, 0),
                BlueprintData.object(Map.of(
                        PlacementPlanner.configureKey,
                        BlueprintData.object(Map.of("recipe", BlueprintData.string("gear"))))),
                List.of("support"));

        PlacementPlan plan = new PlacementPlanner().plan(request(document(machine, support)));

        assertOrder(plan, "support#place", "support#verify");
        assertOrder(plan, "support#verify", "machine#place");
        assertOrder(plan, "machine#place", "machine#configure");
        assertOrder(plan, "machine#configure", "machine#verify");
        assertEquals(3, plan.stepsForNode("machine").size());
    }

    @Test
    void plannerAppliesPerLayerOffsetsBeforePlacement() {
        BlueprintNode bottom = node("bottom", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of());
        BlueprintNode top = node("top", new Vec3i(0, 2, 0), BlueprintData.emptyObject(), List.of());
        PlacementRequest request = new PlacementRequest(
                document(bottom, top),
                "root",
                new Vec3i(10, 64, 10),
                Transform.identity,
                PlacementExecutionMode.preview,
                Map.of(2, -1));

        PlacementPlan plan = new PlacementPlanner().plan(request);

        PlacementStep bottomPlace = plan.stepsForNode("bottom").stream()
                .filter(step -> step.type() == PlacementStepType.placeNode)
                .findFirst()
                .orElseThrow();
        PlacementStep topPlace = plan.stepsForNode("top").stream()
                .filter(step -> step.type() == PlacementStepType.placeNode)
                .findFirst()
                .orElseThrow();
        assertEquals(new Vec3i(10, 64, 10), bottomPlace.position());
        assertEquals(new Vec3i(10, 65, 10), topPlace.position());
        assertEquals(0, bottomPlace.sourceLayer());
        assertEquals(2, topPlace.sourceLayer());
    }

    @Test
    void plannerInfersSupportBelowDependenciesFromFinalPlacementPositions() {
        BlueprintNode redstone = node(
                "redstone",
                new Vec3i(0, 1, 0),
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:redstone_wire[power=0]"))),
                List.of());
        BlueprintNode support = node(
                "support",
                new Vec3i(0, 2, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                List.of());
        PlacementRequest request = new PlacementRequest(
                document(redstone, support),
                "root",
                new Vec3i(10, 64, 10),
                Transform.identity,
                PlacementExecutionMode.preview,
                Map.of(2, -2));

        PlacementPlan plan = new PlacementPlanner().plan(request);

        assertTrue(plan.diagnostics().diagnostics().isEmpty());
        assertOrder(plan, "support#verify", "redstone#place");
        assertEquals(List.of("support#verify"), placeStep(plan, "redstone").dependsOn());
    }

    @Test
    void plannerAllowsNodesToOptOutOfInferredSupportDependencies() {
        BlueprintNode upper = node(
                "upper",
                new Vec3i(0, 1, 0),
                BlueprintData.object(Map.of(
                        PlacementPlanner.placementDependenciesKey,
                        BlueprintData.object(Map.of(
                                PlacementPlanner.inferSupportBelowKey,
                                BlueprintData.bool(false))))),
                List.of());
        BlueprintNode lower = node("lower", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of());

        PlacementPlan plan = new PlacementPlanner().plan(request(document(upper, lower)));

        assertTrue(plan.diagnostics().diagnostics().isEmpty());
        assertTrue(placeStep(plan, "upper").dependsOn().isEmpty());
        assertOrder(plan, "upper#place", "lower#place");
    }

    @Test
    void plannerKeepsSourceLayerStableAfterRotationAndLayerOffsets() {
        BlueprintNode lower = node("lower", new Vec3i(1, 0, 0), BlueprintData.emptyObject(), List.of());
        BlueprintNode upper = node("upper", new Vec3i(1, 2, 0), BlueprintData.emptyObject(), List.of());
        PlacementRequest request = new PlacementRequest(
                document(lower, upper),
                "root",
                new Vec3i(10, 64, 10),
                new Transform(new Vec3i(0, 0, 0), Rotation.clockwise90, Mirror.frontBack),
                PlacementExecutionMode.preview,
                Map.of(2, -1));

        PlacementPlan plan = new PlacementPlanner().plan(request);

        PlacementStep lowerPlace = plan.stepsForNode("lower").stream()
                .filter(step -> step.type() == PlacementStepType.placeNode)
                .findFirst()
                .orElseThrow();
        PlacementStep upperPlace = plan.stepsForNode("upper").stream()
                .filter(step -> step.type() == PlacementStepType.placeNode)
                .findFirst()
                .orElseThrow();
        assertEquals(0, lowerPlace.sourceLayer());
        assertEquals(2, upperPlace.sourceLayer());
        assertEquals(new Vec3i(10, 65, 11), upperPlace.position());
    }

    @Test
    void plannerTreatsOnlyExplicitConfigureConfigAsConfigurationWork() {
        BlueprintNode marker = node("marker", new Vec3i(0, 0, 0), BlueprintData.string("configured"), List.of());
        BlueprintNode recipe = node(
                "recipe",
                new Vec3i(1, 0, 0),
                BlueprintData.object(Map.of("recipe", BlueprintData.string("gear"))),
                List.of());
        BlueprintNode configured = node(
                "configured",
                new Vec3i(2, 0, 0),
                BlueprintData.object(Map.of(
                        PlacementPlanner.configureKey,
                        BlueprintData.object(Map.of()),
                        PlacementPlanner.configureRoundKey,
                        BlueprintData.integer(2),
                        PlacementPlanner.configureDelayTicksKey,
                        BlueprintData.integer(1))),
                List.of());

        PlacementPlan plan = new PlacementPlanner().plan(request(document(marker, recipe, configured)));

        assertTrue(
                plan.stepsForNode("marker").stream().noneMatch(step -> step.type() == PlacementStepType.configureNode));
        assertTrue(
                plan.stepsForNode("recipe").stream().noneMatch(step -> step.type() == PlacementStepType.configureNode));
        PlacementStep configure = plan.stepsForNode("configured").stream()
                .filter(step -> step.type() == PlacementStepType.configureNode)
                .findFirst()
                .orElseThrow();
        assertEquals(2, configure.round());
        assertEquals(1, configure.minDelayTicks());
        assertEquals("configured#configure@2", configure.id());
    }

    @Test
    void plannerAssignsLaterRoundsToFluidWaterloggedAndFragileSurfaceStates() {
        BlueprintNode support = node(
                "support",
                new Vec3i(0, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                List.of());
        BlueprintNode redstone = node(
                "redstone",
                new Vec3i(0, 1, 0),
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:redstone_wire[power=0]"))),
                List.of());
        BlueprintNode rail = node(
                "rail",
                new Vec3i(1, 1, 0),
                BlueprintData.object(Map.of("state", BlueprintData.string(
                        "minecraft:rail[shape=east_west,waterlogged=false]"))),
                List.of());
        BlueprintNode waterlogged = node(
                "waterlogged",
                new Vec3i(2, 1, 0),
                BlueprintData.object(Map.of("state", BlueprintData.string(
                        "minecraft:oak_slab[type=bottom,waterlogged=true]"))),
                List.of());
        BlueprintNode explicit = node(
                "explicit",
                new Vec3i(3, 1, 0),
                BlueprintData.object(Map.of(
                        "state",
                        BlueprintData.string("minecraft:white_carpet"),
                        PlacementPlanner.placementRoundKey,
                        BlueprintData.integer(3),
                        PlacementPlanner.configureKey,
                        BlueprintData.emptyObject())),
                List.of());

        PlacementPlan plan = new PlacementPlanner().plan(request(document(
                support,
                redstone,
                rail,
                waterlogged,
                explicit)));

        assertEquals(0, placeStep(plan, "support").round());
        assertEquals(1, placeStep(plan, "redstone").round());
        assertEquals(1, placeStep(plan, "rail").round());
        assertEquals(1, placeStep(plan, "waterlogged").round());
        assertEquals(3, placeStep(plan, "explicit").round());
        PlacementStep configure = plan.stepsForNode("explicit").stream()
                .filter(step -> step.type() == PlacementStepType.configureNode)
                .findFirst()
                .orElseThrow();
        assertEquals(3, configure.round());
        assertEquals("explicit#configure@3", configure.id());
    }

    @Test
    void plannerKeepsIndependentBranchesDeterministicAfterDependencies() {
        BlueprintNode foundation = node("foundation", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of());
        BlueprintNode left = node("left", new Vec3i(1, 0, 0), BlueprintData.emptyObject(), List.of("foundation"));
        BlueprintNode right = node("right", new Vec3i(2, 0, 0), BlueprintData.emptyObject(), List.of("foundation"));

        PlacementPlan plan = new PlacementPlanner().plan(request(document(right, foundation, left)));

        assertOrder(plan, "foundation#verify", "right#place");
        assertOrder(plan, "foundation#verify", "left#place");
        assertOrder(plan, "right#verify", "left#place");
    }

    @Test
    void plannerReportsMissingDependencyAndOmitsInvalidDependentSteps() {
        PlacementPlan plan = new PlacementPlanner().plan(request(document(
                node("torch", new Vec3i(0, 1, 0), BlueprintData.emptyObject(), List.of("support")))));

        assertTrue(plan.hasErrors());
        assertEquals("missing_placement_dependency", plan.diagnostics().diagnostics().getFirst().code());
        assertTrue(plan.stepsForNode("torch").isEmpty());
    }

    @Test
    void plannerKeepsValidIndependentStepsWhenAnotherBranchHasMissingDependency() {
        PlacementPlan plan = new PlacementPlanner().plan(request(document(
                node("foundation", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of()),
                node("torch", new Vec3i(0, 1, 0), BlueprintData.emptyObject(), List.of("support")),
                node("lamp", new Vec3i(0, 2, 0), BlueprintData.emptyObject(), List.of("torch")))));

        assertTrue(plan.hasErrors());
        assertEquals(2, plan.stepsForNode("foundation").size());
        assertTrue(plan.stepsForNode("torch").isEmpty());
        assertTrue(plan.stepsForNode("lamp").isEmpty());
    }

    @Test
    void plannerReportsCyclicDependenciesWithoutEmittingCyclicSteps() {
        PlacementPlan plan = new PlacementPlanner().plan(request(document(
                node("left", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of("right")),
                node("right", new Vec3i(1, 0, 0), BlueprintData.emptyObject(), List.of("left")))));

        assertTrue(plan.hasErrors());
        assertEquals("cyclic_placement_dependency", plan.diagnostics().diagnostics().getFirst().code());
        assertTrue(plan.steps().isEmpty());
    }

    @Test
    void plannerKeepsValidIndependentStepsWhenAnotherBranchHasCycle() {
        PlacementPlan plan = new PlacementPlanner().plan(request(document(
                node("foundation", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of()),
                node("left", new Vec3i(1, 0, 0), BlueprintData.emptyObject(), List.of("right")),
                node("right", new Vec3i(2, 0, 0), BlueprintData.emptyObject(), List.of("left")),
                node("lamp", new Vec3i(3, 0, 0), BlueprintData.emptyObject(), List.of("right")))));

        assertTrue(plan.hasErrors());
        assertEquals("cyclic_placement_dependency", plan.diagnostics().diagnostics().getFirst().code());
        assertEquals(2, plan.stepsForNode("foundation").size());
        assertTrue(plan.stepsForNode("left").isEmpty());
        assertTrue(plan.stepsForNode("right").isEmpty());
        assertTrue(plan.stepsForNode("lamp").isEmpty());
    }

    @Test
    void plannerReportsDuplicateResolvedNodeIds() {
        PlacementPlan plan = new PlacementPlanner().plan(request(document(
                node("machine", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of()),
                node("machine", new Vec3i(1, 0, 0), BlueprintData.emptyObject(), List.of()))));

        assertTrue(plan.hasErrors());
        assertEquals("duplicate_placement_node", plan.diagnostics().diagnostics().getFirst().code());
        assertTrue(plan.steps().isEmpty());
    }

    @Test
    void plannerReportsModuleResolutionErrorsSeparatelyFromUnknownRoot() {
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(new ModuleInstance("child", "child", Transform.identity, Map.of(), Map.of())),
                Map.of());
        BlueprintModule child = new BlueprintModule(
                "child",
                "Child",
                List.of(),
                List.of(),
                List.of(new ModuleInstance("root", "root", Transform.identity, Map.of(), Map.of())),
                Map.of());
        PlacementRequest request = new PlacementRequest(
                new BlueprintDocument(
                        ResourceKey.parse("blueprint:cyclic_modules"),
                        "Cyclic Modules",
                        "1",
                        "1.21.1",
                        "0.1.0",
                        List.of(root, child),
                        Map.of()),
                "root",
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementExecutionMode.preview);

        PlacementPlan plan = new PlacementPlanner().plan(request);

        assertTrue(plan.hasErrors());
        assertEquals("module_resolution_error", plan.diagnostics().diagnostics().getFirst().code());
        assertTrue(plan.steps().isEmpty());
    }

    @Test
    void plannerReportsUnknownRootModuleAsDiagnostics() {
        PlacementRequest request = new PlacementRequest(
                document(node("machine", new Vec3i(0, 0, 0), BlueprintData.emptyObject(), List.of())),
                "missing",
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementExecutionMode.preview);

        PlacementPlan plan = new PlacementPlanner().plan(request);

        assertTrue(plan.hasErrors());
        assertEquals("unknown_root_module", plan.diagnostics().diagnostics().getFirst().code());
        assertTrue(plan.steps().isEmpty());
    }

    private static PlacementRequest request(BlueprintDocument document) {
        return new PlacementRequest(document, "root", new Vec3i(0, 0, 0), Transform.identity,
                PlacementExecutionMode.preview);
    }

    private static PlacementStep step(
            String id,
            PlacementStepType type,
            PlacementPhase phase,
            String nodeId,
            List<String> dependsOn) {
        return new PlacementStep(
                id,
                type,
                phase,
                nodeId,
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                dependsOn);
    }

    private static BlueprintDocument document(BlueprintNode... nodes) {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(nodes), List.of(), List.of(), Map.of())),
                Map.of());
    }

    private static BlueprintNode node(String id, Vec3i position, BlueprintData config, List<String> dependsOn) {
        return new BlueprintNode(
                id,
                ResourceKey.parse("blueprint:block"),
                position,
                Transform.identity,
                config,
                Set.of(),
                PlacementStrategy.requireEmpty,
                dependsOn);
    }

    private static void assertOrder(PlacementPlan plan, String beforeStepId, String afterStepId) {
        assertTrue(indexOf(plan, beforeStepId) < indexOf(plan, afterStepId),
                beforeStepId + " should be before " + afterStepId);
    }

    private static PlacementStep placeStep(PlacementPlan plan, String nodeId) {
        return plan.stepsForNode(nodeId).stream()
                .filter(step -> step.type() == PlacementStepType.placeNode)
                .findFirst()
                .orElseThrow();
    }

    private static int indexOf(PlacementPlan plan, String stepId) {
        for (int index = 0; index < plan.steps().size(); index++) {
            if (plan.steps().get(index).id().equals(stepId)) {
                return index;
            }
        }
        throw new AssertionError("Missing step: " + stepId);
    }
}
