package dev.vfyjxf.skyprint.core.graph;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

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
import dev.vfyjxf.skyprint.core.model.BlueprintPort;
import dev.vfyjxf.skyprint.core.model.ModuleInstance;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class GraphResolverTest {
    @Test
    void resolvesNestedModuleNodesWithAccumulatedTransforms() {
        BlueprintNode gearbox = new BlueprintNode(
                "gearbox",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(1, 0, 2),
                Transform.identity,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.requireEmpty,
                List.of());
        BlueprintModule leaf = new BlueprintModule("leaf", "Leaf", List.of(gearbox), List.of(), List.of(), Map.of());
        BlueprintModule segment = new BlueprintModule(
                "segment",
                "Segment",
                List.of(),
                List.of(),
                List.of(new ModuleInstance(
                        "segment-1",
                        "leaf",
                        new Transform(new Vec3i(0, 0, 5), Rotation.none, Mirror.none),
                        Map.of(),
                        Map.of())),
                Map.of());
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(new ModuleInstance(
                        "line-a",
                        "segment",
                        new Transform(new Vec3i(10, 0, 0), Rotation.clockwise90, Mirror.none),
                        Map.of(),
                        Map.of())),
                Map.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root, segment, leaf),
                Map.of());

        ResolvedBlueprintGraph graph = new GraphResolver().resolve(document, "root");

        assertEquals(1, graph.nodes().size());
        assertEquals("line-a/segment-1/gearbox", graph.nodes().getFirst().id());
        assertEquals(new Vec3i(3, 0, 1), graph.nodes().getFirst().position());
    }

    @Test
    void prefixesModuleLocalDependenciesInResolvedNodes() {
        BlueprintNode foundation = node("foundation", new Vec3i(0, 0, 0), List.of());
        BlueprintNode gearbox = node("gearbox", new Vec3i(1, 0, 0), List.of("foundation"));
        BlueprintModule leaf = new BlueprintModule(
                "leaf",
                "Leaf",
                List.of(foundation, gearbox),
                List.of(),
                List.of(),
                Map.of());
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(instance("line-a", "leaf", Transform.identity)),
                Map.of());

        ResolvedBlueprintGraph graph = new GraphResolver().resolve(document(root, leaf), "root");

        assertEquals("line-a/gearbox", graph.nodes().get(1).id());
        assertEquals(List.of("line-a/foundation"), graph.nodes().get(1).dependsOn());
    }

    @Test
    void prefixesAndTransformsResolvedPorts() {
        BlueprintPort input = new BlueprintPort(
                "input",
                ResourceKey.parse("blueprint:item"),
                new Vec3i(1, 0, 2),
                Direction.south,
                Set.of(),
                BlueprintData.emptyObject());
        BlueprintModule leaf = new BlueprintModule(
                "leaf",
                "Leaf",
                List.of(),
                List.of(input),
                List.of(),
                Map.of());
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(instance(
                        "line-a",
                        "leaf",
                        new Transform(new Vec3i(10, 0, 0), Rotation.clockwise90, Mirror.none))),
                Map.of());

        ResolvedBlueprintGraph graph = new GraphResolver().resolve(document(root, leaf), "root");

        assertEquals(1, graph.ports().size());
        assertEquals("line-a/input", graph.ports().getFirst().id());
        assertEquals(new Vec3i(8, 0, 1), graph.ports().getFirst().position());
        assertEquals(Direction.west, graph.ports().getFirst().direction());
    }

    @Test
    void rejectsNullDocument() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new GraphResolver().resolve(null, "root"));

        assertEquals("Document must not be null", exception.getMessage());
    }

    @Test
    void rejectsBlankRootModuleId() {
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(),
                Map.of());
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new GraphResolver().resolve(document(root), " "));

        assertEquals("Root module id must not be blank", exception.getMessage());
    }

    @Test
    void detectsCyclicModuleReferences() {
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(instance("child", "child", Transform.identity)),
                Map.of());
        BlueprintModule child = new BlueprintModule(
                "child",
                "Child",
                List.of(),
                List.of(),
                List.of(instance("root", "root", Transform.identity)),
                Map.of());

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> new GraphResolver().resolve(document(root, child), "root"));

        assertEquals("Cyclic module reference involving root", exception.getMessage());
    }

    @Test
    void allowsSiblingInstancesOfSameModule() {
        BlueprintNode marker = node("marker", new Vec3i(1, 0, 0), List.of());
        BlueprintModule leaf = new BlueprintModule(
                "leaf",
                "Leaf",
                List.of(marker),
                List.of(),
                List.of(),
                Map.of());
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(
                        instance("left", "leaf", Transform.identity),
                        instance("right", "leaf", new Transform(new Vec3i(5, 0, 0), Rotation.none, Mirror.none))),
                Map.of());

        ResolvedBlueprintGraph graph = new GraphResolver().resolve(document(root, leaf), "root");

        assertEquals(2, graph.nodes().size());
        assertEquals("left/marker", graph.nodes().get(0).id());
        assertEquals(new Vec3i(1, 0, 0), graph.nodes().get(0).position());
        assertEquals("right/marker", graph.nodes().get(1).id());
        assertEquals(new Vec3i(6, 0, 0), graph.nodes().get(1).position());
    }

    private static BlueprintDocument document(BlueprintModule... modules) {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(modules),
                Map.of());
    }

    private static BlueprintNode node(String id, Vec3i position, List<String> dependsOn) {
        return new BlueprintNode(
                id,
                ResourceKey.parse("blueprint:block"),
                position,
                Transform.identity,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.requireEmpty,
                dependsOn);
    }

    private static ModuleInstance instance(String id, String moduleId, Transform transform) {
        return new ModuleInstance(id, moduleId, transform, Map.of(), Map.of());
    }
}
