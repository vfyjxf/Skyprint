package dev.vfyjxf.skyprint.api.material;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.ElementRequirement;
import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public interface MaterialSource<C> extends ElementSource<C> {
    MaterialAvailability availability(PlacementContext<C> context, MaterialReport requirements);

    MaterialReservation reserve(PlacementContext<C> context, List<MaterialRequirement> requirements);

    @Override
    default ElementAvailability elementAvailability(PlacementContext<C> context, MaterialReport requirements) {
        MaterialAvailability materialAvailability = availability(context, requirements);
        Map<ElementKey, Long> availableElements = materialAvailability.available().entrySet().stream()
                .collect(Collectors.toUnmodifiableMap(entry -> ElementKey.item(entry.getKey()), Map.Entry::getValue));
        return new ElementAvailability(requirements, availableElements, materialAvailability.diagnostics());
    }

    @Override
    default MaterialReservation reserveElements(PlacementContext<C> context, List<ElementRequirement> requirements) {
        List<MaterialRequirement> materialRequirements = requirements.stream()
                .map(MaterialRequirement::element)
                .toList();
        return reserve(context, materialRequirements);
    }
}
