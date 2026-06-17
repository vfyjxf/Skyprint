package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.neoforge.BlueprintClientConfig;
import dev.vfyjxf.skyprint.neoforge.item.BlueprintItems;

import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.player.Input;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

import java.util.Map;

public final class BlueprintTopDownCamera {
    private final BlueprintClientInteractionBridge bridge;
    private final BlueprintPlanningCameraState planningCamera = new BlueprintPlanningCameraState();
    private final PlanningPlayerPose playerPose = new PlanningPlayerPose();
    private CameraType previousCameraType;
    private Entity previousCameraEntity;
    private Entity planningCameraEntity;
    private BlueprintViewMode distanceMode;
    private double distanceOverride = Double.NaN;
    private int lockedHotbarSlot = -1;
    private boolean panUp;
    private boolean panDown;
    private boolean panLeft;
    private boolean panRight;
    private boolean fastPan;
    private boolean flyUp;
    private boolean flyDown;

    public BlueprintTopDownCamera(BlueprintClientInteractionBridge bridge) {
        this.bridge = bridge;
    }

    public boolean isActive() {
        return bridge.isBlueprintModeEnabled() && bridge.viewMode().usesCameraOverride();
    }

    public void tick() {
        Minecraft minecraft = Minecraft.getInstance();
        if (!isActive() || minecraft == null || minecraft.player == null || minecraft.options == null) {
            closePlanningScreen(minecraft);
            restorePlanningCamera(minecraft);
            restoreCameraType(minecraft);
            resetTransientState();
            return;
        }
        if (bridge.viewMode() == BlueprintViewMode.planning) {
            ensurePlanningScreen(minecraft);
            initializePlanningFocus(minecraft);
            playerPose.restore(minecraft.player);
            lockPlayerHotbarSlot(minecraft.player);
            ensurePlanningCamera(minecraft);
            pollPlanningCameraInput(minecraft);
            updatePlanningCameraPose(minecraft);
        } else {
            closePlanningScreen(minecraft);
            restorePlanningCamera(minecraft);
            resetPlanningInputState();
        }
        if (bridge.viewMode() != BlueprintViewMode.planning && BlueprintClientConfig.forceThirdPersonTopDown()) {
            ensureThirdPersonCamera(minecraft.options);
        }
    }

    public void handleToolUse(InputEvent.InteractionKeyMappingTriggered event) {
        if (isActive() && bridge.viewMode() == BlueprintViewMode.planning) {
            event.setSwingHand(false);
            event.setCanceled(true);
            return;
        }
        if (!event.isUseItem() || !BlueprintClientConfig.toolEntersTopDownMode()) {
            return;
        }
        Minecraft minecraft = Minecraft.getInstance();
        if (!isHeldBlueprintTool(minecraft, event.getHand())) {
            return;
        }
        bridge.enterTopDownBlueprintMode(BlueprintClientConfig.selectFirstBlueprintOnToolUse());
        event.setSwingHand(true);
        event.setCanceled(true);
    }

