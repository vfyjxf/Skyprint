package dev.vfyjxf.skyprint.neoforge.placement;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Objects;
import java.util.Optional;

public record NeoForgeBlockSnapshot(
        BlockPos position,
        BlockState state,
        Optional<CompoundTag> blockEntityData) {
    public NeoForgeBlockSnapshot {
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(state, "state");
        blockEntityData = blockEntityData == null ? Optional.empty() : blockEntityData.map(CompoundTag::copy);
    }

    public static NeoForgeBlockSnapshot of(
            BlockPos position,
            BlockState state,
            Optional<CompoundTag> blockEntityData) {
        return new NeoForgeBlockSnapshot(position, state, blockEntityData);
    }

    @Override
    public Optional<CompoundTag> blockEntityData() {
        return blockEntityData.map(CompoundTag::copy);
    }
}
