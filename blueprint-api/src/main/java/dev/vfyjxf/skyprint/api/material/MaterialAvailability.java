package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record MaterialAvailability(
        MaterialReport required,
        Map<ResourceKey, Long> available,
        ValidationReport diagnostics) {
    public MaterialAvailability {
        Objects.requireNonNull(required, "required");
        available = copyAvailable(available);
        diagnostics = copyDiagnostics(Objects.requireNonNull(diagnostics, "diagnostics"));
    }

    public static MaterialAvailability available(MaterialReport required, Map<ResourceKey, Long> available) {
        return new MaterialAvailability(required, available, ValidationReport.empty());
    }

    public boolean sufficient() {
        return !diagnostics.hasErrors()
                && required.consumed().entrySet().stream()
                        .allMatch(entry -> availableQuantity(entry.getKey()) >= entry.getValue());
    }

    public long availableQuantity(ResourceKey item) {
        Objects.requireNonNull(item, "item");
        return available.getOrDefault(item, 0L);
    }

    public Map<ResourceKey, Long> missingConsumed() {
        Map<ResourceKey, Long> missing = new LinkedHashMap<>();
        required.consumed().forEach((item, quantity) -> {
            long deficit = quantity - availableQuantity(item);
            if (deficit > 0) {
                missing.put(item, deficit);
            }
        });
        return Map.copyOf(missing);
    }

    private static Map<ResourceKey, Long> copyAvailable(Map<ResourceKey, Long> available) {
        Objects.requireNonNull(available, "available");
        Map<ResourceKey, Long> copy = new LinkedHashMap<>();
        available.forEach((item, quantity) -> {
            Objects.requireNonNull(item, "item");
            Objects.requireNonNull(quantity, "quantity");
            if (quantity < 0) {
                throw new IllegalArgumentException("Available material quantity must not be negative for " + item);
            }
            copy.put(item, quantity);
        });
        return Map.copyOf(copy);
    }

    private static ValidationReport copyDiagnostics(ValidationReport source) {
        ValidationReport copy = ValidationReport.empty();
        source.diagnostics().forEach(copy::add);
        return copy;
    }
}