    public void handleCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        if (!isActive()) {
            return;
        }
        if (bridge.viewMode() == BlueprintViewMode.planning) {
            event.setYaw(planningCamera.yaw());
            event.setPitch(planningCamera.pitch());
        } else {
            event.setPitch((float) BlueprintClientConfig.followCameraPitch());
        }
        event.setRoll(0.0F);
    }

    public void handleCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        if (isActive() && bridge.viewMode() != BlueprintViewMode.planning) {
            event.setDistance((float) cameraDistance(bridge.viewMode()));
        }
    }

    public void handleMouseScroll(InputEvent.MouseScrollingEvent event) {
        if (!isActive() || Minecraft.getInstance().screen != null) {
            return;
        }
        boolean handled = false;
        if (bridge.viewMode() == BlueprintViewMode.planning && event.getScrollDeltaX() != 0.0D) {
            rotatePlanningCameraYaw(-event.getScrollDeltaX() * BlueprintClientConfig.topDownTrackpadYawStep());
            handled = true;
        }
        if (event.getScrollDeltaY() != 0.0D) {
            if (bridge.viewMode() == BlueprintViewMode.planning && (event.isRightDown() || event.isMiddleDown())) {
                planningCamera.rotateFromDrag(0.0D,
                        event.getScrollDeltaY() * BlueprintClientConfig.topDownTrackpadPitchStep());
                bridge.setPlanningViewYaw(planningCamera.yaw());
            } else {
                if (bridge.viewMode() == BlueprintViewMode.planning) {
                    planningCamera.zoom(event.getScrollDeltaY());
                } else {
                    distanceOverride = clampDistance(cameraDistance(bridge.viewMode())
                            - event.getScrollDeltaY() * BlueprintClientConfig.topDownScrollStep());
                }
            }
            handled = true;
        }
        if (handled) {
            event.setCanceled(true);
        }
    }

    public void handleMovementInput(MovementInputUpdateEvent event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (!isPlanningModeActive(minecraft)) {
            return;
        }
        clearMovementInput(event.getInput());
    }

    public void handleRenderHand(RenderHandEvent event) {
        if (shouldSuppressHandRendering()) {
            event.setCanceled(true);
        }
    }

    boolean shouldSuppressHandRendering() {
        return isActive() && bridge.viewMode() == BlueprintViewMode.planning;
    }

    void setKeyboardPan(boolean up, boolean down, boolean left, boolean right, boolean fast, boolean verticalUp) {
        panUp = up;
        panDown = down;
        panLeft = left;
        panRight = right;
        fastPan = fast;
        flyUp = verticalUp;
        flyDown = fast;
    }

    void rotatePlanningCameraFromDrag(double dragX, double dragY) {
        if (!isActive()) {
            return;
        }
        planningCamera.rotateFromDrag(dragX, dragY);
        bridge.setPlanningViewYaw(planningCamera.yaw());
    }

    void rotatePlanningCameraYaw(double degrees) {
        if (!isActive()) {
            return;
        }
        planningCamera.rotateYaw(degrees);
        bridge.setPlanningViewYaw(planningCamera.yaw());
    }

    void panPlanningCameraFromDrag(double dragX, double dragY) {
        if (!isActive()) {
            return;
        }
        planningCamera.panByDrag(dragX, dragY);
    }

    void zoomPlanningCamera(double scrollDeltaY) {
        if (!isActive()) {
            return;
        }
        planningCamera.zoom(scrollDeltaY);
    }

    double cameraDistance(BlueprintViewMode viewMode) {
        if (Double.isNaN(distanceOverride) || distanceMode != viewMode) {
            distanceMode = viewMode;
            distanceOverride = switch (viewMode) {
                case planning -> BlueprintClientConfig.topDownCameraDistance();
                case followPlayer -> BlueprintClientConfig.followCameraDistance();
                case vanilla -> BlueprintClientConfig.topDownCameraDistance();
            };
        }
        return clampDistance(distanceOverride);
    }

    static double clampDistance(double distance) {
        return Math.max(8.0D, Math.min(96.0D, distance));
    }

    static float clampPitch(double pitch) {
        double minPitch = Math.min(BlueprintClientConfig.topDownCameraMinPitch(),
                BlueprintClientConfig.topDownCameraMaxPitch());
        double maxPitch = Math.max(BlueprintClientConfig.topDownCameraMinPitch(),
                BlueprintClientConfig.topDownCameraMaxPitch());
        return (float) Mth.clamp(pitch, minPitch, maxPitch);
    }

    private void ensureThirdPersonCamera(Options options) {
        if (previousCameraType == null) {
            previousCameraType = options.getCameraType();
        }
        if (options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
            options.setCameraType(CameraType.THIRD_PERSON_BACK);
        }
    }

    private void restoreCameraType(Minecraft minecraft) {
        if (previousCameraType == null || minecraft == null || minecraft.options == null) {
            return;
        }
        minecraft.options.setCameraType(previousCameraType);
        previousCameraType = null;
    }

    private void ensurePlanningScreen(Minecraft minecraft) {
        if (minecraft.screen == null) {
            minecraft.setScreen(new BlueprintPlanningScreen(bridge, this));
        }
    }

    private static void closePlanningScreen(Minecraft minecraft) {
        if (BlueprintPlanningScreen.isPlanningScreen(minecraft)) {
            minecraft.setScreen(null);
        }
    }

    private void ensurePlanningCamera(Minecraft minecraft) {
        if (minecraft.level == null) {
            return;
        }
        if (planningCameraEntity == null || planningCameraEntity.level() != minecraft.level) {
            restorePlanningCamera(minecraft);
            planningCameraEntity = EntityType.MARKER.create(minecraft.level);
            if (planningCameraEntity == null) {
                return;
            }
            planningCameraEntity.noPhysics = true;
            planningCameraEntity.noCulling = true;
            planningCameraEntity.setNoGravity(true);
        }
        if (minecraft.getCameraEntity() != planningCameraEntity) {
            previousCameraEntity = minecraft.getCameraEntity();
            minecraft.setCameraEntity(planningCameraEntity);
        }
    }

    private void restorePlanningCamera(Minecraft minecraft) {
        if (minecraft == null || planningCameraEntity == null) {
            previousCameraEntity = null;
            planningCameraEntity = null;
            return;
        }
        if (minecraft.getCameraEntity() == planningCameraEntity) {
            minecraft.setCameraEntity(previousCameraEntity == null || previousCameraEntity.isRemoved()
                    ? minecraft.player
                    : previousCameraEntity);
        }
        planningCameraEntity.discard();
        planningCameraEntity = null;
        previousCameraEntity = null;
        planningCamera.reset();
    }

    private void initializePlanningFocus(Minecraft minecraft) {
        if (planningCamera.initialized()) {
            return;
        }
        Vec3i anchor = bridge.currentPreviewAnchor()
                .or(bridge::currentPlacementAnchor)
                .orElseGet(() -> playerAnchor(minecraft.player));
        planningCamera.initialize(
                anchor.x() + 0.5D,
                anchor.y() + 0.5D,
                anchor.z() + 0.5D,
                bridge.planningViewYaw(),
                (float) BlueprintClientConfig.topDownCameraPitch(),
                BlueprintClientConfig.topDownCameraDistance());
    }

    private void lockPlayerHotbarSlot(LocalPlayer player) {
        if (lockedHotbarSlot < 0) {
            lockedHotbarSlot = player.getInventory().selected;
            return;
        }
        if (player.getInventory().selected != lockedHotbarSlot) {
            player.getInventory().selected = lockedHotbarSlot;
        }
    }

    private void updatePlanningCameraPose(Minecraft minecraft) {
        if (planningCameraEntity == null) {
            return;
        }
        planningCamera.setFocusY(clampCameraY(minecraft, planningCamera.focusY()));
        BlueprintPlanningCameraState.CameraPose pose = planningCamera.pose();
        planningCameraEntity.moveTo(pose.x(), pose.y(), pose.z(), pose.yaw(), pose.pitch());
        planningCameraEntity.setOldPosAndRot();
    }

    private static boolean isHeldBlueprintTool(Minecraft minecraft, InteractionHand hand) {
        if (minecraft == null || minecraft.player == null) {
            return false;
        }
        ItemStack stack = minecraft.player.getItemInHand(hand);
        return stack.is(BlueprintItems.blueprintTool.asItem());
    }

    private boolean isPlanningModeActive(Minecraft minecraft) {
        return isActive()
                && bridge.viewMode() == BlueprintViewMode.planning
                && minecraft != null
                && minecraft.player != null;
    }

    private void pollPlanningCameraInput(Minecraft minecraft) {
        if (!isPlanningModeActive(minecraft) || minecraft.options == null) {
            return;
        }
        if (bridge.planningCameraMode() == BlueprintPlanningCameraMode.freeFlight) {
            planningCamera.fly(panUp, panDown, panLeft, panRight, flyUp, flyDown, false);
            planningCamera.setFocusY(clampCameraY(minecraft, planningCamera.focusY()));
        } else {
            planningCamera.pan(panUp, panDown, panLeft, panRight, fastPan);
            planningCamera.setFocusY(terrainFocusY(minecraft, planningCamera.focusX(), planningCamera.focusY(),
                    planningCamera.focusZ()));
        }
        bridge.updatePlanningPlacementAnchor(planningAnchorFromFocus(minecraft, planningCamera, bridge));
    }

    private static Vec3i playerAnchor(LocalPlayer player) {
        BlockPos position = player.blockPosition();
        return new Vec3i(position.getX(), position.getY(), position.getZ());
    }

    private static Vec3i planningAnchorFromFocus(
            Minecraft minecraft,
            BlueprintPlanningCameraState camera,
            BlueprintClientInteractionBridge bridge) {
        return bridge.selectedBlueprint()
                .map(document -> terrainAlignedAnchor(minecraft, camera, bridge, document))
                .orElseGet(() -> new Vec3i(Mth.floor(camera.focusX()), Mth.floor(camera.focusY()),
                        Mth.floor(camera.focusZ())));
    }

    private static Vec3i terrainAlignedAnchor(
            Minecraft minecraft,
            BlueprintPlanningCameraState camera,
            BlueprintClientInteractionBridge bridge,
            BlueprintDocument document) {
        if (minecraft.level == null) {
            return new Vec3i(Mth.floor(camera.focusX()), Mth.floor(camera.focusY()), Mth.floor(camera.focusZ()));
        }
        return BlueprintPlanningAnchors.forFocus(
                document,
                bridge.currentResult().preview()
                        .map(preview -> preview.toPlacementIntent().transform())
                        .orElse(Transform.identity),
                bridge.currentResult().preview()
                        .map(preview -> preview.layerOffsets())
                        .orElse(Map.of()),
                camera.focusX(),
                camera.focusY(),
                camera.focusZ(),
                (x, z) -> terrainHeight(minecraft, x, z, Mth.floor(camera.focusY())),
                minecraft.level.getMinBuildHeight(),
                minecraft.level.getMaxBuildHeight());
    }

    private static double terrainFocusY(Minecraft minecraft, double x, double fallbackY, double z) {
        if (minecraft.level == null) {
            return fallbackY;
        }
        int blockX = Mth.floor(x);
        int blockZ = Mth.floor(z);
        int y = terrainHeight(minecraft, blockX, blockZ, Mth.floor(fallbackY));
        return Mth.clamp(y + 0.5D, minecraft.level.getMinBuildHeight(), minecraft.level.getMaxBuildHeight());
    }

    private static int terrainHeight(Minecraft minecraft, int blockX, int blockZ, int fallbackY) {
        if (minecraft.level == null) {
            return fallbackY;
        }
        int sectionX = SectionPos.blockToSectionCoord(blockX);
        int sectionZ = SectionPos.blockToSectionCoord(blockZ);
        if (!minecraft.level.hasChunk(sectionX, sectionZ)) {
            return fallbackY;
        }
        return minecraft.level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, blockX, blockZ);
    }

    private static double clampCameraY(Minecraft minecraft, double y) {
        if (minecraft.level == null) {
            return y;
        }
        return Mth.clamp(y, minecraft.level.getMinBuildHeight(), minecraft.level.getMaxBuildHeight());
    }

    private void resetTransientState() {
        distanceOverride = Double.NaN;
        distanceMode = null;
        planningCamera.reset();
        resetPlanningInputState();
    }

    private void resetPlanningInputState() {
        playerPose.reset();
        lockedHotbarSlot = -1;
        setKeyboardPan(false, false, false, false, false, false);
    }

    private static void clearMovementInput(Input input) {
        input.leftImpulse = 0.0F;
        input.forwardImpulse = 0.0F;
        input.up = false;
        input.down = false;
        input.left = false;
        input.right = false;
        input.jumping = false;
        input.shiftKeyDown = false;
    }

}
