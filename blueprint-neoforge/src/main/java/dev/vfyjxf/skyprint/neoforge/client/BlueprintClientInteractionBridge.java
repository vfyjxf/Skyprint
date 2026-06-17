package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.InteractionAction;
import dev.vfyjxf.skyprint.core.interaction.InteractionController;
import dev.vfyjxf.skyprint.core.interaction.InteractionMode;
import dev.vfyjxf.skyprint.core.interaction.InteractionResult;
import dev.vfyjxf.skyprint.core.interaction.PastePreview;
import dev.vfyjxf.skyprint.core.interaction.SelectionCaptureService;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.neoforge.network.BlueprintBuildRequestPayload;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.PauseScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.settings.KeyModifier;
import net.neoforged.neoforge.network.PacketDistributor;

import org.lwjgl.glfw.GLFW;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

public final class BlueprintClientInteractionBridge {
    private final InteractionController controller;
    private final MinecraftTargetAdapter targetAdapter;
    private final ClientBlueprintLibrary library;
    private boolean blueprintModeEnabled;
    private BlueprintViewMode viewMode = BlueprintViewMode.vanilla;
    private BlueprintControlMode controlMode = BlueprintControlMode.player;
    private BlueprintPlanningCameraMode planningCameraMode = BlueprintPlanningCameraMode.factory;
    private float planningViewYaw;
    private InteractionResult currentResult;
    private BlueprintDocument selectedBlueprint;
    private String statusMessage = "Blueprint mode disabled";
    private PastePreview cachedPreviewSource;
    private ClientBlueprintPreview cachedPreview;
    private Vec3i planningPlacementAnchor;

    public BlueprintClientInteractionBridge(
            SelectionCaptureService captureService,
            MinecraftTargetAdapter targetAdapter,
            ClientBlueprintLibrary library) {
        this.controller = new InteractionController(Objects.requireNonNull(captureService, "captureService"));
        this.targetAdapter = Objects.requireNonNull(targetAdapter, "targetAdapter");
        this.library = Objects.requireNonNull(library, "library");
        this.currentResult = new InteractionResult(InteractionMode.idle, null, null, null, null, List.of());
    }

    public static BlueprintClientInteractionBridge createForTests() {
        return new BlueprintClientInteractionBridge(
                new ClientSelectionCaptureService(),
                new MinecraftTargetAdapter(),
                ClientBlueprintLibrary.developmentDefaults());
    }

    public static BlueprintClientInteractionBridge createDefault() {
        return new BlueprintClientInteractionBridge(
                new MinecraftBlueprintCaptureService(Minecraft.getInstance()),
                new MinecraftTargetAdapter(),
                ClientBlueprintLibrary.developmentDefaults());
    }

    public ClientBlueprintLibrary library() {
        return library;
    }

    public boolean isBlueprintModeEnabled() {
        return blueprintModeEnabled;
    }

    public void setBlueprintModeEnabled(boolean blueprintModeEnabled) {
        this.blueprintModeEnabled = blueprintModeEnabled;
        if (!blueprintModeEnabled) {
            viewMode = BlueprintViewMode.vanilla;
            controlMode = BlueprintControlMode.player;
        }
    }

    public boolean isTopDownModeEnabled() {
        return viewMode == BlueprintViewMode.planning;
    }

    public BlueprintViewMode viewMode() {
        return viewMode;
    }

    public BlueprintControlMode controlMode() {
        return controlMode;
    }

    public BlueprintPlanningCameraMode planningCameraMode() {
        return planningCameraMode;
    }

    public void togglePlanningCameraMode() {
        planningCameraMode = planningCameraMode.next();
        statusMessage = "Planning camera: " + planningCameraMode.displayName();
    }

    public int planningViewQuarterTurns() {
        return Math.floorMod(Math.round(planningViewYaw / 90.0F), 4);
    }

    public float planningViewYaw() {
        return planningViewYaw;
    }

