package dev.vfyjxf.skyprint.core.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class BlueprintModelTest {
    @Test
    void nodeDefaultsToStrictPlacement() {
        BlueprintNode node = new BlueprintNode(
                "machine",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                BlueprintData.emptyObject(),
                Set.of(),
                null,
                List.of());

        assertEquals(PlacementStrategy.requireEmpty, node.placementStrategy());
    }

    @Test
    void documentFindsModuleById() {
        BlueprintModule root = new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:line"),
                "Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of());

        assertEquals(root, document.module("root"));
        assertThrows(IllegalArgumentException.class, () -> document.module("missing"));
    }
}
