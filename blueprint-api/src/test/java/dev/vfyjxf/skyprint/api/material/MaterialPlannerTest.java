package dev.vfyjxf.skyprint.api.material;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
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

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class MaterialPlannerTest {
    @Test
    void aggregatesRequirementsAcrossSupportedPlacementSteps() {
        PlacementRequest request = request(PlacementExecutionMode.batchSurvival);
        PlacementStep place = step("machine#place", PlacementStepType.placeNode, ResourceKey.parse("blueprint:block"));
        PlacementStep configure = step("machine#configure", PlacementStepType.configureNode,
                ResourceKey.parse("blueprint:block"));
        PlacementPlan placementPlan = new PlacementPlan(request, "root", List.of(place, configure),
                ValidationReport.empty());
        MaterialResolver resolver = resolver(ResourceKey.parse("blueprint:block"),
                (resolvedRequest, resolvedStep) -> List.of(
                        new MaterialRequirement(
                                resolvedStep.type() == PlacementStepType.placeNode
                                        ? ResourceKey.parse("minecraft:stone")
                                        : ResourceKey.parse("minecraft:redstone"),
                                resolvedStep.type() == PlacementStepType.placeNode ? 4 : 2,
                                resolvedRequest.mode() == PlacementExecutionMode.creative)));

        MaterialPlan materialPlan = new MaterialPlanner(List.of(resolver)).plan(placementPlan);

        assertTrue(materialPlan.diagnostics().diagnostics().isEmpty());
        assertEquals(4, materialPlan.report().consumed().get(ResourceKey.parse("minecraft:stone")));
        assertEquals(2, materialPlan.report().consumed().get(ResourceKey.parse("minecraft:redstone")));
        assertEquals(List.of(place.id(), configure.id()), materialPlan.requirementsByStep().keySet().stream().toList());
        assertThrows(UnsupportedOperationException.class, () -> materialPlan.requirementsByStep().put("x", List.of()));
        assertThrows(UnsupportedOperationException.class, () -> materialPlan.requirementsByStep().get(place.id()).add(
                new MaterialRequirement(ResourceKey.parse("minecraft:dirt"), 1, false)));
    }

    @Test
    void creativeModeRequirementsAreTrackedAsNonConsumed() {
        PlacementRequest request = request(PlacementExecutionMode.creative);
        PlacementStep place = step("machine#place", PlacementStepType.placeNode, ResourceKey.parse("blueprint:block"));
        PlacementPlan placementPlan = new PlacementPlan(request, "root", List.of(place), ValidationReport.empty());
        MaterialResolver resolver = resolver(ResourceKey.parse("blueprint:block"),
                (resolvedRequest, resolvedStep) -> List.of(
                        new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 1,
                                resolvedRequest.mode() == PlacementExecutionMode.creative)));

        MaterialPlan materialPlan = new MaterialPlanner(List.of(resolver)).plan(placementPlan);

        assertTrue(materialPlan.report().consumed().isEmpty());
        assertEquals(1, materialPlan.report().nonConsumed().get(ResourceKey.parse("minecraft:stone")));
    }

    @Test
    void reportsMissingResolverForPlaceAndConfigureStepsButNotVerifySteps() {
        PlacementRequest request = request(PlacementExecutionMode.batchSurvival);
        PlacementStep unsupportedPlace = step("machine#place", PlacementStepType.placeNode,
                ResourceKey.parse("blueprint:unknown"));
        PlacementStep unsupportedConfigure = step("machine#configure", PlacementStepType.configureNode,
                ResourceKey.parse("blueprint:unknown"));
        PlacementStep unsupportedVerify = step("machine#verify", PlacementStepType.verifyNode,
                ResourceKey.parse("blueprint:unknown"));
        PlacementPlan placementPlan = new PlacementPlan(
                request,
                "root",
                List.of(unsupportedPlace, unsupportedConfigure, unsupportedVerify),
                ValidationReport.empty());

        MaterialPlan materialPlan = new MaterialPlanner(List.of()).plan(placementPlan);

        assertTrue(materialPlan.hasErrors());
        assertEquals(List.of(
                "missing_material_resolver",
                "missing_material_resolver"),
                materialPlan.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
        assertTrue(materialPlan.requirementsByStep().isEmpty());
    }

    @Test
    void reportsResolverFailuresAndContinuesIndependentSteps() {
        PlacementRequest request = request(PlacementExecutionMode.batchSurvival);
        PlacementStep broken = step("broken#place", PlacementStepType.placeNode, ResourceKey.parse("blueprint:broken"));
        PlacementStep valid = step("valid#place", PlacementStepType.placeNode, ResourceKey.parse("blueprint:block"));
        PlacementPlan placementPlan = new PlacementPlan(request, "root", List.of(broken, valid),
                ValidationReport.empty());
        MaterialResolver throwingResolver = resolver(ResourceKey.parse("blueprint:broken"),
                (resolvedRequest, resolvedStep) -> {
                    throw new IllegalStateException("resolver failed");
                });
        MaterialResolver validResolver = resolver(ResourceKey.parse("blueprint:block"),
                (resolvedRequest, resolvedStep) -> List.of(
                        new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 1, false)));

        MaterialPlan materialPlan = new MaterialPlanner(List.of(throwingResolver, validResolver)).plan(placementPlan);

        assertTrue(materialPlan.hasErrors());
        assertEquals("material_resolver_failed", materialPlan.diagnostics().diagnostics().getFirst().code());
        assertEquals(1, materialPlan.report().quantity(ResourceKey.parse("minecraft:stone")));
        assertTrue(materialPlan.requirementsByStep().containsKey(valid.id()));
    }

    @Test
    void reportsSupportCheckFailuresAndStillUsesOtherResolvers() {
        PlacementRequest request = request(PlacementExecutionMode.batchSurvival);
        PlacementStep step = step("machine#place", PlacementStepType.placeNode, ResourceKey.parse("blueprint:block"));
        PlacementPlan placementPlan = new PlacementPlan(request, "root", List.of(step), ValidationReport.empty());
        MaterialResolver brokenSupports = new MaterialResolver() {
            @Override
            public ResourceKey nodeType() {
                return ResourceKey.parse("blueprint:broken");
            }

            @Override
            public boolean supports(PlacementRequest request, PlacementStep step) {
                throw new IllegalStateException("supports failed");
            }

            @Override
            public List<MaterialRequirement> resolve(PlacementRequest request, PlacementStep step) {
                return List.of();
            }
        };
        MaterialResolver validResolver = resolver(ResourceKey.parse("blueprint:block"),
                (resolvedRequest, resolvedStep) -> List.of(
                        new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 3, false)));

        MaterialPlan materialPlan = new MaterialPlanner(List.of(brokenSupports, validResolver)).plan(placementPlan);

        assertTrue(materialPlan.hasErrors());
        assertEquals("material_resolver_failed", materialPlan.diagnostics().diagnostics().getFirst().code());
        assertEquals(3, materialPlan.report().quantity(ResourceKey.parse("minecraft:stone")));
    }

    @Test
    void carriesPlacementDiagnosticsIntoMaterialPlan() {
        PlacementRequest request = request(PlacementExecutionMode.batchSurvival);
        ValidationReport placementDiagnostics = ValidationReport.empty();
        placementDiagnostics.add(new Diagnostic(DiagnosticSeverity.error, "placement", "Placement failed", "plan"));
        PlacementPlan placementPlan = new PlacementPlan(request, "root", List.of(), placementDiagnostics);

        MaterialPlan materialPlan = new MaterialPlanner(List.of()).plan(placementPlan);

        assertTrue(materialPlan.hasErrors());
        assertEquals("placement", materialPlan.diagnostics().diagnostics().getFirst().code());
    }

    @Test
    void rejectsInvalidPlannerInputs() {
        MaterialResolver resolver = resolver(ResourceKey.parse("blueprint:block"), (request, step) -> List.of());

        assertThrows(NullPointerException.class, () -> new MaterialPlanner(null));
        assertThrows(NullPointerException.class, () -> new MaterialPlanner(List.of(resolver)).plan(null));
        assertThrows(NullPointerException.class, () -> new MaterialPlanner(Arrays.asList(resolver, null)));
    }

    private static MaterialResolver resolver(
            ResourceKey nodeType,
            ResolverFunction resolverFunction) {
        return new MaterialResolver() {
            @Override
            public ResourceKey nodeType() {
                return nodeType;
            }

            @Override
            public boolean supports(PlacementRequest request, PlacementStep step) {
                return nodeType.equals(step.nodeType());
            }

            @Override
            public List<MaterialRequirement> resolve(PlacementRequest request, PlacementStep step) {
                return resolverFunction.resolve(request, step);
            }
        };
    }

    private static PlacementRequest request(PlacementExecutionMode mode) {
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
        return new PlacementRequest(document, "root", new Vec3i(0, 0, 0), Transform.identity, mode);
    }

    private static PlacementStep step(String id, PlacementStepType type, ResourceKey nodeType) {
        PlacementPhase phase = switch (type) {
            case placeNode -> PlacementPhase.place;
            case configureNode -> PlacementPhase.configure;
            case verifyNode -> PlacementPhase.verify;
        };
        String nodeId = id.substring(0, id.indexOf('#'));
        return new PlacementStep(
                id,
                type,
                phase,
                nodeId,
                nodeType,
                new Vec3i(0, 0, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                List.of());
    }

    @FunctionalInterface
    private interface ResolverFunction {
        List<MaterialRequirement> resolve(PlacementRequest request, PlacementStep step);
    }
}
