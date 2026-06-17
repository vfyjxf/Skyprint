package dev.vfyjxf.skyprint.core.interaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Mirror;
import dev.vfyjxf.skyprint.core.math.Rotation;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

final class PastePreviewTest {
    @Test
    void movesAndTransformsPreviewWithoutMutatingOriginal() {
        PastePreview preview = PastePreview.create(document(), ClipboardMode.copy, new Vec3i(1, 2, 3));

        PastePreview transformed = preview
                .moveTo(new Vec3i(4, 5, 6))
                .rotateClockwise()
                .mirrorNext()
                .moveUp();

        assertEquals(new Vec3i(1, 2, 3), preview.anchor());
        assertEquals(Rotation.none, preview.rotation());
        assertEquals(Mirror.none, preview.mirror());
        assertEquals(0, preview.verticalOffset());

        assertEquals(new Vec3i(4, 5, 6), transformed.anchor());
        assertEquals(Rotation.clockwise90, transformed.rotation());
        assertEquals(Mirror.leftRight, transformed.mirror());
        assertEquals(1, transformed.verticalOffset());

        PastePreview movedByDelta = transformed.moveBy(new Vec3i(-2, 0, 3));
        assertEquals(new Vec3i(2, 5, 9), movedByDelta.anchor());
        assertEquals(new Vec3i(4, 5, 6), transformed.anchor());
    }

    @Test
    void supportsInverseTransformsAndPlacementIntent() {
        PastePreview preview = PastePreview.create(document(), ClipboardMode.cut, new Vec3i(10, 64, 10))
                .rotateCounterClockwise()
                .mirrorInverse()
                .moveDown();

        PlacementIntent intent = preview.toPlacementIntent();

        assertEquals(Rotation.counterclockwise90, intent.transform().rotation());
        assertEquals(Mirror.frontBack, intent.transform().mirror());
        assertEquals(new Vec3i(10, 63, 10), intent.anchor());
        assertEquals(new Vec3i(0, 0, 0), intent.transform().translation());
        assertEquals(ClipboardMode.cut, intent.sourceMode());
    }

    @Test
    void supportsLayerSelectionModesAndLayerMovement() {
        PastePreview preview = PastePreview.create(layeredDocument(), ClipboardMode.copy, new Vec3i(0, 64, 0));

        assertEquals(List.of(0, 1, 2), preview.layers());
        assertEquals(0, preview.activeLayer());
        assertEquals(PreviewLayerMode.allLayers, preview.layerMode());

        PastePreview transformed = preview.nextLayer()
                .nextLayer()
                .toggleLayerMode()
                .moveActiveLayerUp()
                .moveActiveLayerUp()
                .previousLayer()
                .moveActiveLayerDown();

        assertEquals(1, transformed.activeLayer());
        assertEquals(PreviewLayerMode.activeLayerOnly, transformed.layerMode());
        assertEquals(-1, transformed.layerOffsetFor(1));
        assertEquals(2, transformed.layerOffsetFor(2));
        assertEquals(Map.of(1, -1, 2, 2), transformed.toPlacementIntent().layerOffsets());
    }

    @Test
    void rejectsNullInputs() {
        assertThrows(NullPointerException.class,
                () -> PastePreview.create(null, ClipboardMode.copy, new Vec3i(0, 0, 0)));
        assertThrows(NullPointerException.class, () -> PastePreview.create(document(), null, new Vec3i(0, 0, 0)));
        assertThrows(NullPointerException.class, () -> PastePreview.create(document(), ClipboardMode.copy, null));
        assertThrows(NullPointerException.class,
                () -> PastePreview.create(document(), ClipboardMode.copy, new Vec3i(0, 0, 0)).moveBy(null));
    }

    @Test
    void rejectsMoveUpWhenVerticalOffsetWouldOverflow() {
        PastePreview preview = new PastePreview(
                document(),
                ClipboardMode.copy,
                new Vec3i(0, 0, 0),
                Rotation.none,
                Mirror.none,
                Integer.MAX_VALUE);

        assertThrows(IllegalArgumentException.class, preview::moveUp);
    }

    @Test
    void rejectsMoveDownWhenVerticalOffsetWouldOverflow() {
        PastePreview preview = new PastePreview(
                document(),
                ClipboardMode.copy,
                new Vec3i(0, 0, 0),
                Rotation.none,
                Mirror.none,
                Integer.MIN_VALUE);

        assertThrows(IllegalArgumentException.class, preview::moveDown);
    }

    @Test
    void rejectsPlacementIntentWhenVerticalOffsetOverflowsAnchor() {
        PastePreview preview = new PastePreview(
                document(),
                ClipboardMode.copy,
                new Vec3i(0, Integer.MAX_VALUE, 0),
                Rotation.none,
                Mirror.none,
                1);

        assertThrows(IllegalArgumentException.class, preview::toPlacementIntent);
    }

    @Test
    void defaultsNullRotationAndMirrorToIdentityPreviewTransform() {
        PastePreview preview = new PastePreview(
                document(),
                ClipboardMode.copy,
                new Vec3i(0, 0, 0),
                null,
                null,
                0);

        assertEquals(Rotation.none, preview.rotation());
        assertEquals(Mirror.none, preview.mirror());
    }

    private static BlueprintDocument document() {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test_line"),
                "Test Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1"));
    }

    private static BlueprintDocument layeredDocument() {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test_layers"),
                "Test Layers",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(
                        node("bottom", 0),
                        node("middle", 1),
                        node("top", 2)), List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1"));
    }

    private static BlueprintNode node(String id, int layer) {
        return new BlueprintNode(
                id,
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, layer, 0),
                Transform.identity,
                null,
                null,
                PlacementStrategy.requireEmpty,
                List.of());
    }
}
