package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.Objects;

public record InteractionAction(Type type, Vec3i target, BlueprintDocument document, ClipboardMode clipboardMode) {
    public InteractionAction {
        Objects.requireNonNull(type, "type");
        if (requiresTarget(type)) {
            Objects.requireNonNull(target, "target");
        }
        if (type == Type.loadClipboard) {
            Objects.requireNonNull(document, "document");
            Objects.requireNonNull(clipboardMode, "clipboardMode");
        }
    }

    public InteractionAction(Type type, Vec3i target) {
        this(type, target, null, null);
    }

    public static InteractionAction beginSelection(Vec3i target) {
        return targeted(Type.beginSelection, target);
    }

    public static InteractionAction updateSelection(Vec3i target) {
        return targeted(Type.updateSelection, target);
    }

    public static InteractionAction commitSelection(Vec3i target) {
        return targeted(Type.commitSelection, target);
    }

    public static InteractionAction pasteClipboard(Vec3i target) {
        return targeted(Type.pasteClipboard, target);
    }

    public static InteractionAction movePreview(Vec3i target) {
        return targeted(Type.movePreview, target);
    }

    public static InteractionAction movePreviewBy(Vec3i target) {
        return targeted(Type.movePreviewBy, target);
    }

    public static InteractionAction loadClipboard(BlueprintDocument document, ClipboardMode mode) {
        return new InteractionAction(Type.loadClipboard, null, document, mode);
    }

    public static InteractionAction copySelection() {
        return new InteractionAction(Type.copySelection, null);
    }

    public static InteractionAction cutSelection() {
        return new InteractionAction(Type.cutSelection, null);
    }

    public static InteractionAction cancel() {
        return new InteractionAction(Type.cancel, null);
    }

    public static InteractionAction rotatePreview() {
        return new InteractionAction(Type.rotatePreview, null);
    }

    public static InteractionAction rotatePreviewInverse() {
        return new InteractionAction(Type.rotatePreviewInverse, null);
    }

    public static InteractionAction mirrorPreview() {
        return new InteractionAction(Type.mirrorPreview, null);
    }

    public static InteractionAction mirrorPreviewInverse() {
        return new InteractionAction(Type.mirrorPreviewInverse, null);
    }

    public static InteractionAction movePreviewUp() {
        return new InteractionAction(Type.movePreviewUp, null);
    }

    public static InteractionAction movePreviewDown() {
        return new InteractionAction(Type.movePreviewDown, null);
    }

    public static InteractionAction nextPreviewLayer() {
        return new InteractionAction(Type.nextPreviewLayer, null);
    }

    public static InteractionAction previousPreviewLayer() {
        return new InteractionAction(Type.previousPreviewLayer, null);
    }

    public static InteractionAction togglePreviewLayerMode() {
        return new InteractionAction(Type.togglePreviewLayerMode, null);
    }

    public static InteractionAction movePreviewLayerUp() {
        return new InteractionAction(Type.movePreviewLayerUp, null);
    }

    public static InteractionAction movePreviewLayerDown() {
        return new InteractionAction(Type.movePreviewLayerDown, null);
    }

    public static InteractionAction confirmPreview() {
        return new InteractionAction(Type.confirmPreview, null);
    }

    private static InteractionAction targeted(Type type, Vec3i target) {
        return new InteractionAction(type, Objects.requireNonNull(target, "target"));
    }

    private static boolean requiresTarget(Type type) {
        return switch (type) {
            case beginSelection, updateSelection, commitSelection, pasteClipboard, movePreview, movePreviewBy -> true;
            case cancel,
                    loadClipboard,
                    copySelection,
                    cutSelection,
                    rotatePreview,
                    rotatePreviewInverse,
                    mirrorPreview,
                    mirrorPreviewInverse,
                    movePreviewUp,
                    movePreviewDown,
                    nextPreviewLayer,
                    previousPreviewLayer,
                    togglePreviewLayerMode,
                    movePreviewLayerUp,
                    movePreviewLayerDown,
                    confirmPreview ->
                false;
        };
    }

    public enum Type {
        beginSelection, updateSelection, commitSelection, cancel, loadClipboard, copySelection, cutSelection, pasteClipboard, movePreview, movePreviewBy, rotatePreview, rotatePreviewInverse, mirrorPreview, mirrorPreviewInverse, movePreviewUp, movePreviewDown, nextPreviewLayer, previousPreviewLayer, togglePreviewLayerMode, movePreviewLayerUp, movePreviewLayerDown, confirmPreview
    }
}
