package dev.vfyjxf.skyprint.core.math;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

final class TransformTest {
    @Test
    void rotatesAndTranslatesAroundModuleOrigin() {
        Transform transform = new Transform(new Vec3i(10, 2, -3), Rotation.clockwise90, Mirror.none);

        assertEquals(new Vec3i(8, 6, -2), transform.apply(new Vec3i(1, 4, 2)));
        assertEquals(Direction.west, transform.apply(Direction.south));
    }

    @Test
    void mirrorsBeforeRotation() {
        Transform transform = new Transform(new Vec3i(0, 0, 0), Rotation.clockwise180, Mirror.frontBack);

        assertEquals(new Vec3i(-2, 0, 1), transform.apply(new Vec3i(2, 0, 1)));
        assertEquals(Direction.south, transform.apply(Direction.south));
    }

    @Test
    void composesTransformsInApplicationOrder() {
        Transform parent = new Transform(new Vec3i(10, 0, 0), Rotation.clockwise90, Mirror.none);
        Transform child = new Transform(new Vec3i(0, 0, 5), Rotation.none, Mirror.none);

        Transform combined = parent.then(child);

        assertEquals(parent.apply(child.apply(new Vec3i(1, 0, 2))), combined.apply(new Vec3i(1, 0, 2)));
    }

    @Test
    void composesAllHorizontalRotationsAndMirrors() {
        Vec3i[] points = {
                new Vec3i(0, 0, 0),
                new Vec3i(1, 2, 3),
                new Vec3i(-4, 5, 6),
                new Vec3i(7, -8, -9)
        };
        Direction[] directions = Direction.values();

        for (Mirror parentMirror : Mirror.values()) {
            for (Rotation parentRotation : Rotation.values()) {
                Transform parent = new Transform(new Vec3i(10, 1, -2), parentRotation, parentMirror);
                for (Mirror childMirror : Mirror.values()) {
                    for (Rotation childRotation : Rotation.values()) {
                        Transform child = new Transform(new Vec3i(-3, 4, 5), childRotation, childMirror);
                        Transform combined = parent.then(child);

                        for (Vec3i point : points) {
                            assertEquals(parent.apply(child.apply(point)), combined.apply(point));
                        }
                        for (Direction direction : directions) {
                            assertEquals(parent.apply(child.apply(direction)), combined.apply(direction));
                        }
                    }
                }
            }
        }
    }

    @Test
    void directionTransformsMatchEquivalentUnitVectors() {
        for (Mirror mirror : Mirror.values()) {
            for (Rotation rotation : Rotation.values()) {
                Transform transform = new Transform(new Vec3i(0, 0, 0), rotation, mirror);

                assertEquals(vectorToDirection(transform.apply(new Vec3i(0, 0, -1))), transform.apply(Direction.north));
                assertEquals(vectorToDirection(transform.apply(new Vec3i(1, 0, 0))), transform.apply(Direction.east));
                assertEquals(vectorToDirection(transform.apply(new Vec3i(0, 0, 1))), transform.apply(Direction.south));
                assertEquals(vectorToDirection(transform.apply(new Vec3i(-1, 0, 0))), transform.apply(Direction.west));
            }
        }
    }

    @Test
    void rotationAndMirrorCycleForPreviewControls() {
        assertEquals(Rotation.clockwise90, Rotation.none.clockwise());
        assertEquals(Rotation.none, Rotation.clockwise90.counterClockwise());
        assertEquals(Rotation.counterclockwise90, Rotation.none.counterClockwise());
        assertEquals(Mirror.leftRight, Mirror.none.next());
        assertEquals(Mirror.frontBack, Mirror.none.previous());

        assertEquals(Rotation.none, Rotation.none.clockwise().clockwise().clockwise().clockwise());
        assertEquals(Rotation.none,
                Rotation.none.counterClockwise().counterClockwise().counterClockwise().counterClockwise());
        assertEquals(Mirror.none, Mirror.none.next().next().next());
        assertEquals(Mirror.none, Mirror.none.previous().previous().previous());
    }

    private static Direction vectorToDirection(Vec3i vector) {
        if (vector.equals(new Vec3i(0, 0, -1))) {
            return Direction.north;
        }
        if (vector.equals(new Vec3i(1, 0, 0))) {
            return Direction.east;
        }
        if (vector.equals(new Vec3i(0, 0, 1))) {
            return Direction.south;
        }
        if (vector.equals(new Vec3i(-1, 0, 0))) {
            return Direction.west;
        }
        throw new AssertionError("Not a horizontal unit vector: " + vector);
    }
}
