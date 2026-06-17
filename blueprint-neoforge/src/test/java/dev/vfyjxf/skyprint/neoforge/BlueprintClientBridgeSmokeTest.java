package dev.vfyjxf.skyprint.neoforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.adapter.PreviewAdapter;
import dev.vfyjxf.skyprint.api.preview.PreviewContext;
import dev.vfyjxf.skyprint.api.preview.PreviewResult;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.InteractionAction;
import dev.vfyjxf.skyprint.core.interaction.InteractionMode;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.client.BlueprintClientInteractionBridge;
import dev.vfyjxf.skyprint.neoforge.client.BlueprintControlMode;
import dev.vfyjxf.skyprint.neoforge.client.BlueprintHudLines;
import dev.vfyjxf.skyprint.neoforge.client.BlueprintKeyMappings;
import dev.vfyjxf.skyprint.neoforge.client.BlueprintViewMode;
import dev.vfyjxf.skyprint.neoforge.client.ClientBlueprintLibrary;
import dev.vfyjxf.skyprint.neoforge.client.ClientBlueprintPreview;
import dev.vfyjxf.skyprint.neoforge.client.ClientPreviewStep;
import dev.vfyjxf.skyprint.neoforge.client.ClientPreviewTarget;
import dev.vfyjxf.skyprint.neoforge.client.NeoForgePreviewRenderTypes;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationParser;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeBlockPlacementAdapter;

import net.neoforged.neoforge.client.settings.KeyModifier;

import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;

final class BlueprintClientBridgeSmokeTest {
    @Test
    void keyMappingsAreCreated() {
        assertNotNull(BlueprintKeyMappings.openLibrary);
        assertNotNull(BlueprintKeyMappings.toggleMode);
        assertNotNull(BlueprintKeyMappings.cycleViewMode);
        assertNotNull(BlueprintKeyMappings.togglePlanningCameraMode);
        assertNotNull(BlueprintKeyMappings.toggleControlMode);
        assertNotNull(BlueprintKeyMappings.rotateViewLeft);
        assertNotNull(BlueprintKeyMappings.rotateViewRight);
        assertNotNull(BlueprintKeyMappings.beginSelection);
        assertNotNull(BlueprintKeyMappings.commitSelection);
        assertNotNull(BlueprintKeyMappings.copy);
        assertNotNull(BlueprintKeyMappings.paste);
        assertNotNull(BlueprintKeyMappings.build);
        assertNotNull(BlueprintKeyMappings.nextLayer);
        assertNotNull(BlueprintKeyMappings.previousLayer);
        assertNotNull(BlueprintKeyMappings.moveStructureForward);
        assertNotNull(BlueprintKeyMappings.moveStructureBackward);
        assertNotNull(BlueprintKeyMappings.moveStructureLeft);
        assertNotNull(BlueprintKeyMappings.moveStructureRight);
        assertNotNull(BlueprintKeyMappings.toggleLayerMode);
        assertNotNull(BlueprintKeyMappings.moveLayerUp);
        assertEquals(KeyModifier.NONE, BlueprintKeyMappings.copy.getDefaultKeyModifier());
        assertEquals(KeyModifier.CONTROL, BlueprintKeyMappings.cut.getDefaultKeyModifier());
        assertEquals(KeyModifier.CONTROL, BlueprintKeyMappings.paste.getDefaultKeyModifier());
        assertEquals(KeyModifier.CONTROL, BlueprintKeyMappings.build.getDefaultKeyModifier());
        assertEquals(KeyModifier.NONE, BlueprintKeyMappings.nextLayer.getDefaultKeyModifier());
        assertEquals(KeyModifier.NONE, BlueprintKeyMappings.moveLayerUp.getDefaultKeyModifier());
        assertEquals(GLFW.GLFW_KEY_F, BlueprintKeyMappings.togglePlanningCameraMode.getDefaultKey().getValue());
        assertEquals(GLFW.GLFW_KEY_UP, BlueprintKeyMappings.moveStructureForward.getDefaultKey().getValue());
        assertEquals(GLFW.GLFW_KEY_DOWN, BlueprintKeyMappings.moveStructureBackward.getDefaultKey().getValue());
        assertEquals(GLFW.GLFW_KEY_LEFT, BlueprintKeyMappings.moveStructureLeft.getDefaultKey().getValue());
        assertEquals(GLFW.GLFW_KEY_RIGHT, BlueprintKeyMappings.moveStructureRight.getDefaultKey().getValue());
        assertEquals(GLFW.GLFW_KEY_I, BlueprintKeyMappings.previousLayer.getDefaultKey().getValue());
        assertEquals(GLFW.GLFW_KEY_O, BlueprintKeyMappings.nextLayer.getDefaultKey().getValue());
    }

