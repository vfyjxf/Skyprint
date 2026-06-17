package dev.vfyjxf.skyprint.core.math;

import java.util.Objects;

public enum Mirror {
    none, leftRight, frontBack;

    public Mirror next() {
        return switch (this) {
            case none -> leftRight;
            case leftRight -> frontBack;
            case frontBack -> none;
        };
    }

    public Mirror previous() {
        return switch (this) {
            case none -> frontBack;
            case frontBack -> leftRight;
            case leftRight -> none;
        };
    }

    public Vec3i apply(Vec3i position) {
        Objects.requireNonNull(position, "position");
        return switch (this) {
            case none -> position;
            case leftRight -> new Vec3i(-position.x(), position.y(), position.z());
            case frontBack -> new Vec3i(position.x(), position.y(), -position.z());
        };
    }

    public Direction apply(Direction direction) {
        Objects.requireNonNull(direction, "direction");
        return switch (this) {
            case none -> direction;
            case leftRight -> switch (direction) {
                case east -> Direction.west;
                case west -> Direction.east;
                case north, south, up, down -> direction;
            };
            case frontBack -> switch (direction) {
                case north -> Direction.south;
                case south -> Direction.north;
                case east, west, up, down -> direction;
            };
        };
    }
}
