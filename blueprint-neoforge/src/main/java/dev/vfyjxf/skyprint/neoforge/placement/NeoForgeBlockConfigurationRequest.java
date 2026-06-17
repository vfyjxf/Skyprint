package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.ElementRequirement;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.List;
import java.util.Map;
import java.util.Objects;

public record NeoForgeBlockConfigurationRequest(
        String stepId,
        String nodeId,
        ResourceKey nodeType,
        BlockPos position,
        BlockState state,
        ResourceKey configurationType,
        Object payload,
        List<MaterialRequirement> requirements,
        Map<String, BlueprintData> metadata) implements NeoForgeConfigurationRequest {
    public static final ResourceKey operationTypeKey = ResourceKey.parse("neoforge:block_configuration");

    public NeoForgeBlockConfigurationRequest {
        Objects.requireNonNull(stepId, "stepId");
        Objects.requireNonNull(nodeId, "nodeId");
        Objects.requireNonNull(nodeType, "nodeType");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(state, "state");
        Objects.requireNonNull(configurationType, "configurationType");
        requirements = List.copyOf(Objects.requireNonNull(requirements, "requirements"));
        metadata = Map.copyOf(metadata == null ? Map.of() : metadata);
    }

    public static NeoForgeBlockConfigurationRequest of(
            PlacementStep step,
            BlockPos position,
            BlockState state,
            ResourceKey configurationType,
            Object payload) {
        MaterialRequirement requirement = MaterialRequirement.element(ElementRequirement.nonConsumed(
                ElementKey.capability(configurationType),
                1));
        return new NeoForgeBlockConfigurationRequest(
                step.id(),
                step.nodeId(),
                step.nodeType(),
                position,
                state,
                configurationType,
                payload,
                List.of(requirement),
                Map.of("configurationType", BlueprintData.string(configurationType.toString())));
    }

    @Override
    public ResourceKey operationType() {
        return operationTypeKey;
    }

    @Override
    public Object target() {
        return state;
    }
}
