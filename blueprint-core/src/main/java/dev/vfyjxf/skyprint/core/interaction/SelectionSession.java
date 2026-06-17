package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Objects;
import java.util.Optional;

public record SelectionSession(InteractionMode mode, SelectionBox currentSelection, Vec3i currentDragAnchor) {
    public SelectionSession {
        Objects.requireNonNull(mode, "mode");
        if (mode == InteractionMode.selecting && currentDragAnchor == null) {
            throw new IllegalArgumentException("Selecting session requires a drag anchor");
        }
        if ((mode == InteractionMode.selecting || mode == InteractionMode.selected) && currentSelection == null) {
            throw new IllegalArgumentException("Selected session requires a selection");
        }
        if (mode != InteractionMode.selecting) {
            currentDragAnchor = null;
        }
        if (mode == InteractionMode.idle || mode == InteractionMode.previewing) {
            currentSelection = null;
        }
    }

    public static SelectionSession idle() {
        return new SelectionSession(InteractionMode.idle, null, null);
    }

    public Optional<SelectionBox> selection() {
        return Optional.ofNullable(currentSelection);
    }

    public Optional<Vec3i> dragAnchor() {
        return Optional.ofNullable(currentDragAnchor);
    }

    public SelectionSession beginDrag(Vec3i anchor) {
        Objects.requireNonNull(anchor, "anchor");
        return new SelectionSession(InteractionMode.selecting, SelectionBox.between(anchor, anchor), anchor);
    }

    public SelectionSession updateDrag(Vec3i target) {
        Objects.requireNonNull(target, "target");
        requireSelecting("update drag");
        return new SelectionSession(
                InteractionMode.selecting,
                SelectionBox.between(currentDragAnchor, target),
                currentDragAnchor);
    }

    public SelectionSession commitDrag(Vec3i target) {
        Objects.requireNonNull(target, "target");
        requireSelecting("commit drag");
        return new SelectionSession(
                InteractionMode.selected,
                SelectionBox.between(currentDragAnchor, target),
                null);
    }

    public SelectionSession cancel() {
        return idle();
    }

    public SelectionSession clear() {
        return idle();
    }

    private void requireSelecting(String action) {
        if (mode != InteractionMode.selecting) {
            throw new IllegalStateException("Cannot " + action + " when selection session is " + mode);
        }
    }
}
