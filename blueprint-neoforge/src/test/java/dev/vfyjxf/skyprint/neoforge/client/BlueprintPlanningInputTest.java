package dev.vfyjxf.skyprint.neoforge.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.InteractionAction;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeBlockPlacementAdapter;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;

import org.junit.jupiter.api.Test;
import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Map;

final class BlueprintPlanningInputTest {
    @Test
    void releasingVanillaMappingDoesNotClearBlueprintMappingOnSameKey() {
        KeyMapping vanillaMapping = key("key.skyprint.test.vanilla.shared");
        KeyMapping blueprintMapping = key("key.skyprint.test.blueprint.shared");
        vanillaMapping.setDown(true);
        blueprintMapping.setDown(true);

        BlueprintClientInteractionBridge.releaseMappingOnly(vanillaMapping);

        assertFalse(vanillaMapping.isDown());
        assertTrue(blueprintMapping.isDown());
    }

    @Test
    void releasingPhysicalConflictsKeepsHandledBlueprintMappingDown() {
        KeyMapping handledBlueprintMapping = key("key.skyprint.test.blueprint.handled");
        KeyMapping conflictingVanillaMapping = key("key.skyprint.test.vanilla.conflict");
        handledBlueprintMapping.setDown(true);
        conflictingVanillaMapping.setDown(true);

        BlueprintClientInteractionBridge.releaseMappingsSharingKey(
                handledBlueprintMapping, new KeyMapping[]{handledBlueprintMapping, conflictingVanillaMapping});

        assertTrue(handledBlueprintMapping.isDown());
        assertFalse(conflictingVanillaMapping.isDown());
    }

    @Test
    void planningCameraPanUsesWASDInputRelativeToViewYaw() {
        BlueprintPlanningCameraState.CameraPan forward = BlueprintPlanningCameraState.planningPanDelta(
                true, false, false, false, false, 0.0F);
        BlueprintPlanningCameraState.CameraPan backward = BlueprintPlanningCameraState.planningPanDelta(
                false, true, false, false, false, 0.0F);
        BlueprintPlanningCameraState.CameraPan rotatedForward = BlueprintPlanningCameraState.planningPanDelta(
                true, false, false, false, false, 90.0F);
        BlueprintPlanningCameraState.CameraPan diagonalFast = BlueprintPlanningCameraState.planningPanDelta(
                true, false, false, true, true, 0.0F);
        BlueprintPlanningCameraState.CameraPan left = BlueprintPlanningCameraState.planningPanDelta(
                false, false, true, false, false, 0.0F);
        BlueprintPlanningCameraState.CameraPan right = BlueprintPlanningCameraState.planningPanDelta(
                false, false, false, true, false, 0.0F);

        assertEquals(0.0D, forward.deltaX(), 0.0001D);
        assertEquals(0.75D, forward.deltaZ(), 0.0001D);
        assertEquals(0.0D, backward.deltaX(), 0.0001D);
        assertEquals(-0.75D, backward.deltaZ(), 0.0001D);
        assertEquals(0.75D, rotatedForward.deltaX(), 0.0001D);
        assertEquals(0.0D, rotatedForward.deltaZ(), 0.0001D);
        assertEquals(-2.1213D, diagonalFast.deltaX(), 0.0001D);
        assertEquals(2.1213D, diagonalFast.deltaZ(), 0.0001D);
        assertEquals(0.75D, left.deltaX(), 0.0001D);
        assertEquals(-0.75D, right.deltaX(), 0.0001D);
    }

    @Test
    void planningDirectionAxisUsesCameraRelativeScreenDirections() {
        BlueprintPlanningDirectionAxis axis = BlueprintPlanningDirectionAxis.fromYaw(0.0F);

        assertEquals(new Vec3i(0, 0, 1), axis.forward());
        assertEquals(new Vec3i(0, 0, -1), axis.backward());
        assertEquals(new Vec3i(1, 0, 0), axis.left());
        assertEquals(new Vec3i(-1, 0, 0), axis.right());
        assertEquals("+Z", axis.forwardLabel());
        assertEquals("+X", axis.leftLabel());

        BlueprintPlanningDirectionAxis rotated = BlueprintPlanningDirectionAxis.fromYaw(90.0F);

        assertEquals(new Vec3i(1, 0, 0), rotated.forward());
        assertEquals(new Vec3i(0, 0, -1), rotated.left());
        assertEquals("+X", rotated.forwardLabel());
        assertEquals("-Z", rotated.leftLabel());
    }