    public void enterTopDownBlueprintMode(boolean selectFirstBlueprint) {
        blueprintModeEnabled = true;
        viewMode = BlueprintViewMode.planning;
        controlMode = BlueprintControlMode.blueprintCursor;
        if (selectedBlueprint == null && selectFirstBlueprint && !library.documents().isEmpty()) {
            selectBlueprint(library.first());
        }
        refreshPreviewFromCurrentTarget();
        statusMessage = selectedBlueprint == null
                ? "Top-down blueprint mode enabled"
                : "Top-down blueprint mode: " + selectedBlueprint.name();
    }

    public void exitTopDownBlueprintMode() {
        viewMode = BlueprintViewMode.vanilla;
        controlMode = BlueprintControlMode.player;
    }

    public void cycleViewMode() {
        if (!blueprintModeEnabled) {
            blueprintModeEnabled = true;
        }
        viewMode = viewMode.next();
        if (viewMode == BlueprintViewMode.planning) {
            controlMode = BlueprintControlMode.blueprintCursor;
        } else if (viewMode == BlueprintViewMode.vanilla) {
            controlMode = BlueprintControlMode.player;
        }
        statusMessage = "Blueprint view: " + viewMode.displayName();
    }

    public void toggleControlMode() {
        if (!blueprintModeEnabled) {
            blueprintModeEnabled = true;
        }
        if (viewMode == BlueprintViewMode.planning) {
            controlMode = BlueprintControlMode.blueprintCursor;
            statusMessage = "Planning view keeps player controls locked";
            return;
        }
        controlMode = controlMode.next();
        statusMessage = "Blueprint control: " + controlMode.displayName();
    }

    public void rotatePlanningView(int quarterTurns) {
        adjustPlanningViewYaw(quarterTurns * 90.0D);
    }

    public void adjustPlanningViewYaw(double degrees) {
        planningViewYaw = normalizeYaw((float) (planningViewYaw + degrees));
        statusMessage = "Blueprint view yaw: " + Math.round(planningViewYaw) + " deg";
    }

    void setPlanningViewYaw(float yaw) {
        planningViewYaw = normalizeYaw(yaw);
        statusMessage = "Blueprint view yaw: " + Math.round(planningViewYaw) + " deg";
    }

    public InteractionResult movePreviewByViewDelta(int localX, int localZ) {
        Vec3i delta = BlueprintPlanningDirectionAxis.cameraRelativeDelta(localX, localZ, planningViewYaw);
        InteractionResult result = handleCoreAction(InteractionAction.movePreviewBy(delta));
        if (result.preview().isPresent()) {
            statusMessage = "Moved blueprint preview by " + delta.x() + " " + delta.z();
        }
        return result;
    }

    public InteractionResult currentResult() {
        return currentResult;
    }

    public Optional<BlueprintDocument> selectedBlueprint() {
        return Optional.ofNullable(selectedBlueprint);
    }

    public String statusMessage() {
        return statusMessage;
    }

    public InteractionResult handleCoreAction(InteractionAction action) {
        currentResult = controller.handle(action);
        invalidatePreviewCache();
        if (!currentResult.diagnostics().isEmpty()) {
            statusMessage = currentResult.diagnostics().getLast();
        }
        return currentResult;
    }

    public InteractionResult selectBlueprint(BlueprintDocument document) {
        blueprintModeEnabled = true;
        selectedBlueprint = Objects.requireNonNull(document, "document");
        statusMessage = "Selected " + document.name();
        currentResult = controller.handle(InteractionAction.loadClipboard(document, ClipboardMode.copy));
        invalidatePreviewCache();
        currentPlacementAnchor()
                .ifPresent(target -> {
                    currentResult = controller.handle(InteractionAction.pasteClipboard(target));
                    invalidatePreviewCache();
                });
        return currentResult;
    }

    public void clearSelectedBlueprint() {
        clearSelectedBlueprint("Blueprint selection cleared");
    }

