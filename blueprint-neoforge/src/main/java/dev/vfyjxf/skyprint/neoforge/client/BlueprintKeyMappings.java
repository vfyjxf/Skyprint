package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.neoforge.BlueprintMod;

import com.mojang.blaze3d.platform.InputConstants;

import net.minecraft.client.KeyMapping;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyModifier;

import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = BlueprintMod.modId, value = Dist.CLIENT)
public final class BlueprintKeyMappings {
    public static final String category = "key.categories.blueprint";

    public static final KeyMapping openLibrary = key("key.blueprint.open_library", GLFW.GLFW_KEY_G);
    public static final KeyMapping toggleMode = key("key.blueprint.toggle_mode", GLFW.GLFW_KEY_B);
    public static final KeyMapping cycleViewMode = key("key.blueprint.cycle_view_mode", GLFW.GLFW_KEY_V);
    public static final KeyMapping togglePlanningCameraMode = key("key.blueprint.toggle_planning_camera_mode",
            GLFW.GLFW_KEY_F);
    public static final KeyMapping toggleControlMode = key("key.blueprint.toggle_control_mode", GLFW.GLFW_KEY_TAB);
    public static final KeyMapping rotateViewLeft = key("key.blueprint.rotate_view_left", GLFW.GLFW_KEY_Q);
    public static final KeyMapping rotateViewRight = key("key.blueprint.rotate_view_right", GLFW.GLFW_KEY_E);
    public static final KeyMapping beginSelection = key("key.blueprint.begin_selection", GLFW.GLFW_KEY_Z);
    public static final KeyMapping commitSelection = key("key.blueprint.commit_selection", GLFW.GLFW_KEY_X);
    public static final KeyMapping copy = key("key.blueprint.copy", GLFW.GLFW_KEY_C);
    public static final KeyMapping cut = key("key.blueprint.cut", KeyModifier.CONTROL, GLFW.GLFW_KEY_X);
    public static final KeyMapping paste = key("key.blueprint.paste", KeyModifier.CONTROL, GLFW.GLFW_KEY_V);
    public static final KeyMapping build = key("key.blueprint.build", KeyModifier.CONTROL, GLFW.GLFW_KEY_ENTER);
    public static final KeyMapping cancel = key("key.blueprint.cancel", GLFW.GLFW_KEY_ESCAPE);
    public static final KeyMapping rotate = key("key.blueprint.rotate", GLFW.GLFW_KEY_R);
    public static final KeyMapping mirror = key("key.blueprint.mirror", GLFW.GLFW_KEY_H);
    public static final KeyMapping moveStructureForward = key("key.blueprint.move_structure_forward", GLFW.GLFW_KEY_UP);
    public static final KeyMapping moveStructureBackward = key("key.blueprint.move_structure_backward",
            GLFW.GLFW_KEY_DOWN);
    public static final KeyMapping moveStructureLeft = key("key.blueprint.move_structure_left", GLFW.GLFW_KEY_LEFT);
    public static final KeyMapping moveStructureRight = key("key.blueprint.move_structure_right", GLFW.GLFW_KEY_RIGHT);
    public static final KeyMapping moveUp = key("key.blueprint.move_up", GLFW.GLFW_KEY_U);
    public static final KeyMapping moveDown = key("key.blueprint.move_down", GLFW.GLFW_KEY_J);
    public static final KeyMapping previousLayer = key("key.blueprint.previous_layer", GLFW.GLFW_KEY_I);
    public static final KeyMapping nextLayer = key("key.blueprint.next_layer", GLFW.GLFW_KEY_O);
    public static final KeyMapping toggleLayerMode = key("key.blueprint.toggle_layer_mode", GLFW.GLFW_KEY_K);
    public static final KeyMapping moveLayerUp = key("key.blueprint.move_layer_up", GLFW.GLFW_KEY_EQUAL);
    public static final KeyMapping moveLayerDown = key("key.blueprint.move_layer_down", GLFW.GLFW_KEY_MINUS);

    private BlueprintKeyMappings() {
    }

    @SubscribeEvent
    public static void register(RegisterKeyMappingsEvent event) {
        event.register(openLibrary);
        event.register(toggleMode);
        event.register(cycleViewMode);
        event.register(togglePlanningCameraMode);
        event.register(toggleControlMode);
        event.register(rotateViewLeft);
        event.register(rotateViewRight);
        event.register(beginSelection);
        event.register(commitSelection);
        event.register(copy);
        event.register(cut);
        event.register(paste);
        event.register(build);
        event.register(cancel);
        event.register(rotate);
        event.register(mirror);
        event.register(moveStructureForward);
        event.register(moveStructureBackward);
        event.register(moveStructureLeft);
        event.register(moveStructureRight);
        event.register(moveUp);
        event.register(moveDown);
        event.register(nextLayer);
        event.register(previousLayer);
        event.register(toggleLayerMode);
        event.register(moveLayerUp);
        event.register(moveLayerDown);
    }

    private static KeyMapping key(String id, int keyCode) {
        return key(id, KeyModifier.NONE, keyCode);
    }

    private static KeyMapping key(String id, KeyModifier modifier, int keyCode) {
        return new KeyMapping(id, KeyConflictContext.IN_GAME, modifier, InputConstants.Type.KEYSYM, keyCode, category);
    }
}
