package dev.vfyjxf.skyprint.core.material;

import dev.vfyjxf.skyprint.core.data.BlueprintData;

import java.util.Map;
import java.util.Objects;

public record ElementRequirement(
        ElementKey element,
        long quantity,
        boolean nonConsumed,
        String sourcePolicy,
        Map<String, BlueprintData> constraints) {
    public ElementRequirement {
        Objects.requireNonNull(element, "element");
        if (quantity < 1) {
            throw new IllegalArgumentException("Element quantity must be positive");
        }
        sourcePolicy = sourcePolicy == null || sourcePolicy.isBlank() ? "any" : sourcePolicy;
        constraints = Map.copyOf(constraints == null ? Map.of() : constraints);
        constraints.forEach((key, value) -> {
            if (key == null || key.isBlank()) {
                throw new IllegalArgumentException("Element constraint key must not be blank");
            }
            Objects.requireNonNull(value, "constraint value");
        });
    }

    public static ElementRequirement consumed(ElementKey element, long quantity) {
        return new ElementRequirement(element, quantity, false, "any", Map.of());
    }

    public static ElementRequirement nonConsumed(ElementKey element, long quantity) {
        return new ElementRequirement(element, quantity, true, "any", Map.of());
    }
}
