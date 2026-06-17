package dev.vfyjxf.skyprint.core.material;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record MaterialReport(
        Map<ResourceKey, Long> consumed,
        Map<ResourceKey, Long> nonConsumed,
        Map<ElementKey, Long> consumedElements,
        Map<ElementKey, Long> nonConsumedElements) {
    public MaterialReport {
        consumed = copyMaterials(consumed, "Consumed");
        nonConsumed = copyMaterials(nonConsumed, "Non-consumed");
        consumedElements = copyElements(consumedElements == null ? itemElements(consumed) : consumedElements,
                "Consumed");
        nonConsumedElements = copyElements(
                nonConsumedElements == null ? itemElements(nonConsumed) : nonConsumedElements,
                "Non-consumed");
    }

    public MaterialReport(Map<ResourceKey, Long> consumed, Map<ResourceKey, Long> nonConsumed) {
        this(consumed, nonConsumed, null, null);
    }

    public static MaterialReport of(List<MaterialRequirement> requirements) {
        if (requirements == null) {
            throw new IllegalArgumentException("Material requirements must not be null");
        }
        Map<ResourceKey, Long> consumed = new LinkedHashMap<>();
        Map<ResourceKey, Long> nonConsumed = new LinkedHashMap<>();
        Map<ElementKey, Long> consumedElements = new LinkedHashMap<>();
        Map<ElementKey, Long> nonConsumedElements = new LinkedHashMap<>();
        for (MaterialRequirement requirement : requirements) {
            if (requirement == null) {
                throw new IllegalArgumentException("Material requirement must not be null");
            }
            Map<ResourceKey, Long> target = requirement.nonConsumed() ? nonConsumed : consumed;
            target.merge(requirement.item(), requirement.quantity(), Long::sum);
            Map<ElementKey, Long> elementTarget = requirement.nonConsumed() ? nonConsumedElements : consumedElements;
            elementTarget.merge(requirement.element(), requirement.quantity(), Long::sum);
        }
        return new MaterialReport(consumed, nonConsumed, consumedElements, nonConsumedElements);
    }

    public long quantity(ResourceKey item) {
        if (item == null) {
            throw new IllegalArgumentException("Material item must not be null");
        }
        return consumed.getOrDefault(item, 0L) + nonConsumed.getOrDefault(item, 0L);
    }

    public long elementQuantity(ElementKey element) {
        if (element == null) {
            throw new IllegalArgumentException("Element key must not be null");
        }
        return consumedElements.getOrDefault(element, 0L) + nonConsumedElements.getOrDefault(element, 0L);
    }

    private static Map<ResourceKey, Long> copyMaterials(Map<ResourceKey, Long> materials, String label) {
        if (materials == null) {
            throw new IllegalArgumentException(label + " materials must not be null");
        }
        Map<ResourceKey, Long> copy = new LinkedHashMap<>();
        for (Map.Entry<ResourceKey, Long> entry : materials.entrySet()) {
            ResourceKey item = entry.getKey();
            if (item == null) {
                throw new IllegalArgumentException(label + " material item must not be null");
            }
            Long quantity = entry.getValue();
            if (quantity == null) {
                throw new IllegalArgumentException(label + " material quantity must not be null for " + item);
            }
            if (quantity < 1) {
                throw new IllegalArgumentException(label + " material quantity must be positive for " + item);
            }
            copy.put(item, quantity);
        }
        return Map.copyOf(copy);
    }

    private static Map<ElementKey, Long> copyElements(Map<ElementKey, Long> elements, String label) {
        if (elements == null) {
            throw new IllegalArgumentException(label + " elements must not be null");
        }
        Map<ElementKey, Long> copy = new LinkedHashMap<>();
        for (Map.Entry<ElementKey, Long> entry : elements.entrySet()) {
            ElementKey element = entry.getKey();
            if (element == null) {
                throw new IllegalArgumentException(label + " element key must not be null");
            }
            Long quantity = entry.getValue();
            if (quantity == null) {
                throw new IllegalArgumentException(label + " element quantity must not be null for " + element);
            }
            if (quantity < 1) {
                throw new IllegalArgumentException(label + " element quantity must be positive for " + element);
            }
            copy.put(element, quantity);
        }
        return Map.copyOf(copy);
    }

    private static Map<ElementKey, Long> itemElements(Map<ResourceKey, Long> materials) {
        Map<ElementKey, Long> elements = new LinkedHashMap<>();
        materials.forEach((item, quantity) -> elements.put(ElementKey.item(item), quantity));
        return elements;
    }
}