    @Test
    void planningCameraEyeIsDetachedFromFocusByYawPitchAndDistance() {
        BlueprintPlanningCameraState state = new BlueprintPlanningCameraState();
        state.initialize(10.5D, 70.5D, 20.5D, 0.0F, 60.0F, 20.0D);

        BlueprintPlanningCameraState.CameraPose pose = state.pose();

        assertEquals(10.5D, state.focusX(), 0.0001D);
        assertEquals(70.5D, state.focusY(), 0.0001D);
        assertEquals(20.5D, state.focusZ(), 0.0001D);
        assertEquals(10.5D, pose.x(), 0.0001D);
        assertEquals(87.8205D, pose.y(), 0.0001D);
        assertEquals(10.5D, pose.z(), 0.0001D);
        assertEquals(0.0F, pose.yaw(), 0.0001F);
        assertEquals(60.0F, pose.pitch(), 0.0001F);
    }

    @Test
    void planningCameraDragAndPanMutateVirtualCameraOnly() {
        BlueprintPlanningCameraState state = new BlueprintPlanningCameraState();
        state.initialize(0.0D, 80.0D, 0.0D, 0.0F, 72.0F, 32.0D);

        state.pan(true, false, false, false, false);
        state.rotateFromDrag(20.0D, -10.0D);
        state.zoom(-2.0D);

        assertEquals(0.0D, state.focusX(), 0.0001D);
        assertEquals(0.75D, state.focusZ(), 0.0001D);
        assertEquals(-7.0F, state.yaw(), 0.0001F);
        assertEquals(74.5F, state.pitch(), 0.0001F);
        assertEquals(40.0D, state.distance(), 0.0001D);
    }

    @Test
    void freeFlightCameraMovesAlongCameraPitchAndYaw() {
        BlueprintPlanningCameraState state = new BlueprintPlanningCameraState();
        state.initialize(0.0D, 80.0D, 0.0D, 90.0F, 60.0F, 32.0D);

        state.fly(true, false, false, false, false, false, false);

        assertEquals(0.375D, state.focusX(), 0.0001D);
        assertEquals(79.3505D, state.focusY(), 0.0001D);
        assertEquals(0.0D, state.focusZ(), 0.0001D);

        state.fly(false, false, false, false, true, false, false);

        assertEquals(0.375D, state.focusX(), 0.0001D);
        assertEquals(80.1005D, state.focusY(), 0.0001D);
        assertEquals(0.0D, state.focusZ(), 0.0001D);
    }

    @Test
    void planningCameraDragPansLikeGrabbingTheWorld() {
        BlueprintPlanningCameraState state = new BlueprintPlanningCameraState();
        state.initialize(0.0D, 80.0D, 0.0D, 0.0F, 72.0F, 32.0D);

        state.panByDrag(20.0D, -10.0D);

        assertEquals(2.5D, state.focusX(), 0.0001D);
        assertEquals(1.25D, state.focusZ(), 0.0001D);
    }

    @Test
    void planningAnchorCentersBlueprintFootprintAndRaisesAboveTerrainColumns() {
        BlueprintDocument document = document(List.of(
                block("floor_0", 0, 0, 0),
                block("floor_1", 1, 0, 0),
                block("water", 1, 1, 0)));

        Vec3i anchor = BlueprintPlanningAnchors.forFocus(
                document,
                Transform.identity,
                Map.of(),
                10.5D,
                -64.0D,
                20.5D,
                (x, z) -> x == 11 && z == 20 ? 70 : 64,
                -64,
                320);

        assertEquals(new Vec3i(10, 70, 20), anchor);
    }

