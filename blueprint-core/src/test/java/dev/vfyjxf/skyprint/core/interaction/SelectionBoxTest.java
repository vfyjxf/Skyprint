package dev.vfyjxf.skyprint.core.interaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

final class SelectionBoxTest {
    @Test
    void normalizesCornersAndUsesInclusiveDimensions() {
        SelectionBox box = SelectionBox.between(new Vec3i(5, 2, -1), new Vec3i(3, 4, 2));

        assertEquals(new Vec3i(3, 2, -1), box.min());
        assertEquals(new Vec3i(5, 4, 2), box.max());
        assertEquals(new Vec3i(3, 3, 4), box.size());
        assertEquals(36L, box.volume());
    }

    @Test
    void containsUsesInclusiveBounds() {
        SelectionBox box = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(2, 1, 2));

        assertTrue(box.contains(new Vec3i(0, 0, 0)));
        assertTrue(box.contains(new Vec3i(2, 1, 2)));
        assertFalse(box.contains(new Vec3i(3, 1, 2)));
        assertFalse(box.contains(new Vec3i(2, 2, 2)));
    }

    @Test
    void translatesWithoutMutatingOriginal() {
        SelectionBox box = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(1, 1, 1));

        SelectionBox translated = box.translate(new Vec3i(3, -2, 5));

        assertEquals(new Vec3i(0, 0, 0), box.min());
        assertEquals(new Vec3i(3, -2, 5), translated.min());
        assertEquals(new Vec3i(4, -1, 6), translated.max());
    }

    @Test
    void rejectsBoxesWithUnrepresentableInclusiveDimensions() {
        assertThrows(
                IllegalArgumentException.class,
                () -> SelectionBox.between(new Vec3i(Integer.MIN_VALUE, 0, 0), new Vec3i(Integer.MAX_VALUE, 0, 0)));
    }

    @Test
    void rejectsBoxesWithUnrepresentableVolume() {
        assertThrows(
                IllegalArgumentException.class,
                () -> SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(2_097_151, 2_097_151, 2_097_151)));
    }

    @Test
    void rejectsTranslationsThatOverflowCoordinates() {
        SelectionBox box = SelectionBox.between(
                new Vec3i(Integer.MAX_VALUE - 1, 0, 0),
                new Vec3i(Integer.MAX_VALUE, 0, 0));

        assertThrows(IllegalArgumentException.class, () -> box.translate(new Vec3i(2, 0, 0)));
    }

    @Test
    void rejectsNullInputs() {
        assertThrows(NullPointerException.class, () -> SelectionBox.between(null, new Vec3i(0, 0, 0)));
        assertThrows(NullPointerException.class, () -> SelectionBox.between(new Vec3i(0, 0, 0), null));
        assertThrows(NullPointerException.class,
                () -> SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(1, 1, 1)).contains(null));
        assertThrows(NullPointerException.class,
                () -> SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(1, 1, 1)).translate(null));
    }

    @Test
    void summaryCopiesTypeCounts() {
        Map<ResourceKey, Integer> counts = new HashMap<>();
        counts.put(ResourceKey.parse("blueprint:block"), 3);
        SelectionSummary summary = new SelectionSummary(
                SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(1, 0, 1)),
                3,
                counts);

        counts.put(ResourceKey.parse("blueprint:machine"), 1);

        assertEquals(new Vec3i(2, 1, 2), summary.dimensions());
        assertEquals(4L, summary.volume());
        assertEquals(3, summary.nodeCount());
        assertEquals(Map.of(ResourceKey.parse("blueprint:block"), 3), summary.nodeTypeCounts());
    }

    @Test
    void summaryNormalizesDimensionsAndVolumeFromBox() {
        SelectionBox box = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(2, 3, 4));

        SelectionSummary summary = new SelectionSummary(box, new Vec3i(1, 1, 1), 1L, 0, Map.of());

        assertEquals(new Vec3i(3, 4, 5), summary.dimensions());
        assertEquals(60L, summary.volume());
    }
}
