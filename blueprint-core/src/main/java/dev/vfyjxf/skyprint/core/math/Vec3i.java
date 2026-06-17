package dev.vfyjxf.skyprint.core.math;

import java.util.Objects;

public record Vec3i(int x, int y, int z) {
    public Vec3i add(Vec3i other) {
        Objects.requireNonNull(other, "other");
        return new Vec3i(x + other.x, y + other.y, z + other.z);
    }
}
