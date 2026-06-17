package dev.vfyjxf.skyprint.core.math;

import java.util.Objects;

public enum Rotation {
    none, clockwise90, clockwise180, counterclockwise90;

    public Rotation clockwise() {
        return switch (this) {
            case none -> clockwise90;
            case clockwise90 -> clockwise180;
            case clockwise180 -> counterclockwise90;
            case counterclockwise90 -> none;
        };
    }

    public Rotation counterClockwise() {
        return switch (this) {
            case none -> counterclockwise90;
            case counterclockwise90 -> clockwise180;
            case clockwise180 -> clockwise90;
            case clockwise90 -> none;
        };
    }

    public Vec3i apply(Vec3i position) {
        Objects.requireNonNull(position, "position");
        return switch (this) {
            case none -> position;
            case clockwise90 -> new Vec3i(-position.z(), position.y(), position.x());
            case clockwise180 -> new Vec3i(-position.x(), position.y(), -position.z());
            case counterclockwise90 -> new Vec3i(position.z(), position.y(), -position.x());
        };
    }

    public Direction apply(Direction direction) {
        Objects.requireNonNull(direction, "direction");
        if (direction == Direction.up || direction == Direction.down) {
            return direction;
        }
        return switch (this) {
            case none -> direction;
            case clockwise90 -> switch (direction) {
                case north -> Direction.east;
                case east -> Direction.south;
                case south -> Direction.west;
                case west -> Direction.north;
                case up, down -> direction;
            };
            case clockwise180 -> switch (direction) {
                case north -> Direction.south;
                case east -> Direction.west;
                case south -> Direction.north;
                case west -> Direction.east;
                case up, down -> direction;
            };
            case counterclockwise90 -> switch (direction) {
                case north -> Direction.west;
                case east -> Direction.north;
                case south -> Direction.east;
                case west -> Direction.south;
                case up, down -> direction;
            };
        };
    }
}
