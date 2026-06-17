package dev.vfyjxf.skyprint.api.material;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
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
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class MaterialAvailabilityCheckerTest {
    private static final ResourceKey stoneKey = ResourceKey.parse("minecraft:stone");
    private static final ResourceKey wrenchKey = ResourceKey.parse("mod:wrench");
    private static final ResourceKey blockKey = ResourceKey.parse("blueprint:block");

    @Test
    void reportsSufficientConsumedMaterialsAndIgnoresNonConsumedForDeficits() {
        MaterialPlan materialPlan = materialPlan(ValidationReport.empty());
        PlacementContext<Object> context = context(materialPlan.placementPlan());
        MaterialSource<Object> source = source((checkedContext, requirements) -> MaterialAvailability.available(
                requirements,
                Map.of(stoneKey, 4L)));

        MaterialAvailability availability = new MaterialAvailabilityChecker<>(source).check(context, materialPlan);

        assertTrue(availability.sufficient());
        assertEquals(4, availability.availableQuantity(stoneKey));
        assertEquals(0, availability.availableQuantity(wrenchKey));
        assertTrue(availability.missingConsumed().isEmpty());
        assertTrue(availability.diagnostics().diagnostics().isEmpty());
    }

    @Test
    void reportsMissingConsumedMaterialsAndCarriesMaterialDiagnostics() {
        ValidationReport materialDiagnostics = ValidationReport.empty();
        materialDiagnostics.add(new Diagnostic(DiagnosticSeverity.warning, "material_hint", "Hint", "materials"));
        MaterialPlan materialPlan = materialPlan(materialDiagnostics);
        MaterialAvailabilityChecker<Object> checker = new MaterialAvailabilityChecker<>(
                source((context, requirements) -> MaterialAvailability.available(requirements, Map.of(stoneKey, 1L))));

        MaterialAvailability availability = checker.check(context(materialPlan.placementPlan()), materialPlan);

        assertFalse(availability.sufficient());
        assertEquals(Map.of(stoneKey, 3L), availability.missingConsumed());
        assertEquals(List.of("material_hint", "missing_material"), availability.diagnostics().diagnostics()
                .stream()
                .map(Diagnostic::code)
                .toList());
    }

    @Test
    void canCheckAgainstExplicitAvailableMapWithoutProviderCall() {
        MaterialPlan materialPlan = materialPlan(ValidationReport.empty());
        MaterialAvailabilityChecker<Object> checker = new MaterialAvailabilityChecker<>(
                source((context, requirements) -> {
                    throw new AssertionError("provider should not be called");
                }));

        MaterialAvailability availability = checker.fromAvailable(materialPlan, Map.of(stoneKey, 3L));

        assertFalse(availability.sufficient());
        assertEquals(Map.of(stoneKey, 1L), availability.missingConsumed());
        assertEquals("missing_material", availability.diagnostics().diagnostics().getFirst().code());
    }

    @Test
    void materialSourceFailuresBecomeDiagnostics() {
        MaterialPlan materialPlan = materialPlan(ValidationReport.empty());
        MaterialAvailabilityChecker<Object> throwing = new MaterialAvailabilityChecker<>(
                source((context, requirements) -> {
                    throw new IllegalStateException("source failed");
                }));
        MaterialAvailabilityChecker<Object> nulling = new MaterialAvailabilityChecker<>(
                source((context, requirements) -> null));

        assertEquals("material_source_failed", throwing.check(context(materialPlan.placementPlan()), materialPlan)
                .diagnostics().diagnostics().getFirst().code());
        assertEquals("material_source_failed", nulling.check(context(materialPlan.placementPlan()), materialPlan)
                .diagnostics().diagnostics().getFirst().code());
    }

    @Test
    void reservationCarriesRequirementsDiagnosticsAndMetadataImmutably() {
        MaterialRequirement requirement = new MaterialRequirement(stoneKey, 1, false);
        ValidationReport diagnostics = ValidationReport.empty();
        diagnostics.add(new Diagnostic(DiagnosticSeverity.error, "missing", "Missing", "materials"));

        MaterialReservation reserved = MaterialReservation.reserved(
                List.of(requirement),
                Map.of("source", BlueprintData.string("player")));
        MaterialReservation rejected = MaterialReservation.rejected(List.of(requirement), diagnostics);
        diagnostics.add(new Diagnostic(DiagnosticSeverity.error, "later", "Later", "materials"));

        assertTrue(reserved.reserved());
        assertEquals("player", reserved.metadata().get("source").asText());
        assertFalse(rejected.reserved());
        assertEquals(List.of("missing"), rejected.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
        assertThrows(UnsupportedOperationException.class, () -> reserved.requirements().add(requirement));
        assertThrows(UnsupportedOperationException.class,
                () -> reserved.metadata().put("x", BlueprintData.string("x")));
    }

    @Test
    void rejectsInvalidInputs() {
        MaterialPlan materialPlan = materialPlan(ValidationReport.empty());
        PlacementContext<Object> context = context(materialPlan.placementPlan());
        MaterialSource<Object> source = source(
                (checkedContext, requirements) -> MaterialAvailability.available(requirements, Map.of()));
        MaterialAvailabilityChecker<Object> checker = new MaterialAvailabilityChecker<>(source);

        assertThrows(NullPointerException.class, () -> new MaterialAvailabilityChecker<>(null));
        assertThrows(NullPointerException.class, () -> checker.check(null, materialPlan));
        assertThrows(NullPointerException.class, () -> checker.check(context, null));
        assertThrows(IllegalArgumentException.class, () -> checker.check(
                context(new PlacementPlan(request(), "root", List.of(step("other#place")), ValidationReport.empty())),
                materialPlan));
        assertThrows(NullPointerException.class, () -> checker.fromAvailable(null, Map.of()));
        assertThrows(NullPointerException.class, () -> MaterialAvailability.available(materialPlan.report(), null));
        assertThrows(IllegalArgumentException.class,
                () -> MaterialAvailability.available(materialPlan.report(), Map.of(stoneKey, -1L)));
        assertThrows(NullPointerException.class,
                () -> new MaterialAvailability(null, Map.of(), ValidationReport.empty()));
        assertThrows(NullPointerException.class, () -> new MaterialAvailability(materialPlan.report(), Map.of(), null));
        assertThrows(NullPointerException.class,
                () -> new MaterialReservation(true, null, ValidationReport.empty(), Map.of()));
        assertThrows(NullPointerException.class, () -> new MaterialReservation(true, List.of(), null, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new MaterialReservation(
                true,
                List.of(),
                ValidationReport.empty(),
                Map.of(" ", BlueprintData.emptyObject())));
    }

    private static MaterialPlan materialPlan(ValidationReport diagnostics) {
        PlacementPlan placementPlan = new PlacementPlan(request(), "root", List.of(step("machine#place")),
                ValidationReport.empty());
        MaterialRequirement consumed = new MaterialRequirement(stoneKey, 4, false);
        MaterialRequirement tool = new MaterialRequirement(wrenchKey, 1, true);
        return new MaterialPlan(
                placementPlan,
                MaterialReport.of(List.of(consumed, tool)),
                Map.of("machine#place", List.of(consumed, tool)),
                diagnostics);
    }

    private static MaterialSource<Object> source(AvailabilityFunction availabilityFunction) {
        return new MaterialSource<>() {
            @Override
            public MaterialAvailability availability(PlacementContext<Object> context, MaterialReport requirements) {
                return availabilityFunction.availability(context, requirements);
            }

            @Override
            public MaterialReservation reserve(
                    PlacementContext<Object> context,
                    List<MaterialRequirement> requirements) {
                return MaterialReservation.reserved(requirements, Map.of());
            }
        };
    }

    @FunctionalInterface
    private interface AvailabilityFunction {
        MaterialAvailability availability(PlacementContext<Object> context, MaterialReport requirements);
    }

    private static PlacementContext<Object> context(PlacementPlan plan) {
        return new PlacementContext<>(new Object(), plan.request(), plan);
    }

    private static PlacementRequest request() {
        BlueprintNode node = new BlueprintNode(
                "machine",
                blockKey,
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
                blockKey,
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                List.of());
    }
}
