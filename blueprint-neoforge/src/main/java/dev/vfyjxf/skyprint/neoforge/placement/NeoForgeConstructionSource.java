package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.ElementKey;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public record NeoForgeConstructionSource(
        ResourceKey sourceType,
        ElementKey element,
        long quantity,
        Object payload,
        Map<String, BlueprintData> metadata) {
    public NeoForgeConstructionSource {
        Objects.requireNonNull(sourceType, "sourceType");
        Objects.requireNonNull(element, "element");
        if (quantity < 1) {
            throw new IllegalArgumentException("Construction source quantity must be positive");
        }
        metadata = Map.copyOf(metadata == null ? Map.of() : metadata);
    }

    public <T> Optional<T> payloadAs(Class<T> payloadType) {
        Object value = payload();
        return payloadType.isInstance(value)
                ? Optional.of(payloadType.cast(value))
                : Optional.empty();
    }
}
