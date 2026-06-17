package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Objects;

public record SelectionBox(Vec3i min, Vec3i max) {
    public SelectionBox {
        Objects.requireNonNull(min, "min");
        Objects.requireNonNull(max, "max");
        if (min.x() > max.x() || min.y() > max.y() || min.z() > max.z()) {
            throw new IllegalArgumentException("Selection min must be less than or equal to max");
        }
        checkedVolume(checkedSize(min, max));
    }

    public static SelectionBox between(Vec3i first, Vec3i second) {
        Objects.requireNonNull(first, "first");
        Objects.requireNonNull(second, "second");
        return new SelectionBox(
                new Vec3i(
                        Math.min(first.x(), second.x()),
                        Math.min(first.y(), second.y()),
                        Math.min(first.z(), second.z())),
                new Vec3i(
                        Math.max(first.x(), second.x()),
                        Math.max(first.y(), second.y()),
                        Math.max(first.z(), second.z())));
    }

    public Vec3i size() {
        return checkedSize(min, max);
    }

    public long volume() {
        return checkedVolume(size());
    }

    public boolean contains(Vec3i position) {
        Objects.requireNonNull(position, "position");
        return position.x() >= min.x() && position.x() <= max.x()
                && position.y() >= min.y() && position.y() <= max.y()
                && position.z() >= min.z() && position.z() <= max.z();
    }

    public SelectionBox translate(Vec3i delta) {
        Objects.requireNonNull(delta, "delta");
        return new SelectionBox(translate(min, delta), translate(max, delta));
    }

    private static Vec3i checkedSize(Vec3i min, Vec3i max) {
        return new Vec3i(
                checkedInclusiveDimension("x", min.x(), max.x()),
                checkedInclusiveDimension("y", min.y(), max.y()),
                checkedInclusiveDimension("z", min.z(), max.z()));
    }

    private static int checkedInclusiveDimension(String axis, int min, int max) {
        long dimension = (long) max - min + 1L;
        if (dimension < 1L || dimension > Integer.MAX_VALUE) {
            throw new IllegalArgumentException(
                    "Selection " + axis + " dimension must be representable as a positive int");
        }
        return (int) dimension;
    }

    private static long checkedVolume(Vec3i size) {
        try {
            long xy = Math.multiplyExact((long) size.x(), (long) size.y());
            return Math.multiplyExact(xy, (long) size.z());
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Selection volume must be representable as a long", exception);
        }
    }

    private static Vec3i translate(Vec3i position, Vec3i delta) {
        return new Vec3i(
                checkedAdd("x", position.x(), delta.x()),
                checkedAdd("y", position.y(), delta.y()),
                checkedAdd("z", position.z(), delta.z()));
    }

    private static int checkedAdd(String axis, int coordinate, int delta) {
        try {
            return Math.addExact(coordinate, delta);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Selection translation overflows " + axis + " coordinate", exception);
        }
    }
}
