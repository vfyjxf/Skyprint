package dev.vfyjxf.skyprint.neoforge.configuration;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.Objects;

public record BlockConfigurationContext(
        ResourceKey type,
        BlueprintData payload) {
    public BlockConfigurationContext {
        Objects.requireNonNull(type, "type");
        payload = payload == null ? BlueprintData.emptyObject() : payload;
    }
}
