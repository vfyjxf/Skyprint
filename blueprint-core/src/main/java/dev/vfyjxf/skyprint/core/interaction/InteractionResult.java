package dev.vfyjxf.skyprint.core.interaction;

import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;

public record InteractionResult(
        InteractionMode mode,
        SelectionBox currentSelection,
        BlueprintClipboard currentClipboard,
        PastePreview currentPreview,
        PlacementIntent currentPlacementIntent,
        List<String> diagnostics) {
    public InteractionResult {
        diagnostics = List.copyOf(diagnostics == null ? List.of() : diagnostics);
    }

    public Optional<SelectionBox> selection() {
        return Optional.ofNullable(currentSelection);
    }

    public Optional<BlueprintClipboard> clipboard() {
        return Optional.ofNullable(currentClipboard);
    }

    public Optional<PastePreview> preview() {
        return Optional.ofNullable(currentPreview);
    }

    public Optional<PlacementIntent> placementIntent() {
        return Optional.ofNullable(currentPlacementIntent);
    }

    public InteractionResult then(Supplier<InteractionResult> next) {
        return next.get();
    }
}
