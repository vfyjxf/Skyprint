package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.core.data.BlueprintData;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.BlockItemStateProperties;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;

final class NeoForgeBlockPlacementContext {
    private NeoForgeBlockPlacementContext() {
    }

    static BlockHitResult hitFor(Level level, BlockPos target, BlockState targetState) {
        Objects.requireNonNull(level, "level");
        return hitFor(level::getBlockState, target, targetState);
    }

    static BlockHitResult hitFor(
            Function<BlockPos, BlockState> blockStates,
            BlockPos target,
            BlockState targetState) {
        Objects.requireNonNull(blockStates, "blockStates");
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(targetState, "targetState");
        for (Direction face : preferredFaces()) {
            BlockPos clicked = target.relative(face.getOpposite());
            BlockHitResult hit = hit(clicked, face);
            if (target.equals(placementPosition(blockStates, hit))) {
                return hit;
            }
        }
        return hit(target, Direction.UP);
    }

    static BlockPos placementPosition(Level level, BlockHitResult hit) {
        Objects.requireNonNull(level, "level");
        return placementPosition(level::getBlockState, hit);
    }

    static BlockPos placementPosition(Function<BlockPos, BlockState> blockStates, BlockHitResult hit) {
        Objects.requireNonNull(blockStates, "blockStates");
        Objects.requireNonNull(hit, "hit");
        BlockPos clicked = hit.getBlockPos();
        return blockStates.apply(clicked).canBeReplaced()
                ? clicked
                : clicked.relative(hit.getDirection());
    }

    static ItemStack stackFor(Item item, BlockState targetState) {
        Objects.requireNonNull(item, "item");
        Objects.requireNonNull(targetState, "targetState");
        ItemStack stack = new ItemStack(item, 1);
        BlockItemStateProperties properties = BlockItemStateProperties.EMPTY;
        for (Property<?> property : targetState.getProperties()) {
            properties = withProperty(properties, targetState, property);
        }
        if (!properties.isEmpty()) {
            stack.set(DataComponents.BLOCK_STATE, properties);
        }
        return stack;
    }

    static Map<String, BlueprintData> metadata(BlockHitResult hit, BlockPos placementPosition) {
        return Map.of(
                "clickedPosition",
                BlueprintData.string(NeoForgePlacementDiagnostics.positionString(hit.getBlockPos())),
                "clickedFace",
                BlueprintData.string(hit.getDirection().getName()),
                "placementPosition",
                BlueprintData.string(NeoForgePlacementDiagnostics.positionString(placementPosition)));
    }

    static Map<String, BlueprintData> metadataWith(
            Map<String, BlueprintData> left,
            Map<String, BlueprintData> right) {
        Map<String, BlueprintData> metadata = new LinkedHashMap<>(left);
        metadata.putAll(right);
        return Map.copyOf(metadata);
    }

    private static Direction[] preferredFaces() {
        return new Direction[]{
                Direction.UP,
                Direction.NORTH,
                Direction.SOUTH,
                Direction.WEST,
                Direction.EAST,
                Direction.DOWN
        };
    }

    private static BlockHitResult hit(BlockPos clicked, Direction face) {
        return new BlockHitResult(hitLocation(clicked, face), face, clicked, false);
    }

    private static Vec3 hitLocation(BlockPos clicked, Direction face) {
        return new Vec3(
                clicked.getX() + 0.5D + face.getStepX() * 0.5D,
                clicked.getY() + 0.5D + face.getStepY() * 0.5D,
                clicked.getZ() + 0.5D + face.getStepZ() * 0.5D);
    }

    private static <T extends Comparable<T>> BlockItemStateProperties withProperty(
            BlockItemStateProperties properties,
            BlockState state,
            Property<T> property) {
        return properties.with(property, state);
    }
}
