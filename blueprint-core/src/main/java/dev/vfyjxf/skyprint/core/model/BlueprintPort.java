package dev.vfyjxf.skyprint.core.model;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Direction;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import java.util.Objects;
import java.util.Set;

public record BlueprintPort(
        String id,
        ResourceKey type,
        Vec3i position,
        Direction direction,
        Set<String> tags,
        BlueprintData config) {
    public BlueprintPort {
        if (id == null || id.isBlank()) {
            throw new IllegalArgumentException("Port id must not be blank");
        }
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(position, "position");
        Objects.requireNonNull(direction, "direction");
        tags = Set.copyOf(tags == null ? Set.of() : tags);
        config = config == null ? BlueprintData.emptyObject() : config;
    }
}
