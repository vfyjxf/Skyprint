package dev.vfyjxf.skyprint.neoforge;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class BlueprintClientConfig {
    public static final ModConfigSpec spec;

    private static final boolean defaultToolEntersTopDownMode = true;
    private static final boolean defaultSelectFirstBlueprintOnToolUse = true;
    private static final boolean defaultForceThirdPersonTopDown = true;
    private static final double defaultTopDownCameraDistance = 32.0D;
    private static final double defaultTopDownCameraPitch = 72.0D;
    private static final double defaultTopDownCameraMinPitch = 50.0D;
    private static final double defaultTopDownCameraMaxPitch = 88.0D;
    private static final double defaultTopDownCameraPanSpeed = 0.75D;
    private static final double defaultTopDownMouseYawScale = 0.35D;
    private static final double defaultTopDownMousePitchScale = 0.25D;
    private static final double defaultTopDownMousePanScale = 1.0D / 6.0D;
    private static final double defaultTopDownTrackpadYawStep = 6.0D;
    private static final double defaultTopDownTrackpadPitchStep = 4.0D;
    private static final double defaultFollowCameraDistance = 18.0D;
    private static final double defaultFollowCameraPitch = 72.0D;
    private static final double defaultTopDownScrollStep = 4.0D;
    private static final int defaultBlueprintCursorFastStep = 4;
    private static final int defaultTopDownMoveRepeatTicks = 4;

    private static final ModConfigSpec.BooleanValue toolEntersTopDownModeValue;
    private static final ModConfigSpec.BooleanValue selectFirstBlueprintOnToolUseValue;
    private static final ModConfigSpec.BooleanValue forceThirdPersonTopDownValue;
    private static final ModConfigSpec.DoubleValue topDownCameraDistanceValue;
    private static final ModConfigSpec.DoubleValue topDownCameraPitchValue;
    private static final ModConfigSpec.DoubleValue topDownCameraMinPitchValue;
    private static final ModConfigSpec.DoubleValue topDownCameraMaxPitchValue;
    private static final ModConfigSpec.DoubleValue topDownCameraPanSpeedValue;
    private static final ModConfigSpec.DoubleValue topDownMouseYawScaleValue;
    private static final ModConfigSpec.DoubleValue topDownMousePitchScaleValue;
    private static final ModConfigSpec.DoubleValue topDownMousePanScaleValue;
    private static final ModConfigSpec.DoubleValue topDownTrackpadYawStepValue;
    private static final ModConfigSpec.DoubleValue topDownTrackpadPitchStepValue;
    private static final ModConfigSpec.DoubleValue followCameraDistanceValue;
    private static final ModConfigSpec.DoubleValue followCameraPitchValue;
    private static final ModConfigSpec.DoubleValue topDownScrollStepValue;
    private static final ModConfigSpec.IntValue blueprintCursorFastStepValue;
    private static final ModConfigSpec.IntValue topDownMoveRepeatTicksValue;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("topDownMode");
        toolEntersTopDownModeValue = builder
                .comment("Right-clicking the blueprint tool enters the factory-style top-down blueprint mode.")
                .define("toolEntersTopDownMode", defaultToolEntersTopDownMode);
        selectFirstBlueprintOnToolUseValue = builder
                .comment(
                        "When the tool enters blueprint mode with no active blueprint, select the first development blueprint.")
                .define("selectFirstBlueprintOnToolUse", defaultSelectFirstBlueprintOnToolUse);
        forceThirdPersonTopDownValue = builder
                .comment("Temporarily switch the camera to third person while top-down blueprint mode is active.")
                .define("forceThirdPersonTopDown", defaultForceThirdPersonTopDown);
        topDownCameraDistanceValue = builder
                .comment("Detached camera distance used by top-down blueprint mode.")
                .defineInRange("cameraDistance", defaultTopDownCameraDistance, 8.0D, 96.0D);
        topDownCameraPitchValue = builder
                .comment("Default camera pitch used by top-down blueprint mode.")
                .defineInRange("cameraPitch", defaultTopDownCameraPitch, 45.0D, 88.0D);
        topDownCameraMinPitchValue = builder
                .comment("Lowest allowed camera pitch in top-down blueprint mode.")
                .defineInRange("cameraMinPitch", defaultTopDownCameraMinPitch, 25.0D, 88.0D);
        topDownCameraMaxPitchValue = builder
                .comment("Highest allowed camera pitch in top-down blueprint mode.")
                .defineInRange("cameraMaxPitch", defaultTopDownCameraMaxPitch, 45.0D, 89.0D);
        topDownCameraPanSpeedValue = builder
                .comment("Camera focus movement per tick for WASD panning in top-down blueprint mode.")
                .defineInRange("cameraPanSpeed", defaultTopDownCameraPanSpeed, 0.1D, 8.0D);
        topDownMouseYawScaleValue = builder
                .comment("Yaw degrees applied per mouse drag pixel while rotating the top-down planning camera.")
                .defineInRange("mouseYawScale", defaultTopDownMouseYawScale, 0.01D, 3.0D);
        topDownMousePitchScaleValue = builder
                .comment("Pitch degrees applied per mouse drag pixel while rotating the top-down planning camera.")
                .defineInRange("mousePitchScale", defaultTopDownMousePitchScale, 0.01D, 3.0D);
        topDownMousePanScaleValue = builder
                .comment("Camera focus movement multiplier per mouse drag pixel while panning the top-down view.")
                .defineInRange("mousePanScale", defaultTopDownMousePanScale, 0.01D, 1.0D);
        topDownTrackpadYawStepValue = builder
                .comment("Yaw degrees applied per horizontal trackpad scroll step in top-down blueprint mode.")
                .defineInRange("trackpadYawStep", defaultTopDownTrackpadYawStep, 1.0D, 45.0D);
        topDownTrackpadPitchStepValue = builder
                .comment("Pitch degrees applied per vertical scroll step while a mouse button is held.")
                .defineInRange("trackpadPitchStep", defaultTopDownTrackpadPitchStep, 1.0D, 20.0D);
        followCameraDistanceValue = builder
                .comment("Detached camera distance used by follow-player blueprint view.")
                .defineInRange("followCameraDistance", defaultFollowCameraDistance, 6.0D, 64.0D);
        followCameraPitchValue = builder
                .comment("Camera pitch used by follow-player blueprint view.")
                .defineInRange("followCameraPitch", defaultFollowCameraPitch, 45.0D, 85.0D);
        topDownScrollStepValue = builder
                .comment("Camera distance change per mouse-wheel step while top-down blueprint mode is active.")
                .defineInRange("scrollDistanceStep", defaultTopDownScrollStep, 1.0D, 16.0D);
        blueprintCursorFastStepValue = builder
                .comment("Grid cells moved per input tick while holding sprint in blueprint cursor control.")
                .defineInRange("cursorFastStep", defaultBlueprintCursorFastStep, 2, 16);
        topDownMoveRepeatTicksValue = builder
                .comment("Repeat cooldown used by held layer and height movement keys in blueprint mode.")
                .defineInRange("moveRepeatTicks", defaultTopDownMoveRepeatTicks, 1, 20);
        builder.pop();
        spec = builder.build();
    }

    private BlueprintClientConfig() {
    }

    public static boolean toolEntersTopDownMode() {
        return read(toolEntersTopDownModeValue, defaultToolEntersTopDownMode);
    }

    public static boolean selectFirstBlueprintOnToolUse() {
        return read(selectFirstBlueprintOnToolUseValue, defaultSelectFirstBlueprintOnToolUse);
    }

    public static boolean forceThirdPersonTopDown() {
        return read(forceThirdPersonTopDownValue, defaultForceThirdPersonTopDown);
    }

    public static double topDownCameraDistance() {
        return read(topDownCameraDistanceValue, defaultTopDownCameraDistance);
    }

    public static double topDownCameraPitch() {
        return read(topDownCameraPitchValue, defaultTopDownCameraPitch);
    }

    public static double topDownCameraMinPitch() {
        return read(topDownCameraMinPitchValue, defaultTopDownCameraMinPitch);
    }

    public static double topDownCameraMaxPitch() {
        return read(topDownCameraMaxPitchValue, defaultTopDownCameraMaxPitch);
    }

    public static double topDownCameraPanSpeed() {
        return read(topDownCameraPanSpeedValue, defaultTopDownCameraPanSpeed);
    }

    public static double topDownMouseYawScale() {
        return read(topDownMouseYawScaleValue, defaultTopDownMouseYawScale);
    }

    public static double topDownMousePitchScale() {
        return read(topDownMousePitchScaleValue, defaultTopDownMousePitchScale);
    }

    public static double topDownMousePanScale() {
        return read(topDownMousePanScaleValue, defaultTopDownMousePanScale);
    }

    public static double topDownTrackpadYawStep() {
        return read(topDownTrackpadYawStepValue, defaultTopDownTrackpadYawStep);
    }

    public static double topDownTrackpadPitchStep() {
        return read(topDownTrackpadPitchStepValue, defaultTopDownTrackpadPitchStep);
    }

    public static double followCameraDistance() {
        return read(followCameraDistanceValue, defaultFollowCameraDistance);
    }

    public static double followCameraPitch() {
        return read(followCameraPitchValue, defaultFollowCameraPitch);
    }

    public static double topDownScrollStep() {
        return read(topDownScrollStepValue, defaultTopDownScrollStep);
    }

    public static int blueprintCursorFastStep() {
        return read(blueprintCursorFastStepValue, defaultBlueprintCursorFastStep);
    }

    public static int topDownMoveRepeatTicks() {
        return read(topDownMoveRepeatTicksValue, defaultTopDownMoveRepeatTicks);
    }

    private static boolean read(ModConfigSpec.BooleanValue value, boolean fallback) {
        try {
            return value.get();
        } catch (IllegalStateException exception) {
            return fallback;
        }
    }

    private static double read(ModConfigSpec.DoubleValue value, double fallback) {
        try {
            return value.get();
        } catch (IllegalStateException exception) {
            return fallback;
        }
    }

    private static int read(ModConfigSpec.IntValue value, int fallback) {
        try {
            return value.get();
        } catch (IllegalStateException exception) {
            return fallback;
        }
    }
}
