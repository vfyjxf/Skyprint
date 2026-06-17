package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.List;
import java.util.Objects;
import java.util.function.Function;

public final class InteractionController {
    private final SelectionCaptureService captureService;
    private SelectionSession selectionSession = SelectionSession.idle();
    private BlueprintClipboard currentClipboard;
    private PastePreview currentPreview;

    public InteractionController(SelectionCaptureService captureService) {
        this.captureService = Objects.requireNonNull(captureService, "captureService");
    }

    public InteractionResult handle(InteractionAction action) {
        Objects.requireNonNull(action, "action");
        return switch (action.type()) {
            case beginSelection -> beginSelection(action);
            case updateSelection -> updateSelection(action);
            case commitSelection -> commitSelection(action);
            case cancel -> cancel();
            case loadClipboard -> loadClipboard(action);
            case copySelection -> captureSelection(ClipboardMode.copy, "No selection to copy");
            case cutSelection -> captureSelection(ClipboardMode.cut, "No selection to cut");
            case pasteClipboard -> pasteClipboard(action);
            case movePreview -> transformPreview(current -> current.moveTo(action.target()), "No preview to move");
            case movePreviewBy -> transformPreview(current -> current.moveBy(action.target()), "No preview to move");
            case rotatePreview -> transformPreview(PastePreview::rotateClockwise, "No preview to rotate");
            case rotatePreviewInverse -> transformPreview(
                    PastePreview::rotateCounterClockwise,
                    "No preview to rotate");
            case mirrorPreview -> transformPreview(current -> current.mirrorNext(), "No preview to mirror");
            case mirrorPreviewInverse -> transformPreview(PastePreview::mirrorInverse, "No preview to mirror");
            case movePreviewUp -> transformPreview(PastePreview::moveUp, "No preview to move");
            case movePreviewDown -> transformPreview(PastePreview::moveDown, "No preview to move");
            case nextPreviewLayer -> transformPreview(PastePreview::nextLayer, "No preview to change layer");
            case previousPreviewLayer -> transformPreview(PastePreview::previousLayer, "No preview to change layer");
            case togglePreviewLayerMode ->
                transformPreview(PastePreview::toggleLayerMode, "No preview to change layer mode");
            case movePreviewLayerUp -> transformPreview(PastePreview::moveActiveLayerUp, "No preview to move layer");
            case movePreviewLayerDown ->
                transformPreview(PastePreview::moveActiveLayerDown, "No preview to move layer");
            case confirmPreview -> confirmPreview();
        };
    }

    private InteractionResult beginSelection(InteractionAction action) {
        selectionSession = selectionSession.beginDrag(action.target());
        currentPreview = null;
        return snapshot();
    }

    private InteractionResult updateSelection(InteractionAction action) {
        try {
            selectionSession = selectionSession.updateDrag(action.target());
            return snapshot();
        } catch (IllegalStateException exception) {
            return snapshot(exception.getMessage());
        }
    }

    private InteractionResult commitSelection(InteractionAction action) {
        try {
            selectionSession = selectionSession.commitDrag(action.target());
            return snapshot();
        } catch (IllegalStateException exception) {
            return snapshot(exception.getMessage());
        }
    }

    private InteractionResult cancel() {
        if (currentPreview != null) {
            currentPreview = null;
            return snapshot();
        }

        selectionSession = selectionSession.cancel();
        return snapshot();
    }

    private InteractionResult captureSelection(ClipboardMode mode, String emptySelectionMessage) {
        return selectionSession.selection()
                .map(selection -> {
                    BlueprintDocument document;
                    try {
                        document = captureService.capture(selection, mode);
                    } catch (RuntimeException exception) {
                        return snapshot("Unable to capture selection: " + exception.getMessage());
                    }
                    if (document == null) {
                        return snapshot("Selection capture returned no document");
                    }
                    currentClipboard = switch (mode) {
                        case copy -> BlueprintClipboard.copy(document, selection);
                        case cut -> BlueprintClipboard.cut(document, selection);
                    };
                    return snapshot();
                })
                .orElseGet(() -> snapshot(emptySelectionMessage));
    }

    private InteractionResult loadClipboard(InteractionAction action) {
        currentClipboard = new BlueprintClipboard(
                action.clipboardMode(),
                action.document(),
                SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(0, 0, 0)),
                null);
        currentPreview = null;
        return snapshot();
    }

    private InteractionResult pasteClipboard(InteractionAction action) {
        if (currentClipboard == null) {
            return snapshot("Clipboard is empty");
        }

        currentPreview = PastePreview.create(currentClipboard.document(), currentClipboard.mode(), action.target());
        return snapshot();
    }

    private InteractionResult transformPreview(Function<PastePreview, PastePreview> transform,
            String emptyPreviewMessage) {
        if (currentPreview == null) {
            return snapshot(emptyPreviewMessage);
        }

        try {
            currentPreview = transform.apply(currentPreview);
        } catch (IllegalArgumentException exception) {
            return snapshot(exception.getMessage());
        }
        return snapshot();
    }

    private InteractionResult confirmPreview() {
        if (currentPreview == null) {
            return snapshot("No preview to confirm");
        }

        PlacementIntent placementIntent;
        try {
            placementIntent = currentPreview.toPlacementIntent();
        } catch (IllegalArgumentException exception) {
            return snapshot(exception.getMessage());
        }
        currentPreview = null;
        return snapshot(placementIntent, List.of());
    }

    private InteractionResult snapshot(String diagnostic) {
        return snapshot(null, List.of(diagnostic));
    }

    private InteractionResult snapshot() {
        return snapshot(null, List.of());
    }

    private InteractionResult snapshot(PlacementIntent placementIntent, List<String> diagnostics) {
        return new InteractionResult(
                currentPreview == null ? selectionSession.mode() : InteractionMode.previewing,
                selectionSession.currentSelection(),
                currentClipboard,
                currentPreview,
                placementIntent,
                diagnostics);
    }
}
