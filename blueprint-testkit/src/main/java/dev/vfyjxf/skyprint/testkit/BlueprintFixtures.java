package dev.vfyjxf.skyprint.testkit;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class BlueprintFixtures {
    private BlueprintFixtures() {
    }

    public static BlueprintDocument singleBlockDocument() {
        BlueprintNode node = new BlueprintNode(
                "stone",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                Set.of("fixture"),
                PlacementStrategy.requireEmpty,
                List.of());
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(node),
                List.of(),
                List.of(),
                Map.of());
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test_line"),
                "Test Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of("blueprint:block", "1"));
    }
}
