package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.graph.GraphResolver;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;

import net.minecraft.util.Mth;

import java.util.List;
import java.util.Map;
import java.util.Objects;

final class BlueprintPlanningAnchors {
    private BlueprintPlanningAnchors() {
    }

    static Vec3i forFocus(
            BlueprintDocument document,
            Transform transform,
            Map<Integer, Integer> layerOffsets,
            double focusX,
            double focusY,
            double focusZ,
            TerrainHeightProvider terrainHeight,
            int minBuildHeight,
            int maxBuildHeight) {
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(transform, "transform");
        Objects.requireNonNull(terrainHeight, "terrainHeight");
        List<Vec3i> positions = transformedNodePositions(document, transform, layerOffsets);
        if (positions.isEmpty()) {
            return new Vec3i(Mth.floor(focusX), clampBlockY(Mth.floor(focusY), minBuildHeight, maxBuildHeight),
                    Mth.floor(focusZ));
        }
        Bounds bounds = bounds(positions);
        int anchorX = Mth.floor(focusX) - Math.floorDiv(bounds.minX() + bounds.maxX(), 2);
        int anchorZ = Mth.floor(focusZ) - Math.floorDiv(bounds.minZ() + bounds.maxZ(), 2);
        int terrainTop = positions.stream()
                .mapToInt(position -> terrainHeight.heightAt(anchorX + position.x(), anchorZ + position.z()))
                .max()
                .orElse(Mth.floor(focusY));
        int anchorY = clampBlockY(terrainTop - bounds.minY(), minBuildHeight, maxBuildHeight);
        return new Vec3i(anchorX, anchorY, anchorZ);
    }

    private static List<Vec3i> transformedNodePositions(
            BlueprintDocument document,
            Transform transform,
            Map<Integer, Integer> layerOffsets) {
        try {
            Map<Integer, Integer> offsets = layerOffsets == null ? Map.of() : layerOffsets;
            return new GraphResolver().resolve(document, "root").nodes().stream()
                    .map(node -> transformedNodePosition(node, transform, offsets))
                    .toList();
        } catch (IllegalArgumentException exception) {
            return List.of();
        }
    }

    private static Vec3i transformedNodePosition(
            BlueprintNode node,
            Transform transform,
            Map<Integer, Integer> layerOffsets) {
        Vec3i position = node.position();
        Vec3i adjusted = new Vec3i(
                position.x(),
                position.y() + layerOffsets.getOrDefault(position.y(), 0),
                position.z());
        return transform.apply(adjusted);
    }

    private static Bounds bounds(List<Vec3i> positions) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxZ = Integer.MIN_VALUE;
        for (Vec3i position : positions) {
            minX = Math.min(minX, position.x());
            minY = Math.min(minY, position.y());
            minZ = Math.min(minZ, position.z());
            maxX = Math.max(maxX, position.x());
            maxZ = Math.max(maxZ, position.z());
        }
        return new Bounds(minX, minY, minZ, maxX, maxZ);
    }

    private static int clampBlockY(int y, int minBuildHeight, int maxBuildHeight) {
        return Mth.clamp(y, minBuildHeight, maxBuildHeight - 1);
    }

    @FunctionalInterface
    interface TerrainHeightProvider {
        int heightAt(int x, int z);
    }

    private record Bounds(
            int minX,
            int minY,
            int minZ,
            int maxX,
            int maxZ) {
    }
}
