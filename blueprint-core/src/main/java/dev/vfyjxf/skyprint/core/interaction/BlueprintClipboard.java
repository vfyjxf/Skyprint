package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.Objects;

public record BlueprintClipboard(
        ClipboardMode mode,
        BlueprintDocument document,
        SelectionBox sourceSelection,
        Transform sourceTransform) {
    public BlueprintClipboard {
        Objects.requireNonNull(mode, "mode");
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(sourceSelection, "sourceSelection");
        sourceTransform = sourceTransform == null ? Transform.identity : sourceTransform;
    }

    public static BlueprintClipboard copy(BlueprintDocument document, SelectionBox sourceSelection) {
        return new BlueprintClipboard(ClipboardMode.copy, document, sourceSelection, Transform.identity);
    }

    public static BlueprintClipboard cut(BlueprintDocument document, SelectionBox sourceSelection) {
        return new BlueprintClipboard(ClipboardMode.cut, document, sourceSelection, Transform.identity);
    }
}
