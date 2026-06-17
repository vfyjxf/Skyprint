package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Optional;

public interface NeoForgeSceneAccess {
    boolean isLoaded(BlockPos position);

    BlockState blockState(BlockPos position);

    float destroySpeed(BlockPos position, BlockState state);

    default boolean canSurvive(BlockState state, BlockPos position) {
        return true;
    }

    HolderLookup<Block> blockLookup();

    RegistryAccess registryAccess();

    Optional<CompoundTag> blockEntityData(BlockPos position);

    default Optional<NeoForgeBlockSnapshot> snapshot(BlockPos position) {
        if (!isLoaded(position)) {
            return Optional.empty();
        }
        return Optional.of(NeoForgeBlockSnapshot.of(position, blockState(position), blockEntityData(position)));
    }

    default boolean restore(NeoForgeBlockSnapshot snapshot) {
        return false;
    }

    default boolean supportsConfiguration(ResourceKey configurationType, Object payload) {
        return true;
    }
}