    @Test
    void bridgeCanDriveCoreSessionWithSyntheticTargets() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        assertEquals(InteractionMode.idle, bridge.currentResult().mode());
        bridge.setBlueprintModeEnabled(true);
        bridge.handleCoreAction(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        bridge.handleCoreAction(InteractionAction.commitSelection(new Vec3i(1, 0, 1)));

        assertTrue(bridge.currentResult().selection().isPresent());
        assertEquals(InteractionMode.selected, bridge.currentResult().mode());
    }

    @Test
    void bridgeReportsNoPreviewBuildAndCancelStates() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        bridge.requestBuild();
        assertEquals("No blueprint preview to build", bridge.statusMessage());

        bridge.handleCoreAction(InteractionAction.loadClipboard(
                ClientBlueprintLibrary.developmentDefaults().first(),
                ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(10, 64, 10)));
        bridge.requestBuild();
        assertEquals("No server connection for blueprint build", bridge.statusMessage());

        bridge.handleCoreAction(InteractionAction.cancel());
        assertTrue(bridge.currentPreview().isEmpty());
    }

    @Test
    void hudLinesDescribeMissingPreviewAndEmptyLibraryFailsFast() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        List<String> lines = BlueprintHudLines.create(bridge);

        assertTrue(lines.contains("No blueprint selected"));
        assertTrue(lines.contains("Aim at a block face to preview"));
        assertTrue(lines.contains("Tool/right click planning  G library  Esc clear"));
        assertThrows(IllegalStateException.class, () -> new ClientBlueprintLibrary(List.of()).first());
    }

    @Test
    void selectedBlueprintCanBeClearedFromVanillaView() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        bridge.selectBlueprint(ClientBlueprintLibrary.developmentDefaults().first());
        bridge.previewAt(new Vec3i(10, 64, 10));
        bridge.cycleViewMode();
        bridge.cycleViewMode();
        bridge.cycleViewMode();
        assertEquals(BlueprintViewMode.vanilla, bridge.viewMode());

        bridge.clearSelectedBlueprint();

        assertTrue(bridge.selectedBlueprint().isEmpty());
        assertTrue(bridge.currentPreview().isEmpty());
        assertTrue(!bridge.isBlueprintModeEnabled());
        assertEquals(BlueprintViewMode.vanilla, bridge.viewMode());
        assertEquals(BlueprintControlMode.player, bridge.controlMode());
        assertEquals("Blueprint selection cleared", bridge.statusMessage());
    }

    @Test
    void bridgeCanEnterTopDownBlueprintModeWithDevelopmentBlueprint() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        bridge.enterTopDownBlueprintMode(true);
        List<String> lines = BlueprintHudLines.create(bridge);

        assertTrue(bridge.isBlueprintModeEnabled());
        assertTrue(bridge.isTopDownModeEnabled());
        assertEquals(BlueprintViewMode.planning, bridge.viewMode());
        assertEquals(BlueprintControlMode.blueprintCursor, bridge.controlMode());
        assertTrue(bridge.selectedBlueprint().isPresent());
        assertEquals("Dev Starter Pad", bridge.selectedBlueprint().orElseThrow().name());
        assertTrue(lines.contains("View Planning  Control Planning camera"));
        assertTrue(lines.contains("Camera yaw 0 deg"));
        assertTrue(lines.contains("Camera mode Factory"));
        assertTrue(lines.contains("Axis up +Z left +X right -X"));
        assertTrue(lines.contains("Planning view locks inventory and world input"));
        assertEquals("Top-down blueprint mode: Dev Starter Pad", bridge.statusMessage());
    }

    @Test
    void bridgeCyclesViewAndControlModesIndependently() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        bridge.enterTopDownBlueprintMode(false);
        bridge.cycleViewMode();
        bridge.toggleControlMode();
        bridge.rotatePlanningView(1);

        assertEquals(BlueprintControlMode.player, bridge.controlMode());
        assertEquals(BlueprintViewMode.followPlayer, bridge.viewMode());
        assertEquals(1, bridge.planningViewQuarterTurns());

        bridge.cycleViewMode();
        assertEquals(BlueprintViewMode.vanilla, bridge.viewMode());
        assertEquals(BlueprintControlMode.player, bridge.controlMode());

        bridge.cycleViewMode();
        assertEquals(BlueprintViewMode.planning, bridge.viewMode());
        assertEquals(BlueprintControlMode.blueprintCursor, bridge.controlMode());
    }

    @Test
    void bridgeMovesPreviewByCurrentPlanningViewDirection() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        bridge.handleCoreAction(InteractionAction.loadClipboard(
                ClientBlueprintLibrary.developmentDefaults().first(),
                ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(10, 64, 10)));

        bridge.movePreviewByViewDelta(0, -1);
        assertEquals(new Vec3i(10, 64, 11), bridge.currentPreview().orElseThrow().preview().anchor());

        bridge.rotatePlanningView(1);
        bridge.movePreviewByViewDelta(0, -1);
        assertEquals(new Vec3i(11, 64, 11), bridge.currentPreview().orElseThrow().preview().anchor());

        bridge.adjustPlanningViewYaw(45.0D);
        assertEquals(2, bridge.planningViewQuarterTurns());
        bridge.movePreviewByViewDelta(1, 0);
        assertEquals(new Vec3i(12, 64, 11), bridge.currentPreview().orElseThrow().preview().anchor());
    }

    @Test
    void planningViewKeepsPlayerControlLocked() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        bridge.enterTopDownBlueprintMode(false);
        bridge.toggleControlMode();

        assertEquals(BlueprintControlMode.blueprintCursor, bridge.controlMode());
        assertEquals("Planning view keeps player controls locked", bridge.statusMessage());
    }

    @Test
    void developmentBlueprintsIncludeFluidAndBlockEntityScenarios() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintDocument fluidFactory = document(library, "blueprint:dev_fluid_factory_island");
        BlueprintDocument storage = document(library, "blueprint:dev_storage_with_data");
        BlueprintDocument complex = document(library, "blueprint:dev_multilayer_fluid_entity_cell");
        BlueprintDocument large = document(library, "blueprint:dev_large_fluid_processing_yard");
        BlueprintDocument ultra = document(library, "blueprint:dev_ultra_factory_stress_grid");

        assertTrue(library.documents().size() >= 10);
        assertTrue(fluidFactory.module("root").nodes().stream()
                .anyMatch(node -> node.config().has("state")
                        && node.config().required("state").asText().contains("minecraft:water")));
        assertTrue(fluidFactory.module("root").nodes().stream()
                .anyMatch(node -> node.tags().contains("block_entity")
                        && node.config().has(BlockConfigurationParser.configureKey)));
        assertTrue(storage.module("root").nodes().stream()
                .anyMatch(node -> node.config().has(BlockConfigurationParser.configureKey)));
        assertTrue(complex.module("root").nodes().stream()
                .anyMatch(node -> node.nodeType().equals(NeoForgeEntityBlueprint.nodeTypeKey)
                        && node.config().has(NeoForgeEntityBlueprint.entityDataKey)));
        assertTrue(complex.module("root").nodes().stream()
                .anyMatch(node -> node.config().has("state")
                        && node.config().required("state").asText().contains("waterlogged=true")));
        assertTrue(large.module("root").nodes().size() >= 150);
        assertTrue(large.module("root").nodes().stream()
                .anyMatch(node -> node.config().has("state")
                        && node.config().required("state").asText().equals("minecraft:water[level=7]")));
        assertTrue(ultra.module("root").nodes().size() >= 1000);
        assertTrue(ultra.module("root").nodes().stream()
                .anyMatch(node -> node.config().has("state")
                        && node.config().required("state").asText().contains("waterlogged=true")));
        assertTrue(ultra.module("root").nodes().stream()
                .anyMatch(node -> node.config().has(BlockConfigurationParser.configureKey)));
    }

    @Test
    void developmentBlueprintBlockNodesDoNotOverlap() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();

        for (BlueprintDocument document : library.documents()) {
            Set<Vec3i> occupied = new HashSet<>();
            List<Vec3i> duplicates = document.module("root").nodes().stream()
                    .filter(node -> node.nodeType().equals(NeoForgeBlockPlacementAdapter.nodeTypeKey))
                    .map(BlueprintNode::position)
                    .filter(position -> !occupied.add(position))
                    .toList();

            assertTrue(duplicates.isEmpty(), document.id() + " has overlapping block nodes at " + duplicates);
        }
    }

    @Test
    void developmentBlueprintsCanBuildPreviewPlans() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        bridge.selectBlueprint(library.first());
        bridge.previewAt(new Vec3i(10, 64, 10));

        ClientBlueprintPreview preview = bridge.currentPreview().orElseThrow();
        assertEquals("Dev Starter Pad", library.first().name());
        assertEquals(5, preview.visibleSteps().size());
        assertTrue(preview.plan().diagnostics().diagnostics().isEmpty());
        assertEquals(5, preview.visiblePreviewSteps().stream()
                .flatMap(step -> step.elements().stream())
                .filter(element -> element.renderType().equals(NeoForgePreviewRenderTypes.blockState))
                .count());
    }

    @Test
    void selectedBlueprintCreatesPreviewWhenTargetAppearsLater() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        bridge.selectBlueprint(library.first());
        bridge.handleCoreAction(InteractionAction.cancel());
        assertTrue(bridge.currentPreview().isEmpty());

        bridge.previewAt(new Vec3i(7, 65, -3));

        ClientBlueprintPreview preview = bridge.currentPreview().orElseThrow();
        assertEquals(new Vec3i(7, 65, -3), preview.preview().anchor());
        assertEquals(5, preview.visibleSteps().size());
    }

    @Test
    void configuredDevelopmentBlueprintBuildsPreviewPlan() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        BlueprintDocument configured = document(library, "blueprint:dev_storage_with_data");

        bridge.handleCoreAction(InteractionAction.loadClipboard(
                configured,
                ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(0, 80, 0)));

        ClientBlueprintPreview preview = bridge.currentPreview().orElseThrow();
        assertEquals("Dev Storage With Data", configured.name());
        assertEquals(3, preview.visibleSteps().size());
        assertTrue(preview.plan().steps().stream().anyMatch(step -> step.id().equals("named_barrel#configure")));
        assertTrue(preview.plan().steps().stream().anyMatch(step -> step.id().equals("named_chest#configure")));
        assertTrue(preview.visiblePreviewSteps().stream()
                .flatMap(step -> step.elements().stream())
                .anyMatch(element -> "minecraft:barrel".equals(element.metadata().get("block").asText())));
        assertTrue(preview.visiblePreviewSteps().stream()
                .flatMap(step -> step.elements().stream())
                .anyMatch(element -> "minecraft:chest[facing=north,type=single,waterlogged=false]"
                        .equals(element.metadata().get("state").asText())));
    }

    @Test
    void previewCanFilterAndMoveActiveLayer() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        bridge.handleCoreAction(InteractionAction.loadClipboard(
                library.documents().get(1),
                ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(0, 80, 0)));
        bridge.handleCoreAction(InteractionAction.nextPreviewLayer());
        bridge.handleCoreAction(InteractionAction.togglePreviewLayerMode());

        ClientBlueprintPreview middleOnly = bridge.currentPreview().orElseThrow();
        assertEquals(1, middleOnly.preview().activeLayer());
        assertEquals(1, middleOnly.visibleSteps().size());

        bridge.handleCoreAction(InteractionAction.movePreviewLayerUp());
        ClientBlueprintPreview moved = bridge.currentPreview().orElseThrow();
        assertEquals(1, moved.preview().activeLayerOffset());
        assertTrue(moved.visibleSteps().stream().allMatch(step -> step.position().y() == 82));
    }

    @Test
    void previewUsesExplicitSourceLayerAfterRotationAndLayerMovement() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        BlueprintDocument layeredFactory = document(library, "blueprint:dev_layered_factory_cell");

        bridge.handleCoreAction(InteractionAction.loadClipboard(
                layeredFactory,
                ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(10, 70, 10)));
        bridge.handleCoreAction(InteractionAction.rotatePreview());
        bridge.handleCoreAction(InteractionAction.nextPreviewLayer());
        bridge.handleCoreAction(InteractionAction.nextPreviewLayer());
        bridge.handleCoreAction(InteractionAction.movePreviewLayerDown());
        bridge.handleCoreAction(InteractionAction.togglePreviewLayerMode());

        ClientBlueprintPreview isolatedMovedUpperLayer = bridge.currentPreview().orElseThrow();

        assertEquals("Dev Layered Factory Cell", layeredFactory.name());
        assertEquals(2, isolatedMovedUpperLayer.preview().activeLayer());
        assertEquals(-1, isolatedMovedUpperLayer.preview().activeLayerOffset());
        assertEquals(3, isolatedMovedUpperLayer.visibleSteps().size());
        assertTrue(isolatedMovedUpperLayer.visibleSteps().stream()
                .allMatch(step -> step.type() == PlacementStepType.placeNode && step.sourceLayer() == 2));
        assertTrue(isolatedMovedUpperLayer.visibleSteps().stream()
                .allMatch(step -> step.position().y() == 71));
    }

    @Test
    void previewAdapterFailuresBecomeFallbackCandidates() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        bridge.handleCoreAction(InteractionAction.loadClipboard(
                library.first(),
                ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(10, 64, 10)));
        ClientBlueprintPreview initial = bridge.currentPreview().orElseThrow();
        PreviewAdapter<ClientPreviewTarget> failingAdapter = new PreviewAdapter<>() {
            @Override
            public ResourceKey nodeType() {
                return NeoForgeBlockPlacementAdapter.nodeTypeKey;
            }

            @Override
            public boolean supports(PreviewContext<ClientPreviewTarget> context) {
                return true;
            }

            @Override
            public PreviewResult preview(PreviewContext<ClientPreviewTarget> context) {
                throw new IllegalStateException("adapter exploded");
            }
        };

        ClientBlueprintPreview preview = ClientBlueprintPreview.from(
                initial.preview(),
                step -> false,
                ClientPreviewTarget.empty(),
                List.of(failingAdapter),
                Map.of());

        assertTrue(preview.visiblePreviewSteps().stream()
                .flatMap(step -> step.elements().stream())
                .allMatch(element -> element.renderType().equals(NeoForgePreviewRenderTypes.fallbackBox)));
        assertEquals("preview_adapter_failed", preview.previewDiagnostics().getFirst().code());
    }

    @Test
    void clientPreviewFallsBackWhenNoPreviewAdapterSupportsStep() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        bridge.handleCoreAction(InteractionAction.loadClipboard(
                library.first(),
                ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(10, 64, 10)));
        ClientBlueprintPreview initial = bridge.currentPreview().orElseThrow();

        ClientBlueprintPreview preview = ClientBlueprintPreview.from(
                initial.preview(),
                step -> true,
                ClientPreviewTarget.empty(),
                List.of(),
                Map.of());

        assertTrue(preview.visiblePreviewSteps().stream().allMatch(ClientPreviewStep::blocked));
        assertEquals(initial.visibleSteps().size(), preview.previewDiagnostics().size());
        assertTrue(preview.visiblePreviewSteps().stream()
                .flatMap(step -> step.elements().stream())
                .allMatch(element -> element.renderType().equals(NeoForgePreviewRenderTypes.fallbackBox)));
        assertEquals("missing_preview_adapter", preview.previewDiagnostics().getFirst().code());
    }

    @Test
    void bridgeCachesCurrentPreviewUntilCoreStateChanges() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        bridge.handleCoreAction(InteractionAction.loadClipboard(
                library.first(),
                ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(10, 64, 10)));

        ClientBlueprintPreview first = bridge.currentPreview().orElseThrow();
        ClientBlueprintPreview second = bridge.currentPreview().orElseThrow();

        assertTrue(first == second);

        bridge.handleCoreAction(InteractionAction.rotatePreview());
        ClientBlueprintPreview rotated = bridge.currentPreview().orElseThrow();

        assertTrue(first != rotated);
    }

    @Test
    void hudLinesDescribePreviewLayersGhostsAndFallbacks() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        bridge.selectBlueprint(library.first());
        bridge.previewAt(new Vec3i(10, 64, 10));
        bridge.handleCoreAction(InteractionAction.nextPreviewLayer());
        bridge.handleCoreAction(InteractionAction.movePreviewLayerUp());
        bridge.handleCoreAction(InteractionAction.togglePreviewLayerMode());

        List<String> lines = BlueprintHudLines.create(bridge);

        assertTrue(lines.contains("Dev Starter Pad"));
        assertTrue(lines.stream().anyMatch(line -> line.startsWith("Layers 0 [1+1]")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("isolated")));
        assertTrue(lines.stream().anyMatch(line -> line.contains("block ghosts")));
        assertTrue(lines.contains("WASD camera  F camera mode  Arrows move blueprint"));
        assertTrue(lines.contains("Factory: Shift fast  Free flight: Space/Shift vertical"));
        assertTrue(lines.contains("Wheel zoom  right drag rotate  trackpad horizontal rotate"));
        assertTrue(lines.contains("I/O layer  K isolate  -/= layer Y"));
        assertTrue(lines.contains("U/J all Y  R rotate  H mirror  Ctrl/Cmd+Enter build"));
        assertTrue(lines.contains("V view  Q/E snap yaw  Z/X select"));
    }

    @Test
    void complexDevelopmentBlueprintPreviewsEntityCandidates() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        BlueprintDocument complex = document(library, "blueprint:dev_multilayer_fluid_entity_cell");

        bridge.handleCoreAction(InteractionAction.loadClipboard(complex, ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(3, 72, 4)));

        ClientBlueprintPreview preview = bridge.currentPreview().orElseThrow();
        List<String> lines = BlueprintHudLines.create(bridge);

        assertTrue(preview.visiblePreviewSteps().stream()
                .flatMap(step -> step.elements().stream())
                .filter(element -> element.metadata().containsKey(NeoForgeEntityBlueprint.entityTypeKey))
                .anyMatch(element -> "minecraft:item_display".equals(
                        element.metadata().get(NeoForgeEntityBlueprint.entityTypeKey).asText())));
        assertTrue(lines.contains("1 entity candidates"));
    }

    @Test
    void clientPreviewCachesAdapterResultsInSnapshot() {
        ClientBlueprintLibrary library = ClientBlueprintLibrary.developmentDefaults();
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        bridge.handleCoreAction(InteractionAction.loadClipboard(
                library.first(),
                ClipboardMode.copy));
        bridge.handleCoreAction(InteractionAction.pasteClipboard(new Vec3i(10, 64, 10)));
        ClientBlueprintPreview initial = bridge.currentPreview().orElseThrow();
        AtomicInteger previews = new AtomicInteger();
        PreviewAdapter<ClientPreviewTarget> countingAdapter = new PreviewAdapter<>() {
            @Override
            public ResourceKey nodeType() {
                return NeoForgeBlockPlacementAdapter.nodeTypeKey;
            }

            @Override
            public boolean supports(PreviewContext<ClientPreviewTarget> context) {
                return true;
            }

            @Override
            public PreviewResult preview(PreviewContext<ClientPreviewTarget> context) {
                previews.incrementAndGet();
                return PreviewResult.hidden(ValidationReport.empty());
            }
        };

        ClientBlueprintPreview preview = ClientBlueprintPreview.from(
                initial.preview(),
                step -> false,
                ClientPreviewTarget.empty(),
                List.of(countingAdapter),
                Map.of());

        preview.visiblePreviewSteps();
        preview.visibleSteps();
        preview.previewDiagnostics();

        assertEquals(5, previews.get());
    }

    private static BlueprintDocument document(ClientBlueprintLibrary library, String id) {
        ResourceKey key = ResourceKey.parse(id);
        return library.documents().stream()
                .filter(document -> document.id().equals(key))
                .findFirst()
                .orElseThrow();
    }
}