    @Test
    void planningScreenRoutesSelectionClipboardShortcutsThroughBridge() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        BlueprintPlanningScreen screen = new BlueprintPlanningScreen(bridge, new BlueprintTopDownCamera(bridge));
        bridge.setBlueprintModeEnabled(true);
        bridge.handleCoreAction(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        bridge.handleCoreAction(InteractionAction.commitSelection(new Vec3i(1, 0, 1)));

        screen.keyPressed(GLFW.GLFW_KEY_C, 0, 0);

        assertTrue(bridge.selectedBlueprint().isPresent());
        assertEquals("Selection copied to blueprint clipboard", bridge.statusMessage());
    }

    @Test
    void planningAnchorCreatesPreviewWhenBlueprintWasSelectedWithoutVanillaTarget() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        Vec3i planningAnchor = new Vec3i(32, 72, -11);

        bridge.enterTopDownBlueprintMode(true);
        bridge.updatePlanningPlacementAnchor(planningAnchor);

        assertTrue(bridge.currentPreview().isPresent());
        assertEquals(planningAnchor, bridge.currentPreview().orElseThrow().preview().anchor());
    }

    @Test
    void selectingBlueprintInPlanningModeUsesPlanningAnchorBeforeVanillaHitResult() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        Vec3i planningAnchor = new Vec3i(-8, 65, 24);
        bridge.enterTopDownBlueprintMode(false);
        bridge.updatePlanningPlacementAnchor(planningAnchor);

        bridge.selectBlueprint(bridge.library().first());

        assertTrue(bridge.currentPreview().isPresent());
        assertEquals(planningAnchor, bridge.currentPreview().orElseThrow().preview().anchor());
    }

    @Test
    void planningAnchorUpdatesDoNotMoveExistingPreview() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        Vec3i initialAnchor = new Vec3i(4, 70, -9);
        Vec3i cameraAnchor = new Vec3i(18, 72, 6);
        bridge.enterTopDownBlueprintMode(false);
        bridge.updatePlanningPlacementAnchor(initialAnchor);
        bridge.selectBlueprint(bridge.library().first());

        bridge.updatePlanningPlacementAnchor(cameraAnchor);

        assertTrue(bridge.currentPreview().isPresent());
        assertEquals(initialAnchor, bridge.currentPreview().orElseThrow().preview().anchor());

        bridge.movePreviewByViewDelta(1, 0);

        assertEquals(new Vec3i(3, 70, -9), bridge.currentPreview().orElseThrow().preview().anchor());
    }

    @Test
    void planningViewSuppressesFirstPersonHandRendering() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();
        BlueprintTopDownCamera camera = new BlueprintTopDownCamera(bridge);

        assertFalse(camera.shouldSuppressHandRendering());

        bridge.enterTopDownBlueprintMode(false);

        assertTrue(camera.shouldSuppressHandRendering());

        bridge.cycleViewMode();

        assertFalse(camera.shouldSuppressHandRendering());
    }

    @Test
    void planningCameraModeTogglesBetweenFactoryAndFreeFlight() {
        BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createForTests();

        assertEquals(BlueprintPlanningCameraMode.factory, bridge.planningCameraMode());

        bridge.togglePlanningCameraMode();

        assertEquals(BlueprintPlanningCameraMode.freeFlight, bridge.planningCameraMode());
        assertEquals("Planning camera: Free flight", bridge.statusMessage());

        bridge.togglePlanningCameraMode();

        assertEquals(BlueprintPlanningCameraMode.factory, bridge.planningCameraMode());
        assertEquals("Planning camera: Factory", bridge.statusMessage());
    }

    private static KeyMapping key(String id) {
        return new KeyMapping(
                id,
                KeyConflictContext.UNIVERSAL,
                KeyModifier.NONE,
                InputConstants.Type.KEYSYM,
                GLFW.GLFW_KEY_Q,
                BlueprintKeyMappings.category);
    }

    private static BlueprintDocument document(List<BlueprintNode> nodes) {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", nodes, List.of(), List.of(), Map.of())),
                Map.of(NeoForgeBlockPlacementAdapter.nodeTypeKey.toString(), "1"));
    }

    private static BlueprintNode block(String id, int x, int y, int z) {
        return new BlueprintNode(
                id,
                NeoForgeBlockPlacementAdapter.nodeTypeKey,
                new Vec3i(x, y, z),
                Transform.identity,
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                null,
                PlacementStrategy.requireEmpty,
                List.of());
    }
}
