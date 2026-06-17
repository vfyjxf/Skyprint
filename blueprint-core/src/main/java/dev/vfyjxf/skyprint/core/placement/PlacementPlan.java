package dev.vfyjxf.skyprint.core.placement;

import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.List;
import java.util.Objects;

public record PlacementPlan(
        PlacementRequest request,
        String rootModuleId,
        List<PlacementStep> steps,
        ValidationReport diagnostics) {
    public PlacementPlan {
        Objects.requireNonNull(request, "request");
        if (rootModuleId == null || rootModuleId.isBlank()) {
            throw new IllegalArgumentException("Placement plan root module id must not be blank");
        }
        steps = List.copyOf(Objects.requireNonNull(steps, "steps"));
        diagnostics = Objects.requireNonNull(diagnostics, "diagnostics");
    }

    public boolean hasErrors() {
        return diagnostics.hasErrors();
    }

    public List<PlacementStep> stepsForNode(String nodeId) {
        if (nodeId == null || nodeId.isBlank()) {
            throw new IllegalArgumentException("Placement plan node id must not be blank");
        }
        return steps.stream()
                .filter(step -> step.nodeId().equals(nodeId))
                .toList();
    }
}
