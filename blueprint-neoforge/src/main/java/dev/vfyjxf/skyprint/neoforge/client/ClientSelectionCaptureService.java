package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.SelectionBox;
import dev.vfyjxf.skyprint.core.interaction.SelectionCaptureService;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

public final class ClientSelectionCaptureService implements SelectionCaptureService {
    @Override
    public BlueprintDocument capture(SelectionBox selection, ClipboardMode mode) {
        BlueprintNode marker = new BlueprintNode(
                "selection",
                ResourceKey.parse("blueprint:selection_preview"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                BlueprintData.object(Map.of(
                        "mode", BlueprintData.string(mode.name().toLowerCase(Locale.ROOT)),
                        "volume", BlueprintData.integer((int) Math.min(selection.volume(), Integer.MAX_VALUE)))),
                Set.of("client-selection"),
                PlacementStrategy.requireEmpty,
                List.of());
        BlueprintModule root = new BlueprintModule(
                "root",
                "Client Selection",
                List.of(marker),
                List.of(),
                List.of(),
                Map.of());
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:client_selection"),
                "Client Selection",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of("blueprint:selection_preview", "1"));
    }
}
