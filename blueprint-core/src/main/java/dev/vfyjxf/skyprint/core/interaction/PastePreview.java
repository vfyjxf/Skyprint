package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.graph.GraphResolver;
import dev.vfyjxf.skyprint.core.math.Mirror;
import dev.vfyjxf.skyprint.core.math.Rotation;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.stream.Collectors;

public record PastePreview(
        BlueprintDocument document,
        ClipboardMode sourceMode,
        Vec3i anchor,
        Rotation rotation,
        Mirror mirror,
        int verticalOffset,
        int activeLayer,
        PreviewLayerMode layerMode,
        Map<Integer, Integer> layerOffsets) {
    public PastePreview {
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(sourceMode, "sourceMode");
        Objects.requireNonNull(anchor, "anchor");
        rotation = rotation == null ? Rotation.none : rotation;
        mirror = mirror == null ? Mirror.none : mirror;
        layerMode = layerMode == null ? PreviewLayerMode.allLayers : layerMode;
        layerOffsets = normalizeLayerOffsets(layerOffsets);
        activeLayer = normalizeActiveLayer(document, activeLayer);
    }

    public PastePreview(
            BlueprintDocument document,
            ClipboardMode sourceMode,
            Vec3i anchor,
            Rotation rotation,
            Mirror mirror,
            int verticalOffset) {
        this(
                document,
                sourceMode,
                anchor,
                rotation,
                mirror,
                verticalOffset,
                firstLayer(document),
                PreviewLayerMode.allLayers,
                Map.of());
    }

    public static PastePreview create(BlueprintDocument document, ClipboardMode sourceMode, Vec3i anchor) {
        return new PastePreview(document, sourceMode, anchor, Rotation.none, Mirror.none, 0);
    }

    public PastePreview moveTo(Vec3i anchor) {
        return copy(anchor, rotation, mirror, verticalOffset, activeLayer, layerMode, layerOffsets);
    }

    public PastePreview moveBy(Vec3i delta) {
        Objects.requireNonNull(delta, "delta");
        return moveTo(new Vec3i(
                checkedAdd("anchor x coordinate", anchor.x(), delta.x()),
                checkedAdd("anchor y coordinate", anchor.y(), delta.y()),
                checkedAdd("anchor z coordinate", anchor.z(), delta.z())));
    }

    public PastePreview rotateClockwise() {
        return copy(anchor, rotation.clockwise(), mirror, verticalOffset, activeLayer, layerMode, layerOffsets);
    }

    public PastePreview rotateCounterClockwise() {
        return copy(anchor, rotation.counterClockwise(), mirror, verticalOffset, activeLayer, layerMode, layerOffsets);
    }

    public PastePreview mirrorNext() {
        return copy(anchor, rotation, mirror.next(), verticalOffset, activeLayer, layerMode, layerOffsets);
    }

    public PastePreview mirrorInverse() {
        return copy(anchor, rotation, mirror.previous(), verticalOffset, activeLayer, layerMode, layerOffsets);
    }

    public PastePreview moveUp() {
        return copy(anchor, rotation, mirror, checkedAdd("vertical offset", verticalOffset, 1), activeLayer, layerMode,
                layerOffsets);
    }

    public PastePreview moveDown() {
        return copy(anchor, rotation, mirror, checkedAdd("vertical offset", verticalOffset, -1), activeLayer, layerMode,
                layerOffsets);
    }

    public PastePreview nextLayer() {
        List<Integer> layers = layers();
        int index = layers.indexOf(activeLayer);
        int nextIndex = index < 0 || index == layers.size() - 1 ? 0 : index + 1;
        return copy(anchor, rotation, mirror, verticalOffset, layers.get(nextIndex), layerMode, layerOffsets);
    }

    public PastePreview previousLayer() {
        List<Integer> layers = layers();
        int index = layers.indexOf(activeLayer);
        int previousIndex = index <= 0 ? layers.size() - 1 : index - 1;
        return copy(anchor, rotation, mirror, verticalOffset, layers.get(previousIndex), layerMode, layerOffsets);
    }

    public PastePreview toggleLayerMode() {
        return copy(anchor, rotation, mirror, verticalOffset, activeLayer, layerMode.next(), layerOffsets);
    }

    public PastePreview moveActiveLayerUp() {
        return moveActiveLayer(1);
    }

    public PastePreview moveActiveLayerDown() {
        return moveActiveLayer(-1);
    }

    public int activeLayerOffset() {
        return layerOffsetFor(activeLayer);
    }

    public int layerOffsetFor(int sourceLayer) {
        return layerOffsets.getOrDefault(sourceLayer, 0);
    }

    public List<Integer> layers() {
        return resolvedLayers(document);
    }

    public PlacementIntent toPlacementIntent() {
        Vec3i translatedAnchor = new Vec3i(
                anchor.x(),
                checkedAdd("anchor y coordinate", anchor.y(), verticalOffset),
                anchor.z());
        return new PlacementIntent(
                document,
                translatedAnchor,
                new Transform(new Vec3i(0, 0, 0), rotation, mirror),
                sourceMode,
                layerOffsets);
    }

    private PastePreview moveActiveLayer(int delta) {
        int nextOffset = checkedAdd("layer offset", activeLayerOffset(), delta);
        Map<Integer, Integer> nextOffsets = new TreeMap<>(layerOffsets);
        if (nextOffset == 0) {
            nextOffsets.remove(activeLayer);
        } else {
            nextOffsets.put(activeLayer, nextOffset);
        }
        return copy(anchor, rotation, mirror, verticalOffset, activeLayer, layerMode, nextOffsets);
    }

    private PastePreview copy(
            Vec3i anchor,
            Rotation rotation,
            Mirror mirror,
            int verticalOffset,
            int activeLayer,
            PreviewLayerMode layerMode,
            Map<Integer, Integer> layerOffsets) {
        return new PastePreview(document, sourceMode, anchor, rotation, mirror, verticalOffset, activeLayer, layerMode,
                layerOffsets);
    }

    private static int checkedAdd(String value, int left, int right) {
        try {
            return Math.addExact(left, right);
        } catch (ArithmeticException exception) {
            throw new IllegalArgumentException("Paste preview " + value + " overflows an int", exception);
        }
    }

    private static int normalizeActiveLayer(BlueprintDocument document, int activeLayer) {
        List<Integer> layers = resolvedLayers(document);
        return layers.contains(activeLayer) ? activeLayer : layers.getFirst();
    }

    private static int firstLayer(BlueprintDocument document) {
        return resolvedLayers(document).getFirst();
    }

    private static List<Integer> resolvedLayers(BlueprintDocument document) {
        try {
            List<Integer> layers = new GraphResolver().resolve(document, "root").nodes().stream()
                    .map(node -> node.position().y())
                    .distinct()
                    .sorted(Comparator.naturalOrder())
                    .toList();
            return layers.isEmpty() ? List.of(0) : layers;
        } catch (RuntimeException exception) {
            return List.of(0);
        }
    }

    private static Map<Integer, Integer> normalizeLayerOffsets(Map<Integer, Integer> offsets) {
        if (offsets == null || offsets.isEmpty()) {
            return Map.of();
        }
        return offsets.entrySet().stream()
                .filter(entry -> entry.getValue() != null && entry.getValue() != 0)
                .collect(Collectors.toUnmodifiableMap(Map.Entry::getKey, Map.Entry::getValue));
    }
}
