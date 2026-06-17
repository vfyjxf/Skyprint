package dev.vfyjxf.skyprint.core.interaction;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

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

import java.lang.reflect.Field;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

final class InteractionControllerTest {
    private final SelectionCaptureService captureService = (selection, mode) -> document();

    @Test
    void selectsCopiesPastesAndConfirmsIntent() {
        InteractionController controller = new InteractionController(captureService);

        InteractionResult selected = controller.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)))
                .then(() -> controller.handle(InteractionAction.updateSelection(new Vec3i(2, 0, 2))))
                .then(() -> controller.handle(InteractionAction.commitSelection(new Vec3i(2, 0, 2))));

        assertEquals(InteractionMode.selected, selected.mode());
        assertEquals(SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(2, 0, 2)), selected.selection().orElseThrow());

        InteractionResult copied = controller.handle(InteractionAction.copySelection());
        assertTrue(copied.clipboard().isPresent());
        assertEquals(ClipboardMode.copy, copied.clipboard().orElseThrow().mode());

        InteractionResult previewing = controller.handle(InteractionAction.pasteClipboard(new Vec3i(10, 64, 10)))
                .then(() -> controller.handle(InteractionAction.rotatePreview()))
                .then(() -> controller.handle(InteractionAction.movePreviewUp()));

        assertEquals(InteractionMode.previewing, previewing.mode());
        assertEquals(new Vec3i(10, 64, 10), previewing.preview().orElseThrow().anchor());

        InteractionResult confirmed = controller.handle(InteractionAction.confirmPreview());

        assertEquals(InteractionMode.selected, confirmed.mode());
        assertTrue(confirmed.placementIntent().isPresent());
        assertEquals(new Vec3i(10, 65, 10), confirmed.placementIntent().orElseThrow().anchor());
    }

    @Test
    void pasteWithoutClipboardReturnsWarningAndKeepsState() {
        InteractionController controller = new InteractionController(captureService);

        InteractionResult result = controller.handle(InteractionAction.pasteClipboard(new Vec3i(1, 2, 3)));

        assertEquals(InteractionMode.idle, result.mode());
        assertTrue(result.preview().isEmpty());
        assertEquals(1, result.diagnostics().size());
        assertEquals("Clipboard is empty", result.diagnostics().getFirst());
    }

    @Test
    void invalidCopyAndConfirmAreNonDestructive() {
        InteractionController controller = new InteractionController(captureService);

        InteractionResult copy = controller.handle(InteractionAction.copySelection());
        InteractionResult confirm = controller.handle(InteractionAction.confirmPreview());

        assertEquals(InteractionMode.idle, copy.mode());
        assertEquals("No selection to copy", copy.diagnostics().getFirst());
        assertEquals(InteractionMode.idle, confirm.mode());
        assertTrue(confirm.placementIntent().isEmpty());
    }

    @Test
    void cancelFromPreviewReturnsToPreviousSelection() {
        InteractionController controller = new InteractionController(captureService);

        controller.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        controller.handle(InteractionAction.commitSelection(new Vec3i(1, 0, 1)));
        controller.handle(InteractionAction.copySelection());
        controller.handle(InteractionAction.pasteClipboard(new Vec3i(5, 5, 5)));

        InteractionResult cancelled = controller.handle(InteractionAction.cancel());

        assertEquals(InteractionMode.selected, cancelled.mode());
        assertTrue(cancelled.preview().isEmpty());
        assertTrue(cancelled.selection().isPresent());
    }

    @Test
    void cutSelectionCapturesCutClipboard() {
        AtomicReference<ClipboardMode> capturedMode = new AtomicReference<>();
        InteractionController controller = new InteractionController((selection, mode) -> {
            capturedMode.set(mode);
            return document();
        });

        controller.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        controller.handle(InteractionAction.commitSelection(new Vec3i(1, 1, 1)));

        InteractionResult cut = controller.handle(InteractionAction.cutSelection());

        assertEquals(ClipboardMode.cut, capturedMode.get());
        assertEquals(ClipboardMode.cut, cut.clipboard().orElseThrow().mode());
        assertEquals(InteractionMode.selected, cut.mode());
    }

    @Test
    void loadsBlueprintDocumentIntoClipboardForBuiltInLibraryPreview() {
        InteractionController controller = new InteractionController(captureService);
        BlueprintDocument document = document();

        InteractionResult loaded = controller.handle(InteractionAction.loadClipboard(document, ClipboardMode.copy));
        InteractionResult previewing = controller.handle(InteractionAction.pasteClipboard(new Vec3i(8, 64, 8)));

        assertEquals(InteractionMode.idle, loaded.mode());
        assertEquals(document, loaded.clipboard().orElseThrow().document());
        assertEquals(ClipboardMode.copy, loaded.clipboard().orElseThrow().mode());
        assertEquals(InteractionMode.previewing, previewing.mode());
        assertEquals(document, previewing.preview().orElseThrow().document());
    }

    @Test
    void previewTransformsCanBeAppliedAndInverted() {
        InteractionController controller = new InteractionController(captureService);

        controller.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        controller.handle(InteractionAction.commitSelection(new Vec3i(1, 0, 1)));
        controller.handle(InteractionAction.copySelection());
        controller.handle(InteractionAction.pasteClipboard(new Vec3i(5, 10, 5)));

        InteractionResult transformed = controller.handle(InteractionAction.rotatePreviewInverse())
                .then(() -> controller.handle(InteractionAction.mirrorPreview()))
                .then(() -> controller.handle(InteractionAction.mirrorPreviewInverse()))
                .then(() -> controller.handle(InteractionAction.movePreview(new Vec3i(6, 11, 6))))
                .then(() -> controller.handle(InteractionAction.movePreviewDown()));

        PastePreview preview = transformed.preview().orElseThrow();
        assertEquals(Rotation.counterclockwise90, preview.rotation());
        assertEquals(Mirror.none, preview.mirror());
        assertEquals(new Vec3i(6, 11, 6), preview.anchor());
        assertEquals(-1, preview.verticalOffset());
    }

    @Test
    void previewCanMoveByGridDelta() {
        InteractionController controller = new InteractionController(captureService);

        controller.handle(InteractionAction.loadClipboard(document(), ClipboardMode.copy));
        controller.handle(InteractionAction.pasteClipboard(new Vec3i(10, 64, 10)));

        InteractionResult moved = controller.handle(InteractionAction.movePreviewBy(new Vec3i(-2, 0, 3)));

        assertEquals(new Vec3i(8, 64, 13), moved.preview().orElseThrow().anchor());
    }

    @Test
    void previewLayerActionsSelectFilterAndMoveActiveLayer() {
        InteractionController controller = new InteractionController((selection, mode) -> layeredDocument());

        controller.handle(InteractionAction.loadClipboard(layeredDocument(), ClipboardMode.copy));
        controller.handle(InteractionAction.pasteClipboard(new Vec3i(0, 64, 0)));

        InteractionResult result = controller.handle(InteractionAction.nextPreviewLayer())
                .then(() -> controller.handle(InteractionAction.movePreviewLayerUp()))
                .then(() -> controller.handle(InteractionAction.togglePreviewLayerMode()));

        PastePreview preview = result.preview().orElseThrow();
        assertEquals(1, preview.activeLayer());
        assertEquals(1, preview.activeLayerOffset());
        assertEquals(PreviewLayerMode.activeLayerOnly, preview.layerMode());
        assertEquals(Map.of(1, 1), preview.toPlacementIntent().layerOffsets());
    }

    @Test
    void invalidSelectionAndPreviewActionsLeaveStateUnchanged() {
        InteractionController controller = new InteractionController(captureService);

        InteractionResult invalidUpdate = controller.handle(InteractionAction.updateSelection(new Vec3i(1, 1, 1)));

        assertEquals(InteractionMode.idle, invalidUpdate.mode());
        assertTrue(invalidUpdate.selection().isEmpty());
        assertEquals("Cannot update drag when selection session is idle", invalidUpdate.diagnostics().getFirst());

        controller.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        InteractionResult selected = controller.handle(InteractionAction.commitSelection(new Vec3i(1, 0, 1)));

        InteractionResult invalidRotate = controller.handle(InteractionAction.rotatePreview());

        assertEquals(InteractionMode.selected, invalidRotate.mode());
        assertEquals(selected.selection().orElseThrow(), invalidRotate.selection().orElseThrow());
        assertTrue(invalidRotate.preview().isEmpty());
        assertEquals("No preview to rotate", invalidRotate.diagnostics().getFirst());
    }

    @Test
    void resultDiagnosticsAreImmutable() {
        InteractionResult result = new InteractionResult(
                InteractionMode.idle,
                null,
                null,
                null,
                null,
                List.of("warning"));

        assertThrows(UnsupportedOperationException.class, () -> result.diagnostics().add("other"));
    }

    @Test
    void directTargetedActionConstructionRejectsNullTarget() {
        assertThrows(NullPointerException.class, () -> new InteractionAction(
                InteractionAction.Type.beginSelection,
                null));
        assertThrows(NullPointerException.class, () -> new InteractionAction(
                InteractionAction.Type.updateSelection,
                null));
        assertThrows(NullPointerException.class, () -> new InteractionAction(
                InteractionAction.Type.commitSelection,
                null));
        assertThrows(NullPointerException.class, () -> new InteractionAction(
                InteractionAction.Type.pasteClipboard,
                null));
        assertThrows(NullPointerException.class, () -> new InteractionAction(
                InteractionAction.Type.movePreview,
                null));
        assertThrows(NullPointerException.class, () -> new InteractionAction(
                InteractionAction.Type.movePreviewBy,
                null));
        assertThrows(NullPointerException.class, () -> InteractionAction.loadClipboard(null, ClipboardMode.copy));
        assertThrows(NullPointerException.class, () -> InteractionAction.loadClipboard(document(), null));
    }

    @Test
    void directNonTargetedActionConstructionAllowsNullTarget() {
        InteractionAction action = new InteractionAction(InteractionAction.Type.cancel, null);

        assertEquals(InteractionAction.Type.cancel, action.type());
        assertTrue(action.target() == null);
    }

    @Test
    void captureFailureReturnsDiagnosticAndKeepsSelection() {
        InteractionController copyController = new InteractionController((selection, mode) -> {
            throw new IllegalStateException("source unavailable");
        });
        copyController.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        InteractionResult selected = copyController.handle(InteractionAction.commitSelection(new Vec3i(1, 1, 1)));

        InteractionResult copy = copyController.handle(InteractionAction.copySelection());

        assertEquals(InteractionMode.selected, copy.mode());
        assertEquals(selected.selection().orElseThrow(), copy.selection().orElseThrow());
        assertTrue(copy.clipboard().isEmpty());
        assertEquals("Unable to capture selection: source unavailable", copy.diagnostics().getFirst());

        InteractionController cutController = new InteractionController((selection, mode) -> {
            throw new IllegalStateException("source unavailable");
        });
        cutController.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        cutController.handle(InteractionAction.commitSelection(new Vec3i(1, 1, 1)));

        InteractionResult cut = cutController.handle(InteractionAction.cutSelection());

        assertEquals(InteractionMode.selected, cut.mode());
        assertTrue(cut.selection().isPresent());
        assertTrue(cut.clipboard().isEmpty());
        assertEquals("Unable to capture selection: source unavailable", cut.diagnostics().getFirst());
    }

    @Test
    void nullCaptureReturnsDiagnosticAndKeepsExistingClipboard() {
        AtomicInteger captures = new AtomicInteger();
        InteractionController controller = new InteractionController((selection, mode) -> {
            if (captures.incrementAndGet() == 1) {
                return document();
            }
            return null;
        });

        controller.handle(InteractionAction.beginSelection(new Vec3i(0, 0, 0)));
        controller.handle(InteractionAction.commitSelection(new Vec3i(1, 1, 1)));
        InteractionResult copied = controller.handle(InteractionAction.copySelection());
        BlueprintClipboard existingClipboard = copied.clipboard().orElseThrow();

        InteractionResult result = controller.handle(InteractionAction.cutSelection());

        assertTrue(result.selection().isPresent());
        assertEquals(existingClipboard, result.clipboard().orElseThrow());
        assertEquals("Selection capture returned no document", result.diagnostics().getFirst());
    }

    @Test
    void previewMoveOverflowReturnsDiagnosticAndKeepsPreview() {
        InteractionController controller = new InteractionController(captureService);
        PastePreview preview = PastePreview.create(document(), ClipboardMode.copy, new Vec3i(0, 0, 0));
        preview = new PastePreview(
                preview.document(),
                preview.sourceMode(),
                preview.anchor(),
                preview.rotation(),
                preview.mirror(),
                Integer.MAX_VALUE);
        setCurrentPreview(controller, preview);

        InteractionResult result = controller.handle(InteractionAction.movePreviewUp());

        assertEquals(InteractionMode.previewing, result.mode());
        assertEquals(preview, result.preview().orElseThrow());
        assertEquals(Integer.MAX_VALUE, result.preview().orElseThrow().verticalOffset());
        assertEquals("Paste preview vertical offset overflows an int", result.diagnostics().getFirst());
    }

    @Test
    void confirmPreviewOverflowReturnsDiagnosticAndKeepsPreview() {
        InteractionController controller = new InteractionController(captureService);
        PastePreview preview = PastePreview.create(document(), ClipboardMode.copy, new Vec3i(0, Integer.MAX_VALUE, 0));
        preview = new PastePreview(
                preview.document(),
                preview.sourceMode(),
                preview.anchor(),
                preview.rotation(),
                preview.mirror(),
                1);
        setCurrentPreview(controller, preview);

        InteractionResult result = controller.handle(InteractionAction.confirmPreview());

        assertEquals(InteractionMode.previewing, result.mode());
        assertTrue(result.placementIntent().isEmpty());
        assertEquals(preview, result.preview().orElseThrow());
        assertEquals("Paste preview anchor y coordinate overflows an int", result.diagnostics().getFirst());
    }

    private static void setCurrentPreview(InteractionController controller, PastePreview preview) {
        try {
            Field field = InteractionController.class.getDeclaredField("currentPreview");
            field.setAccessible(true);
            field.set(controller, preview);
        } catch (ReflectiveOperationException exception) {
            throw new AssertionError("Unable to seed controller preview", exception);
        }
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
