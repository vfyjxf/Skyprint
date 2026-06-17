package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.neoforge.BlueprintMod;

import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = BlueprintMod.modId, value = Dist.CLIENT)
public final class BlueprintClientRuntime {
    private static final BlueprintClientInteractionBridge bridge = BlueprintClientInteractionBridge.createDefault();
    private static final BlueprintPreviewRenderer previewRenderer = new BlueprintPreviewRenderer(bridge);
    private static final BlueprintHudRenderer hudRenderer = new BlueprintHudRenderer(bridge);
    private static final BlueprintTopDownCamera topDownCamera = new BlueprintTopDownCamera(bridge);

    private BlueprintClientRuntime() {
    }

    public static BlueprintClientInteractionBridge bridge() {
        return bridge;
    }

    @SubscribeEvent
    public static void onClientTickPre(ClientTickEvent.Pre event) {
        bridge.onClientTick(event);
    }

    @SubscribeEvent
    public static void onClientTickPost(ClientTickEvent.Post event) {
        bridge.onClientTick(event);
        topDownCamera.tick();
    }

    @SubscribeEvent
    public static void onKeyInput(InputEvent.Key event) {
        bridge.onKeyInput(event);
    }

    @SubscribeEvent
    public static void onScreenOpening(ScreenEvent.Opening event) {
        bridge.onScreenOpening(event);
    }

    @SubscribeEvent
    public static void onUseKey(InputEvent.InteractionKeyMappingTriggered event) {
        topDownCamera.handleToolUse(event);
    }

    @SubscribeEvent
    public static void onMouseScroll(InputEvent.MouseScrollingEvent event) {
        topDownCamera.handleMouseScroll(event);
    }

    @SubscribeEvent
    public static void onMovementInput(MovementInputUpdateEvent event) {
        topDownCamera.handleMovementInput(event);
    }

    @SubscribeEvent
    public static void onRenderHand(RenderHandEvent event) {
        topDownCamera.handleRenderHand(event);
    }

    @SubscribeEvent
    public static void onCameraAngles(ViewportEvent.ComputeCameraAngles event) {
        topDownCamera.handleCameraAngles(event);
    }

    @SubscribeEvent
    public static void onCameraDistance(CalculateDetachedCameraDistanceEvent event) {
        topDownCamera.handleCameraDistance(event);
    }

    @SubscribeEvent
    public static void onRenderLevel(RenderLevelStageEvent event) {
        previewRenderer.render(event);
    }

    @SubscribeEvent
    public static void onRenderGui(RenderGuiEvent.Post event) {
        hudRenderer.render(event);
    }
}
