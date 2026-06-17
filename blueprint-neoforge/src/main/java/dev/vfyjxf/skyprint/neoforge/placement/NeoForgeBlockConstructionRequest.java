package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.ElementRequirement;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record NeoForgeBlockConstructionRequest(
        String stepId,
        String nodeId,
        ResourceKey nodeType,
        BlockPos position,
        PlacementStrategy strategy,
        BlockState state,
        List<MaterialRequirement> requirements,
        Map<String, BlueprintData> metadata) implements NeoForgeConstructionRequest {
    public static final ResourceKey operationTypeKey = ResourceKey.parse("neoforge:block_state");

    public NeoForgeBlockConstructionRequest {
        Objects.requireNonNull(stepId, "stepId");
        Objects.requireNonNull(nodeId, "nodeId");
        Objects.requireNonNull(nodeType, "nodeType");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(strategy, "strategy");
        Objects.requireNonNull(state, "state");
        requirements = List.copyOf(Objects.requireNonNull(requirements, "requirements"));
        metadata = Map.copyOf(metadata == null ? Map.of() : metadata);
    }

    public static NeoForgeBlockConstructionRequest of(PlacementStep step, BlockState state) {
        String block = blockKey(state);
        ElementRequirement requirement = new ElementRequirement(
                ElementKey.block(ResourceKey.parse(block)),
                1,
                false,
                "player_placement",
                Map.of("state", BlueprintData.string(state.toString())));
        return new NeoForgeBlockConstructionRequest(
                step.id(),
                step.nodeId(),
                step.nodeType(),
                new BlockPos(step.position().x(), step.position().y(), step.position().z()),
                step.strategy(),
                state,
                List.of(MaterialRequirement.element(requirement)),
                Map.of(
                        "block",
                        BlueprintData.string(block),
                        "state",
                        BlueprintData.string(state.toString())));
    }

    @Override
    public ResourceKey operationType() {
        return operationTypeKey;
    }

    @Override
    public Object payload() {
        return state;
    }

    public static String blockKey(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key == null ? state.toString() : key.toString();
    }
}
