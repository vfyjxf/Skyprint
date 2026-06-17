package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.neoforge.BlueprintClientConfig;

import net.minecraft.util.Mth;

final class BlueprintPlanningCameraState {
    private double focusX;
    private double focusY;
    private double focusZ;
    private float yaw;
    private float pitch;
    private double distance;
    private boolean initialized;

    void initialize(double focusX, double focusY, double focusZ, float yaw, float pitch, double distance) {
        this.focusX = focusX;
        this.focusY = focusY;
        this.focusZ = focusZ;
        this.yaw = Mth.wrapDegrees(yaw);
        this.pitch = BlueprintTopDownCamera.clampPitch(pitch);
        this.distance = BlueprintTopDownCamera.clampDistance(distance);
        initialized = true;
    }

    boolean initialized() {
        return initialized;
    }

    double focusX() {
        return focusX;
    }

    double focusY() {
        return focusY;
    }

    double focusZ() {
        return focusZ;
    }

    float yaw() {
        return yaw;
    }

    float pitch() {
        return pitch;
    }

    double distance() {
        return distance;
    }

    void setFocusY(double focusY) {
        this.focusY = focusY;
    }

    void pan(boolean up, boolean down, boolean left, boolean right, boolean fast) {
        CameraPan pan = planningPanDelta(up, down, left, right, fast, yaw);
        focusX += pan.deltaX();
        focusZ += pan.deltaZ();
    }

    void fly(boolean forward, boolean backward, boolean left, boolean right, boolean up, boolean down, boolean fast) {
        int localX = 0;
        int localY = 0;
        int localZ = 0;
        if (forward) {
            localZ++;
        }
        if (backward) {
            localZ--;
        }
        if (left) {
            localX++;
        }
        if (right) {
            localX--;
        }
        if (up) {
            localY++;
        }
        if (down) {
            localY--;
        }
        if (localX == 0 && localY == 0 && localZ == 0) {
            return;
        }
        double speed = BlueprintClientConfig.topDownCameraPanSpeed()
                * (fast ? BlueprintClientConfig.blueprintCursorFastStep() : 1);
        double length = Math.sqrt(localX * localX + localY * localY + localZ * localZ);
        double yawRadians = Math.toRadians(yaw);
        double pitchRadians = Math.toRadians(pitch);
        double forwardX = Math.sin(yawRadians) * Math.cos(pitchRadians);
        double forwardY = -Math.sin(pitchRadians);
        double forwardZ = Math.cos(yawRadians) * Math.cos(pitchRadians);
        double rightX = -Math.cos(yawRadians);
        double rightZ = -Math.sin(yawRadians);
        focusX += ((localX * rightX + localZ * forwardX) / length) * speed;
        focusY += ((localY + localZ * forwardY) / length) * speed;
        focusZ += ((localX * rightZ + localZ * forwardZ) / length) * speed;
    }

    void panByDrag(double dragX, double dragY) {
        double speed = BlueprintClientConfig.topDownCameraPanSpeed() * BlueprintClientConfig.topDownMousePanScale();
        double yawRadians = Math.toRadians(yaw);
        focusX += (dragX * Math.cos(yawRadians) - dragY * Math.sin(yawRadians)) * speed;
        focusZ += (dragX * Math.sin(yawRadians) - dragY * Math.cos(yawRadians)) * speed;
    }

    void rotateFromDrag(double dragX, double dragY) {
        yaw = Mth.wrapDegrees((float) (yaw - dragX * BlueprintClientConfig.topDownMouseYawScale()));
        pitch = BlueprintTopDownCamera.clampPitch((float) (pitch - dragY
                * BlueprintClientConfig.topDownMousePitchScale()));
    }

    void rotateYaw(double degrees) {
        yaw = Mth.wrapDegrees((float) (yaw + degrees));
    }

    void zoom(double scrollDeltaY) {
        distance = BlueprintTopDownCamera.clampDistance(
                distance - scrollDeltaY * BlueprintClientConfig.topDownScrollStep());
    }

    CameraPose pose() {
        double pitchRadians = Math.toRadians(pitch);
        double yawRadians = Math.toRadians(yaw);
        double horizontalDistance = Math.cos(pitchRadians) * distance;
        double verticalDistance = Math.sin(pitchRadians) * distance;
        double x = focusX - Math.sin(yawRadians) * horizontalDistance;
        double y = focusY + verticalDistance;
        double z = focusZ - Math.cos(yawRadians) * horizontalDistance;
        return new CameraPose(x, y, z, yaw, pitch);
    }

    void reset() {
        initialized = false;
        focusX = 0.0D;
        focusY = 0.0D;
        focusZ = 0.0D;
        yaw = 0.0F;
        pitch = 0.0F;
        distance = 0.0D;
    }

    static CameraPan planningPanDelta(
            boolean up,
            boolean down,
            boolean left,
            boolean right,
            boolean fast,
            float yaw) {
        int localX = 0;
        int localZ = 0;
        if (up) {
            localZ--;
        }
        if (down) {
            localZ++;
        }
        if (left) {
            localX--;
        }
        if (right) {
            localX++;
        }
        if (localX == 0 && localZ == 0) {
            return new CameraPan(0.0D, 0.0D);
        }
        double speed = BlueprintClientConfig.topDownCameraPanSpeed()
                * (fast ? BlueprintClientConfig.blueprintCursorFastStep() : 1);
        double rightAmount = -localX;
        double forwardAmount = -localZ;
        double length = Math.sqrt(rightAmount * rightAmount + forwardAmount * forwardAmount);
        double yawRadians = Math.toRadians(yaw);
        double deltaX = (rightAmount / length * Math.cos(yawRadians)
                + forwardAmount / length * Math.sin(yawRadians)) * speed;
        double deltaZ = (rightAmount / length * Math.sin(yawRadians)
                + forwardAmount / length * Math.cos(yawRadians)) * speed;
        return new CameraPan(deltaX, deltaZ);
    }

    record CameraPan(double deltaX, double deltaZ) {
        boolean hasMovement() {
            return deltaX != 0.0D || deltaZ != 0.0D;
        }
    }

    record CameraPose(double x, double y, double z, float yaw, float pitch) {
    }
}
