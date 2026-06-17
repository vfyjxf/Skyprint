package dev.vfyjxf.skyprint.api.material;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.ElementRequirement;
import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.placement.PlacementExecutionMode;
import dev.vfyjxf.skyprint.core.placement.PlacementPhase;
import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class ElementAvailabilityCheckerTest {
    private static final ElementKey machineKey = ElementKey.item(ResourceKey.parse("mod:machine"));
    private static final ElementKey toolKey = ElementKey.tool(ResourceKey.parse("mod:configurator"));

    @Test
    void checksAbstractElementsFromAnySource() {
        MaterialPlan plan = materialPlan();
        ElementSource<Object> source = source((context, requirements) -> ElementAvailability.available(
                requirements,
                Map.of(machineKey, 1L, toolKey, 1L)));

        ElementAvailability availability = new ElementAvailabilityChecker<>(source).check(context(plan.placementPlan()),
                plan);

        assertTrue(availability.sufficient());
        assertEquals(1, availability.availableQuantity(toolKey));
        assertTrue(availability.missingConsumed().isEmpty());
    }

    @Test
    void reportsMissingConsumedAbstractElements() {
        MaterialPlan plan = materialPlan();
        ElementAvailability availability = new ElementAvailabilityChecker<>(source(
                (context, requirements) -> ElementAvailability.available(requirements, Map.of(toolKey, 1L))))
                .check(context(plan.placementPlan()), plan);

        assertFalse(availability.sufficient());
        assertEquals(Map.of(machineKey, 1L), availability.missingConsumed());
        assertEquals("missing_element", availability.diagnostics().diagnostics().getFirst().code());
    }

    @Test
    void validatesInputsAndAvailableQuantities() {
        MaterialPlan plan = materialPlan();
        ElementAvailabilityChecker<Object> checker = new ElementAvailabilityChecker<>(
                source((context, requirements) -> ElementAvailability.available(requirements, Map.of())));

        assertThrows(NullPointerException.class, () -> new ElementAvailabilityChecker<>(null));
        assertThrows(NullPointerException.class, () -> checker.check(null, plan));
        assertThrows(NullPointerException.class, () -> checker.check(context(plan.placementPlan()), null));
        assertThrows(IllegalArgumentException.class, () -> ElementAvailability.available(
                plan.report(),
                Map.of(machineKey, -1L)));
    }

    private static MaterialPlan materialPlan() {
        PlacementPlan placementPlan = new PlacementPlan(request(), "root", List.of(step("machine#place")),
                ValidationReport.empty());
        MaterialRequirement machine = MaterialRequirement.element(ElementRequirement.consumed(machineKey, 1));
        MaterialRequirement tool = MaterialRequirement.element(ElementRequirement.nonConsumed(toolKey, 1));
        return new MaterialPlan(
                placementPlan,
                MaterialReport.of(List.of(machine, tool)),
                Map.of("machine#place", List.of(machine, tool)),
                ValidationReport.empty());
    }

    private static ElementSource<Object> source(AvailabilityFunction availabilityFunction) {
        return new ElementSource<>() {
            @Override
            public ElementAvailability elementAvailability(PlacementContext<Object> context,
                    MaterialReport requirements) {
                return availabilityFunction.availability(context, requirements);
            }

            @Override
            public MaterialReservation reserveElements(
                    PlacementContext<Object> context,
                    List<ElementRequirement> requirements) {
                return MaterialReservation.reserved(
                        requirements.stream().map(MaterialRequirement::element).toList(),
                        Map.of());
            }
        };
    }

    private static PlacementContext<Object> context(PlacementPlan plan) {
        return new PlacementContext<>(new Object(), plan.request(), plan);
    }

    private static PlacementRequest request() {
        BlueprintNode node = new BlueprintNode(
                "machine",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.requireEmpty,
                List.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(node), List.of(), List.of(), Map.of())),
                Map.of());
        return new PlacementRequest(document, "root", new Vec3i(0, 0, 0), Transform.identity,
                PlacementExecutionMode.batchSurvival);
    }

    private static PlacementStep step(String id) {
        return new PlacementStep(
                id,
                PlacementStepType.placeNode,
                PlacementPhase.place,
                id.substring(0, id.indexOf('#')),
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                List.of());
    }

    @FunctionalInterface
    private interface AvailabilityFunction {
        ElementAvailability availability(PlacementContext<Object> context, MaterialReport requirements);
    }
}
