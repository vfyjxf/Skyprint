package dev.vfyjxf.skyprint.core.math;

import java.util.Objects;

public record Transform(Vec3i translation, Rotation rotation, Mirror mirror) {
    public static final Transform identity = new Transform(new Vec3i(0, 0, 0), Rotation.none, Mirror.none);

    public Transform {
        Objects.requireNonNull(translation, "translation");
        Objects.requireNonNull(rotation, "rotation");
        Objects.requireNonNull(mirror, "mirror");
    }

    public Vec3i apply(Vec3i position) {
        return rotation.apply(mirror.apply(position)).add(translation);
    }

    public Direction apply(Direction direction) {
        return rotation.apply(mirror.apply(direction));
    }

    /**
     * Returns a transform equivalent to applying {@code child} first, then this
     * transform.
     */
    public Transform then(Transform child) {
        Objects.requireNonNull(child, "child");
        Vec3i combinedTranslation = apply(child.translation());
        Vec3i xAxis = apply(child.apply(new Vec3i(1, 0, 0))).add(negate(combinedTranslation));
        Vec3i zAxis = apply(child.apply(new Vec3i(0, 0, 1))).add(negate(combinedTranslation));
        for (Mirror candidateMirror : Mirror.values()) {
            for (Rotation candidateRotation : Rotation.values()) {
                Transform candidate = new Transform(combinedTranslation, candidateRotation, candidateMirror);
                Vec3i candidateXAxis = candidate.apply(new Vec3i(1, 0, 0)).add(negate(combinedTranslation));
                Vec3i candidateZAxis = candidate.apply(new Vec3i(0, 0, 1)).add(negate(combinedTranslation));
                if (candidateXAxis.equals(xAxis) && candidateZAxis.equals(zAxis)) {
                    return candidate;
                }
            }
        }
        throw new IllegalStateException("Unable to compose blueprint transforms");
    }

    private static Vec3i negate(Vec3i position) {
        return new Vec3i(-position.x(), -position.y(), -position.z());
    }
}
