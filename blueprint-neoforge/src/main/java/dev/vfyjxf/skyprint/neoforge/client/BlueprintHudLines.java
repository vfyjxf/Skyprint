package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.interaction.PastePreview;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class BlueprintHudLines {
    private BlueprintHudLines() {
    }

    public static List<String> create(BlueprintClientInteractionBridge bridge) {
        List<String> lines = new ArrayList<>();
        lines.add("Blueprint");
        bridge.selectedBlueprint().ifPresentOrElse(
                document -> lines.add(document.name()),
                () -> lines.add("No blueprint selected"));
        if (bridge.isBlueprintModeEnabled()) {
            lines.add("View " + bridge.viewMode().displayName()
                    + "  Control " + bridge.controlMode().displayName());
            if (bridge.viewMode() == BlueprintViewMode.planning) {
                lines.add("Camera yaw " + Math.round(bridge.planningViewYaw()) + " deg");
                lines.add("Camera mode " + bridge.planningCameraMode().displayName());
                BlueprintPlanningDirectionAxis axis = BlueprintPlanningDirectionAxis.fromYaw(bridge.planningViewYaw());
                lines.add("Axis up " + axis.forwardLabel()
                        + " left " + axis.leftLabel()
                        + " right " + axis.rightLabel());
                lines.add("Planning view locks inventory and world input");
            }
        }
        Optional<ClientBlueprintPreview> preview = bridge.currentPreview();
        if (preview.isPresent()) {
            ClientBlueprintPreview clientPreview = preview.get();
            PastePreview pastePreview = clientPreview.preview();
            Vec3i anchor = pastePreview.toPlacementIntent().anchor();
            long blocked = clientPreview.visiblePreviewSteps().stream()
                    .filter(ClientPreviewStep::blocked)
                    .count();
            long ghostBlocks = clientPreview.visiblePreviewSteps().stream()
                    .flatMap(step -> step.elements().stream())
                    .filter(element -> element.renderType().equals(NeoForgePreviewRenderTypes.blockState))
                    .count();
            long fallbackBoxes = clientPreview.visiblePreviewSteps().stream()
                    .flatMap(step -> step.elements().stream())
                    .filter(element -> element.renderType().equals(NeoForgePreviewRenderTypes.fallbackBox))
                    .count();
            long entityCandidates = clientPreview.visiblePreviewSteps().stream()
                    .flatMap(step -> step.elements().stream())
                    .filter(element -> element.metadata().containsKey("entityType"))
                    .count();
            String activeLayerOffset = pastePreview.activeLayerOffset() > 0
                    ? "+" + pastePreview.activeLayerOffset()
                    : Integer.toString(pastePreview.activeLayerOffset());
            String layerMode = switch (pastePreview.layerMode()) {
                case allLayers -> "all";
                case activeLayerOnly -> "isolated";
            };
            lines.add("Anchor " + anchor.x() + " " + anchor.y() + " " + anchor.z());
            lines.add("Layers " + formatLayers(pastePreview));
            lines.add("Active " + pastePreview.activeLayer()
                    + " offset " + activeLayerOffset
                    + "  " + layerMode);
            lines.add(clientPreview.visibleSteps().size() + " visible blocks"
                    + (blocked > 0 ? "  " + blocked + " blocked" : ""));
            lines.add(ghostBlocks + " block ghosts"
                    + (fallbackBoxes > 0 ? "  " + fallbackBoxes + " fallback boxes" : ""));
            if (entityCandidates > 0) {
                lines.add(entityCandidates + " entity candidates");
            }
            if (!clientPreview.previewDiagnostics().isEmpty()) {
                lines.add(clientPreview.previewDiagnostics().getFirst().code());
            }
            lines.add("WASD camera  F camera mode  Arrows move blueprint");
            lines.add("Factory: Shift fast  Free flight: Space/Shift vertical");
            lines.add("Wheel zoom  right drag rotate  trackpad horizontal rotate");
            lines.add("I/O layer  K isolate  -/= layer Y");
            lines.add("U/J all Y  R rotate  H mirror  Ctrl/Cmd+Enter build");
            lines.add("V view  Q/E snap yaw  Z/X select");
        } else {
            if (bridge.viewMode() == BlueprintViewMode.planning) {
                lines.add("Planning anchor follows the camera focus");
            } else {
                lines.add("Aim at a block face to preview");
            }
            lines.add("Tool/right click planning  G library  Esc clear");
        }
        lines.add(bridge.statusMessage());
        return List.copyOf(lines);
    }

    private static String formatLayers(PastePreview preview) {
        return preview.layers().stream()
                .map(layer -> {
                    String label = Integer.toString(layer);
                    int offset = preview.layerOffsetFor(layer);
                    if (offset != 0) {
                        label += offset > 0 ? "+" + offset : Integer.toString(offset);
                    }
                    return layer == preview.activeLayer() ? "[" + label + "]" : label;
                })
                .reduce((left, right) -> left + " " + right)
                .orElse("[0]");
    }
}
