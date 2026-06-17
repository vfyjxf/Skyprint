package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.interaction.InteractionAction;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Renderable;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import org.lwjgl.glfw.GLFW;

final class BlueprintPlanningScreen extends Screen {
    private static final int leftButton = GLFW.GLFW_MOUSE_BUTTON_LEFT;
    private static final int middleButton = GLFW.GLFW_MOUSE_BUTTON_MIDDLE;
    private static final int rightButton = GLFW.GLFW_MOUSE_BUTTON_RIGHT;

    private final BlueprintClientInteractionBridge bridge;
    private final BlueprintTopDownCamera camera;
    private boolean up;
    private boolean down;
    private boolean left;
    private boolean right;
    private boolean fast;
    private boolean verticalUp;

    BlueprintPlanningScreen(BlueprintClientInteractionBridge bridge, BlueprintTopDownCamera camera) {
        super(Component.literal("Blueprint Planning"));
        this.bridge = bridge;
        this.camera = camera;
    }

    static boolean isPlanningScreen(Minecraft minecraft) {
        return minecraft != null && minecraft.screen instanceof BlueprintPlanningScreen;
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        for (Renderable renderable : renderables) {
            renderable.render(graphics, mouseX, mouseY, partialTick);
        }
    }

    @Override
    public boolean keyPressed(int keyCode, int scanCode, int modifiers) {
        if (keyCode == InputConstants.KEY_ESCAPE) {
            bridge.clearSelectedBlueprint();
            return true;
        }
        if (setPanKey(keyCode, scanCode, true)) {
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.openLibrary)) {
            bridge.openLibraryScreen();
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.cycleViewMode)) {
            bridge.cycleViewMode();
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.togglePlanningCameraMode)) {
            bridge.togglePlanningCameraMode();
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.rotateViewLeft)) {
            camera.rotatePlanningCameraYaw(-90.0D);
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.rotateViewRight)) {
            camera.rotatePlanningCameraYaw(90.0D);
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.beginSelection)) {
            bridge.beginSelectionAtCurrentTarget();
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.commitSelection)) {
            bridge.commitSelectionAtCurrentTarget();
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.copy)) {
            bridge.copySelectionToClipboard();
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.cut)) {
            bridge.cutSelectionToClipboard();
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.paste)) {
            bridge.pasteClipboardAtCurrentTarget();
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.rotate)) {
            bridge.handleCoreAction(InteractionAction.rotatePreview());
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.mirror)) {
            bridge.handleCoreAction(InteractionAction.mirrorPreview());
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.build)) {
            bridge.requestBuild();
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.moveStructureForward)) {
            bridge.movePreviewByViewDelta(0, -1);
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.moveStructureBackward)) {
            bridge.movePreviewByViewDelta(0, 1);
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.moveStructureLeft)) {
            bridge.movePreviewByViewDelta(-1, 0);
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.moveStructureRight)) {
            bridge.movePreviewByViewDelta(1, 0);
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.moveUp)) {
            bridge.handleCoreAction(InteractionAction.movePreviewUp());
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.moveDown)) {
            bridge.handleCoreAction(InteractionAction.movePreviewDown());
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.nextLayer)) {
            bridge.handleCoreAction(InteractionAction.nextPreviewLayer());
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.previousLayer)) {
            bridge.handleCoreAction(InteractionAction.previousPreviewLayer());
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.toggleLayerMode)) {
            bridge.handleCoreAction(InteractionAction.togglePreviewLayerMode());
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.moveLayerUp)) {
            bridge.handleCoreAction(InteractionAction.movePreviewLayerUp());
            return true;
        }
        if (BlueprintClientInteractionBridge.keyMappingMatches(
                keyCode, scanCode, modifiers, BlueprintKeyMappings.moveLayerDown)) {
            bridge.handleCoreAction(InteractionAction.movePreviewLayerDown());
            return true;
        }
        return true;
    }

    @Override
    public boolean keyReleased(int keyCode, int scanCode, int modifiers) {
        if (setPanKey(keyCode, scanCode, false)) {
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return button == leftButton || button == middleButton || button == rightButton;
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return button == leftButton || button == middleButton || button == rightButton;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        if (button == rightButton) {
            camera.rotatePlanningCameraFromDrag(dragX, dragY);
            return true;
        }
        if (button == middleButton || button == leftButton) {
            camera.panPlanningCameraFromDrag(dragX, dragY);
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollDeltaX, double scrollDeltaY) {
        if (scrollDeltaX != 0.0D) {
            camera.rotatePlanningCameraFromDrag(scrollDeltaX * 12.0D, 0.0D);
        }
        if (scrollDeltaY != 0.0D) {
            camera.zoomPlanningCamera(scrollDeltaY);
        }
        return true;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return false;
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private boolean setPanKey(int keyCode, int scanCode, boolean pressed) {
        InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
        boolean handled = true;
        if (key.equals(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_W))) {
            up = pressed;
        } else if (key.equals(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_S))) {
            down = pressed;
        } else if (key.equals(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_A))) {
            left = pressed;
        } else if (key.equals(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_D))) {
            right = pressed;
        } else if (key.equals(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_SPACE))) {
            verticalUp = pressed;
        } else if (key.equals(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_LEFT_SHIFT))
                || key.equals(InputConstants.Type.KEYSYM.getOrCreate(GLFW.GLFW_KEY_RIGHT_SHIFT))) {
            fast = pressed;
        } else {
            handled = false;
        }
        if (handled) {
            camera.setKeyboardPan(up, down, left, right, fast, verticalUp);
        }
        return handled;
    }
}
