package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

public record ElementAvailability(
        MaterialReport required,
        Map<ElementKey, Long> available,
        ValidationReport diagnostics) {
    public ElementAvailability {
        Objects.requireNonNull(required, "required");
        available = copyAvailable(available);
        diagnostics = copyDiagnostics(Objects.requireNonNull(diagnostics, "diagnostics"));
    }

    public static ElementAvailability available(MaterialReport required, Map<ElementKey, Long> available) {
        return new ElementAvailability(required, available, ValidationReport.empty());
    }

    public boolean sufficient() {
        return !diagnostics.hasErrors()
                && required.consumedElements().entrySet().stream()
                        .allMatch(entry -> availableQuantity(entry.getKey()) >= entry.getValue());
    }

    public long availableQuantity(ElementKey element) {
        Objects.requireNonNull(element, "element");
        return available.getOrDefault(element, 0L);
    }

    public Map<ElementKey, Long> missingConsumed() {
        Map<ElementKey, Long> missing = new LinkedHashMap<>();
        required.consumedElements().forEach((element, quantity) -> {
            long deficit = quantity - availableQuantity(element);
            if (deficit > 0) {
                missing.put(element, deficit);
            }
        });
        return Map.copyOf(missing);
    }

    private static Map<ElementKey, Long> copyAvailable(Map<ElementKey, Long> available) {
        Objects.requireNonNull(available, "available");
        Map<ElementKey, Long> copy = new LinkedHashMap<>();
        available.forEach((element, quantity) -> {
            Objects.requireNonNull(element, "element");
            Objects.requireNonNull(quantity, "quantity");
            if (quantity < 0) {
                throw new IllegalArgumentException("Available element quantity must not be negative for " + element);
            }
            copy.put(element, quantity);
        });
        return Map.copyOf(copy);
    }

    private static ValidationReport copyDiagnostics(ValidationReport source) {
        ValidationReport copy = ValidationReport.empty();
        source.diagnostics().forEach(copy::add);
        return copy;
    }
}