    public void openLibraryScreen() {
        Minecraft.getInstance().setScreen(new BlueprintLibraryScreen(this));
    }

    public Optional<ClientBlueprintPreview> currentPreview() {
        Optional<PastePreview> preview = currentResult.preview();
        if (preview.isEmpty()) {
            cachedPreviewSource = null;
            cachedPreview = null;
            return Optional.empty();
        }
        PastePreview source = preview.get();
        if (!source.equals(cachedPreviewSource)) {
            cachedPreviewSource = source;
            cachedPreview = ClientBlueprintPreview.from(source);
        }
        return Optional.of(cachedPreview);
    }

    public boolean onKeyInput(InputEvent.Key event) {
        if (!isActionStartOrRepeat(event)) {
            return false;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.screen != null) {
            return false;
        }
        if (matches(event, BlueprintKeyMappings.openLibrary)) {
            openLibraryScreen();
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.openLibrary);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.toggleMode)) {
            setBlueprintModeEnabled(!blueprintModeEnabled);
            statusMessage = blueprintModeEnabled ? "Blueprint mode enabled" : "Blueprint mode disabled";
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.toggleMode);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.cancel) && hasSelectedBlueprintState()) {
            clearSelectedBlueprint("Blueprint selection cleared");
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.cancel);
            return true;
        }
        if (!blueprintModeEnabled) {
            return false;
        }
        if (matchesPress(event, BlueprintKeyMappings.cycleViewMode)) {
            cycleViewMode();
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.cycleViewMode);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.togglePlanningCameraMode)) {
            togglePlanningCameraMode();
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.togglePlanningCameraMode);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.toggleControlMode)) {
            toggleControlMode();
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.toggleControlMode);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.rotateViewLeft)) {
            if (isPlanningInputLocked()) {
                releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.rotateViewLeft);
                return true;
            }
            rotatePlanningView(-1);
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.rotateViewLeft);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.rotateViewRight)) {
            if (isPlanningInputLocked()) {
                releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.rotateViewRight);
                return true;
            }
            rotatePlanningView(1);
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.rotateViewRight);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.beginSelection)) {
            return handledTargetAction(minecraft, BlueprintKeyMappings.beginSelection, "No target for selection start",
                    InteractionAction::beginSelection);
        }
        if (matchesPress(event, BlueprintKeyMappings.commitSelection)) {
            return handledTargetAction(minecraft, BlueprintKeyMappings.commitSelection, "No target for selection end",
                    InteractionAction::commitSelection);
        }
        if (matchesPress(event, BlueprintKeyMappings.copy)) {
            copySelectionToClipboard();
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.copy);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.cut)) {
            cutSelectionToClipboard();
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.cut);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.paste)) {
            return handledTargetAction(minecraft, BlueprintKeyMappings.paste, "No target for blueprint paste",
                    InteractionAction::pasteClipboard);
        }
        if (matchesPress(event, BlueprintKeyMappings.build)) {
            requestBuild();
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.build);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.rotate)) {
            handleCoreAction(InteractionAction.rotatePreview());
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.rotate);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.mirror)) {
            handleCoreAction(InteractionAction.mirrorPreview());
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.mirror);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.moveStructureForward)) {
            movePreviewByViewDelta(0, -1);
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.moveStructureForward);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.moveStructureBackward)) {
            movePreviewByViewDelta(0, 1);
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.moveStructureBackward);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.moveStructureLeft)) {
            movePreviewByViewDelta(-1, 0);
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.moveStructureLeft);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.moveStructureRight)) {
            movePreviewByViewDelta(1, 0);
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.moveStructureRight);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.moveUp)) {
            handleCoreAction(InteractionAction.movePreviewUp());
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.moveUp);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.moveDown)) {
            handleCoreAction(InteractionAction.movePreviewDown());
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.moveDown);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.nextLayer)) {
            handleCoreAction(InteractionAction.nextPreviewLayer());
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.nextLayer);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.previousLayer)) {
            handleCoreAction(InteractionAction.previousPreviewLayer());
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.previousLayer);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.toggleLayerMode)) {
            handleCoreAction(InteractionAction.togglePreviewLayerMode());
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.toggleLayerMode);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.moveLayerUp)) {
            handleCoreAction(InteractionAction.movePreviewLayerUp());
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.moveLayerUp);
            return true;
        }
        if (matches(event, BlueprintKeyMappings.moveLayerDown)) {
            handleCoreAction(InteractionAction.movePreviewLayerDown());
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.moveLayerDown);
            return true;
        }
        if (matchesPress(event, BlueprintKeyMappings.cancel)) {
            clearSelectedBlueprint("Blueprint preview cancelled");
            releaseConflictingKeyMappings(minecraft, BlueprintKeyMappings.cancel);
            return true;
        }
        if (suppressLockedPlanningInput(event, minecraft)) {
            return true;
        }
        return false;
    }

    public void onClientTick(ClientTickEvent.Pre event) {
        if (!isPlanningInputLocked()) {
            return;
        }
        releaseLockedVanillaKeyMappings(Minecraft.getInstance());
    }

    public void onClientTick(ClientTickEvent.Post event) {
        if (!blueprintModeEnabled) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (selectedBlueprint == null) {
            return;
        }
        if (viewMode == BlueprintViewMode.planning && controlMode == BlueprintControlMode.blueprintCursor) {
            return;
        }
        refreshPreviewFromCurrentTarget();
    }

    public void onScreenOpening(ScreenEvent.Opening event) {
        if (!isPlanningInputLocked()) {
            return;
        }
        Screen screen = event.getNewScreen();
        if (screen == null || screen instanceof BlueprintPlanningScreen || screen instanceof BlueprintLibraryScreen
                || screen instanceof ChatScreen || screen instanceof PauseScreen) {
            return;
        }
        if (screen instanceof AbstractContainerScreen<?>) {
            event.setCanceled(true);
            statusMessage = "Blueprint planning view locked inventory controls";
        }
    }

    public void previewAt(Vec3i target) {
        Objects.requireNonNull(target, "target");
        Optional<PastePreview> preview = currentResult.preview();
        if (preview.isPresent()) {
            if (!preview.get().anchor().equals(target)) {
                handleCoreAction(InteractionAction.movePreview(target));
            }
            return;
        }
        handleCoreAction(InteractionAction.pasteClipboard(target));
    }

    public Optional<Vec3i> currentPreviewAnchor() {
        return currentResult.preview().map(PastePreview::anchor);
    }

    public Optional<Vec3i> currentPlacementAnchor() {
        if (viewMode == BlueprintViewMode.planning) {
            return Optional.ofNullable(planningPlacementAnchor);
        }
        return targetAdapter.currentPlacementAnchor(Minecraft.getInstance());
    }

    void updatePlanningPlacementAnchor(Vec3i anchor) {
        planningPlacementAnchor = Objects.requireNonNull(anchor, "anchor");
        if (viewMode == BlueprintViewMode.planning && selectedBlueprint != null && currentResult.preview().isEmpty()) {
            previewAt(anchor);
        }
    }

    public void requestBuild() {
        Optional<PastePreview> preview = currentResult.preview();
        if (preview.isEmpty()) {
            statusMessage = "No blueprint preview to build";
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.getConnection() == null) {
            statusMessage = "No server connection for blueprint build";
            return;
        }
        PastePreview current = preview.get();
        Vec3i anchor = current.toPlacementIntent().anchor();
        PacketDistributor.sendToServer(BlueprintBuildRequestPayload.withDocument(
                current.document(),
                new BlockPos(anchor.x(), anchor.y(), anchor.z()),
                current.rotation(),
                current.mirror(),
                current.layerOffsets()));
        statusMessage = "Build requested for " + current.document().name();
    }

    void beginSelectionAtCurrentTarget() {
        targetAction("No target for selection start", InteractionAction::beginSelection);
    }

    void commitSelectionAtCurrentTarget() {
        targetAction("No target for selection end", InteractionAction::commitSelection);
    }

    void copySelectionToClipboard() {
        handleCoreAction(InteractionAction.copySelection());
        currentResult.clipboard().ifPresent(clipboard -> selectedBlueprint = clipboard.document());
        statusMessage = currentResult.clipboard().isPresent()
                ? "Selection copied to blueprint clipboard"
                : statusMessage;
    }

    void cutSelectionToClipboard() {
        handleCoreAction(InteractionAction.cutSelection());
        currentResult.clipboard().ifPresent(clipboard -> selectedBlueprint = clipboard.document());
        statusMessage = currentResult.clipboard().isPresent()
                ? "Selection cut to blueprint clipboard"
                : statusMessage;
    }

    void pasteClipboardAtCurrentTarget() {
        targetAction("No target for blueprint paste", InteractionAction::pasteClipboard);
    }

    private void invalidatePreviewCache() {
        cachedPreviewSource = null;
        cachedPreview = null;
    }

    private boolean hasSelectedBlueprintState() {
        return selectedBlueprint != null || currentResult.preview().isPresent()
                || currentResult.clipboard().isPresent();
    }

    private void clearSelectedBlueprint(String message) {
        handleCoreAction(InteractionAction.cancel());
        if (currentResult.preview().isPresent()) {
            handleCoreAction(InteractionAction.cancel());
        }
        selectedBlueprint = null;
        blueprintModeEnabled = false;
        viewMode = BlueprintViewMode.vanilla;
        controlMode = BlueprintControlMode.player;
        planningPlacementAnchor = null;
        statusMessage = message;
        invalidatePreviewCache();
    }

    private void refreshPreviewFromCurrentTarget() {
        currentPlacementAnchor().ifPresent(this::previewAt);
    }

    private boolean suppressLockedPlanningInput(InputEvent.Key event, Minecraft minecraft) {
        if (!isPlanningInputLocked() || event.getAction() == InputConstants.RELEASE) {
            return false;
        }
        KeyMapping blocked = blockedVanillaKeyMapping(event, minecraft.options);
        if (blocked == null) {
            return false;
        }
        releaseMappingOnly(blocked);
        statusMessage = "Blueprint planning view locked player controls";
        return true;
    }

    private boolean isPlanningInputLocked() {
        return blueprintModeEnabled && viewMode == BlueprintViewMode.planning;
    }

    private static KeyMapping blockedVanillaKeyMapping(InputEvent.Key event, Options options) {
        if (options == null) {
            return null;
        }
        for (KeyMapping mapping : options.keyHotbarSlots) {
            if (physicalKeyMatches(event, mapping)) {
                return mapping;
            }
        }
        KeyMapping[] blocked = {
                options.keyInventory,
                options.keySwapOffhand,
                options.keyDrop,
                options.keyUse,
                options.keyAttack,
                options.keyPickItem,
                options.keySaveHotbarActivator,
                options.keyLoadHotbarActivator,
                options.keyTogglePerspective
        };
        for (KeyMapping mapping : blocked) {
            if (physicalKeyMatches(event, mapping)) {
                return mapping;
            }
        }
        return null;
    }

    private static void releaseLockedVanillaKeyMappings(Minecraft minecraft) {
        if (minecraft == null || minecraft.options == null) {
            return;
        }
        for (KeyMapping mapping : minecraft.options.keyHotbarSlots) {
            releaseMappingOnly(mapping);
        }
        releaseMappingOnly(minecraft.options.keyInventory);
        releaseMappingOnly(minecraft.options.keySwapOffhand);
        releaseMappingOnly(minecraft.options.keyDrop);
        releaseMappingOnly(minecraft.options.keyUse);
        releaseMappingOnly(minecraft.options.keyAttack);
        releaseMappingOnly(minecraft.options.keyPickItem);
        releaseMappingOnly(minecraft.options.keySaveHotbarActivator);
        releaseMappingOnly(minecraft.options.keyLoadHotbarActivator);
        releaseMappingOnly(minecraft.options.keyTogglePerspective);
    }

    private boolean targetAction(String missingTargetMessage, Function<Vec3i, InteractionAction> action) {
        Optional<Vec3i> target = targetAdapter.currentBlockTarget(Minecraft.getInstance());
        if (target.isEmpty()) {
            statusMessage = missingTargetMessage;
            return true;
        }
        handleCoreAction(action.apply(target.get()));
        return true;
    }

    private boolean handledTargetAction(
            Minecraft minecraft,
            KeyMapping mapping,
            String missingTargetMessage,
            Function<Vec3i, InteractionAction> action) {
        boolean handled = targetAction(missingTargetMessage, action);
        if (handled) {
            releaseConflictingKeyMappings(minecraft, mapping);
        }
        return handled;
    }

    private static boolean matchesPress(InputEvent.Key event, KeyMapping mapping) {
        return event.getAction() == InputConstants.PRESS && matches(event, mapping);
    }

    private static boolean matches(InputEvent.Key event, KeyMapping mapping) {
        return keyMappingMatches(event.getKey(), event.getScanCode(), event.getModifiers(), mapping);
    }

    static boolean keyMappingMatches(int keyCode, int scanCode, int modifiers, KeyMapping mapping) {
        InputConstants.Key key = InputConstants.getKey(keyCode, scanCode);
        return mapping.getKey().equals(key) && modifierMatches(modifiers, mapping.getKeyModifier());
    }

    private static boolean physicalKeyMatches(InputEvent.Key event, KeyMapping mapping) {
        return InputConstants.getKey(event.getKey(), event.getScanCode()).equals(mapping.getKey());
    }

    private static boolean isActionStartOrRepeat(InputEvent.Key event) {
        return event.getAction() == InputConstants.PRESS || event.getAction() == GLFW.GLFW_REPEAT;
    }

    private static boolean modifierMatches(InputEvent.Key event, KeyModifier modifier) {
        return modifierMatches(event.getModifiers(), modifier);
    }

    private static boolean modifierMatches(int modifiers, KeyModifier modifier) {
        return switch (modifier) {
            case NONE ->
                (modifiers
                        & (GLFW.GLFW_MOD_CONTROL
                                | GLFW.GLFW_MOD_SUPER
                                | GLFW.GLFW_MOD_SHIFT
                                | GLFW.GLFW_MOD_ALT)) == 0;
            case CONTROL -> (modifiers & (GLFW.GLFW_MOD_CONTROL | GLFW.GLFW_MOD_SUPER)) != 0;
            case SHIFT -> (modifiers & GLFW.GLFW_MOD_SHIFT) != 0;
            case ALT -> (modifiers & GLFW.GLFW_MOD_ALT) != 0;
        };
    }

    private static float normalizeYaw(float yaw) {
        return Mth.wrapDegrees(yaw);
    }

    static void releaseMappingOnly(KeyMapping mapping) {
        mapping.setDown(false);
        while (mapping.consumeClick()) {
            // Drain queued clicks from the mapping being blocked.
        }
    }

    static void releaseMappingsSharingKey(KeyMapping handled, KeyMapping[] mappings) {
        for (KeyMapping mapping : mappings) {
            if (mapping != handled && mapping.getKey().equals(handled.getKey())) {
                releaseMappingOnly(mapping);
            }
        }
    }

    private static void releaseConflictingKeyMappings(Minecraft minecraft, KeyMapping handled) {
        if (minecraft == null || minecraft.options == null) {
            return;
        }
        releaseMappingsSharingKey(handled, minecraft.options.keyMappings);
    }
}
