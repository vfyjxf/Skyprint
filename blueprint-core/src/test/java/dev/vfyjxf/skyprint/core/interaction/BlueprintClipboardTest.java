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

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

final class BlueprintClipboardTest {
    @Test
    void createsCopyAndCutEntries() {
        SelectionBox selection = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(2, 0, 2));

        BlueprintClipboard copy = BlueprintClipboard.copy(document(), selection);
        BlueprintClipboard cut = BlueprintClipboard.cut(document(), selection);

        assertEquals(ClipboardMode.copy, copy.mode());
        assertEquals(ClipboardMode.cut, cut.mode());
        assertEquals(selection, copy.sourceSelection());
        assertEquals(Transform.identity, copy.sourceTransform());
    }

    @Test
    void rejectsNullEntries() {
        SelectionBox selection = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(0, 0, 0));

        assertThrows(NullPointerException.class, () -> BlueprintClipboard.copy(null, selection));
        assertThrows(NullPointerException.class, () -> BlueprintClipboard.copy(document(), null));
    }

    @Test
    void defaultsNullSourceTransformToIdentity() {
        SelectionBox selection = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(0, 0, 0));

        BlueprintClipboard clipboard = new BlueprintClipboard(ClipboardMode.copy, document(), selection, null);

        assertEquals(Transform.identity, clipboard.sourceTransform());
    }

    @Test
    void preservesExplicitSourceTransform() {
        SelectionBox selection = SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(0, 0, 0));
        Transform transform = new Transform(new Vec3i(1, 2, 3), Rotation.clockwise90, Mirror.leftRight);

        BlueprintClipboard clipboard = new BlueprintClipboard(ClipboardMode.copy, document(), selection, transform);

        assertEquals(transform, clipboard.sourceTransform());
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
}
