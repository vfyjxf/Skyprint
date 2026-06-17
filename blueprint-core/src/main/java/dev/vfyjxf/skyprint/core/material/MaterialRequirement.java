package dev.vfyjxf.skyprint.core.material;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.Map;

public record MaterialRequirement(
        ResourceKey item,
        long quantity,
        boolean nonConsumed,
        ElementRequirement elementRequirement) {
    public MaterialRequirement {
        if (item == null) {
            throw new IllegalArgumentException("Material item must not be null");
        }
        if (quantity < 1) {
            throw new IllegalArgumentException("Material quantity must be positive");
        }
        elementRequirement = elementRequirement == null
                ? new ElementRequirement(ElementKey.item(item), quantity, nonConsumed, "player_inventory", Map.of())
                : elementRequirement;
    }

    public MaterialRequirement(ResourceKey item, long quantity, boolean nonConsumed) {
        this(item, quantity, nonConsumed, null);
    }

    public static MaterialRequirement element(ElementRequirement requirement) {
        ElementKey key = requirement.element();
        ResourceKey itemCompatibleKey = key.category() == ElementCategory.item
                ? key.id()
                : ResourceKey.parse(
                        "blueprint:" + key.category() + "/" + key.id().namespace() + "/" + key.id().path());
        return new MaterialRequirement(itemCompatibleKey, requirement.quantity(), requirement.nonConsumed(),
                requirement);
    }

    public ElementKey element() {
        return elementRequirement.element();
    }

    public String sourcePolicy() {
        return elementRequirement.sourcePolicy();
    }

    public Map<String, BlueprintData> constraints() {
        return elementRequirement.constraints();
    }
}
