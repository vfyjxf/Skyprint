package dev.vfyjxf.skyprint.neoforge.entity;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

public final class NeoForgeEntityBlueprint {
    public static final ResourceKey nodeTypeKey = ResourceKey.parse("blueprint:entity");
    public static final String entityTypeKey = "entityType";
    public static final String entityDataKey = "entityData";
    public static final String relativePositionKey = "relativePosition";

    private NeoForgeEntityBlueprint() {
    }
}
