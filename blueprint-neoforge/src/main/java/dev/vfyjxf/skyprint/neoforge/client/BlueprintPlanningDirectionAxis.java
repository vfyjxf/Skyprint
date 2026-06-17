package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.math.Vec3i;

import net.minecraft.util.Mth;

public record BlueprintPlanningDirectionAxis(
        Vec3i forward,
        Vec3i backward,
        Vec3i left,
        Vec3i right) {
    public static BlueprintPlanningDirectionAxis fromYaw(float yaw) {
        return new BlueprintPlanningDirectionAxis(
                cameraRelativeDelta(0, -1, yaw),
                cameraRelativeDelta(0, 1, yaw),
                cameraRelativeDelta(-1, 0, yaw),
                cameraRelativeDelta(1, 0, yaw));
    }

    public String forwardLabel() {
        return label(forward);
    }

    public String backwardLabel() {
        return label(backward);
    }

    public String leftLabel() {
        return label(left);
    }

    public String rightLabel() {
        return label(right);
    }

    public static Vec3i cameraRelativeDelta(int localX, int localZ, float yaw) {
        if (localX == 0 && localZ == 0) {
            return new Vec3i(0, 0, 0);
        }
        int quadrant = Math.floorMod(Mth.floor((yaw + 45.0F) / 90.0F), 4);
        Vec3i base = switch (quadrant) {
            case 0 -> new Vec3i(-localX, 0, -localZ);
            case 1 -> new Vec3i(-localZ, 0, localX);
            case 2 -> new Vec3i(localX, 0, localZ);
            case 3 -> new Vec3i(localZ, 0, -localX);
            default -> throw new IllegalArgumentException("Unexpected quadrant " + quadrant);
        };
        return clampToUnitAxis(base);
    }

    private static Vec3i clampToUnitAxis(Vec3i vector) {
        int x = Integer.compare(vector.x(), 0);
        int z = Integer.compare(vector.z(), 0);
        return Math.abs(x) >= Math.abs(z) ? new Vec3i(x, 0, 0) : new Vec3i(0, 0, z);
    }

    private static String label(Vec3i vector) {
        if (vector.x() > 0) {
            return "+X";
        }
        if (vector.x() < 0) {
            return "-X";
        }
        if (vector.z() > 0) {
            return "+Z";
        }
        if (vector.z() < 0) {
            return "-Z";
        }
        return "0";
    }
}
