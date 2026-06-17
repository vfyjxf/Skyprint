package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;

import net.minecraft.core.BlockPos;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface NeoForgeConfigurationRequest {
    ResourceKey operationType();

    String stepId();

    String nodeId();

    ResourceKey nodeType();

    BlockPos position();

    ResourceKey configurationType();

    Object target();

    Object payload();

    List<MaterialRequirement> requirements();

    Map<String, BlueprintData> metadata();

    default <T> Optional<T> targetAs(Class<T> targetType) {
        Object value = target();
        return targetType.isInstance(value)
                ? Optional.of(targetType.cast(value))
                : Optional.empty();
    }

    default <T> Optional<T> payloadAs(Class<T> payloadType) {
        Object value = payload();
        return payloadType.isInstance(value)
                ? Optional.of(payloadType.cast(value))
                : Optional.empty();
    }
}
