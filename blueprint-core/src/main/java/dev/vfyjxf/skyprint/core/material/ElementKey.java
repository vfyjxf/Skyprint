package dev.vfyjxf.skyprint.core.material;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.Objects;

public record ElementKey(ElementCategory category, ResourceKey id) {
    public ElementKey {
        Objects.requireNonNull(category, "category");
        Objects.requireNonNull(id, "id");
    }

    public static ElementKey item(ResourceKey id) {
        return new ElementKey(ElementCategory.item, id);
    }

    public static ElementKey block(ResourceKey id) {
        return new ElementKey(ElementCategory.block, id);
    }

    public static ElementKey tool(ResourceKey id) {
        return new ElementKey(ElementCategory.tool, id);
    }

    public static ElementKey capability(ResourceKey id) {
        return new ElementKey(ElementCategory.capability, id);
    }

    public static ElementKey permission(ResourceKey id) {
        return new ElementKey(ElementCategory.permission, id);
    }

    @Override
    public String toString() {
        return category + ":" + id;
    }
}
