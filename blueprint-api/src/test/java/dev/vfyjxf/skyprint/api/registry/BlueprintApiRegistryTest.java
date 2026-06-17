package dev.vfyjxf.skyprint.api.registry;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.adapter.CaptureAdapter;
import dev.vfyjxf.skyprint.api.adapter.PlacementAdapter;
import dev.vfyjxf.skyprint.api.adapter.PreviewAdapter;
import dev.vfyjxf.skyprint.api.capture.CaptureContext;
import dev.vfyjxf.skyprint.api.capture.CaptureResult;
import dev.vfyjxf.skyprint.api.config.ConfigSerializer;
import dev.vfyjxf.skyprint.api.constraint.ConstraintContext;
import dev.vfyjxf.skyprint.api.constraint.ConstraintProvider;
import dev.vfyjxf.skyprint.api.material.MaterialResolver;
import dev.vfyjxf.skyprint.api.node.BlueprintNodeCapability;
import dev.vfyjxf.skyprint.api.node.BlueprintNodeType;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.api.placement.PlacementResult;
import dev.vfyjxf.skyprint.api.preview.PreviewContext;
import dev.vfyjxf.skyprint.api.preview.PreviewResult;
import dev.vfyjxf.skyprint.api.schema.NodeSchema;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.SelectionBox;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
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

final class BlueprintApiRegistryTest {
    private static final ResourceKey blockKey = ResourceKey.parse("blueprint:block");
    private static final ResourceKey machineKey = ResourceKey.parse("mod:machine");
    private static final ResourceKey captureRegion = ResourceKey.parse("blueprint:region");

    @Test
    void registersAndFindsAdaptersResolversPoliciesAndSchemasInOrder() {
        PlacementAdapter<Object> blockPlacement = placementAdapter(blockKey);
        PreviewAdapter<Object> blockPreview = previewAdapter(blockKey);
        MaterialResolver blockMaterials = materialResolver(blockKey);
        CaptureAdapter<Object> regionCapture = captureAdapter(captureRegion);
        NodeSchema blockSchemaV1 = schema(blockKey, 1, "block", NodeSchema.FieldType.resourceId, true);
        NodeSchema blockSchemaV2 = schema(blockKey, 2, "block", NodeSchema.FieldType.resourceId, true);
        BlueprintNodeType blockNodeType = new BlueprintNodeType(
                blockKey,
                "Block",
                Set.of(BlueprintNodeCapability.place),
                Set.of(PlacementStepType.placeNode));
        ConfigSerializer blockSerializer = configSerializer(blockKey, 1);
        ConstraintProvider constraintProvider = constraintProvider(ResourceKey.parse("blueprint:bounds"));

        BlueprintApiRegistry<Object> registry = BlueprintApiRegistry.<Object>builder()
                .registerNodeType(blockNodeType)
                .registerCaptureAdapter(regionCapture)
                .registerPlacementAdapter(blockPlacement)
                .registerPreviewAdapter(blockPreview)
                .registerMaterialResolver(blockMaterials)
                .registerPlacementPolicy(context -> ValidationReport.empty())
                .registerConfigSerializer(blockSerializer)
                .registerConstraintProvider(constraintProvider)
                .registerNodeSchema(blockSchemaV1)
                .registerNodeSchema(blockSchemaV2)
                .build();

        assertSame(blockNodeType, registry.nodeType(blockKey).orElseThrow());
        assertSame(regionCapture, registry.captureAdapter(captureRegion).orElseThrow());
        assertSame(blockPlacement, registry.placementAdapter(blockKey).orElseThrow());
        assertSame(blockPreview, registry.previewAdapter(blockKey).orElseThrow());
        assertSame(blockMaterials, registry.materialResolver(blockKey).orElseThrow());
        assertSame(blockSerializer, registry.configSerializer(blockKey, 1).orElseThrow());
        assertSame(constraintProvider,
                registry.constraintProvider(ResourceKey.parse("blueprint:bounds")).orElseThrow());
        assertEquals(List.of(blockSchemaV1, blockSchemaV2), registry.nodeSchemas(blockKey));
        assertEquals(blockSchemaV2, registry.nodeSchema(blockKey, 2).orElseThrow());
        assertEquals(1, registry.nodeTypes().size());
        assertEquals(1, registry.captureAdapters().size());
        assertEquals(1, registry.placementPolicies().size());
        assertFalse(
                registry.configSerializationService().validate(blockKey, 1, BlueprintData.emptyObject()).hasErrors());
        assertTrue(
                registry.constraintValidationService().validate(document(List.of(), Map.of())).diagnostics().isEmpty());
    }

    @Test
    void exposedCollectionsAreImmutableSnapshots() {
        BlueprintApiRegistry.Builder<Object> builder = BlueprintApiRegistry.<Object>builder()
                .registerPlacementAdapter(placementAdapter(blockKey));
        BlueprintApiRegistry<Object> registry = builder.build();
        builder.registerPlacementAdapter(placementAdapter(machineKey));

        assertEquals(List.of(blockKey), registry.placementAdapters().stream().map(PlacementAdapter::nodeType).toList());
        assertThrows(UnsupportedOperationException.class,
                () -> registry.placementAdapters().add(placementAdapter(machineKey)));
        assertThrows(UnsupportedOperationException.class,
                () -> registry.placementPolicies().add(context -> ValidationReport.empty()));
        assertThrows(UnsupportedOperationException.class, () -> registry.nodeSchemas(blockKey)
                .add(schema(blockKey, 1, "block", NodeSchema.FieldType.string, true)));
    }

    @Test
    void rejectsDuplicateRegistrationsAndNullInputs() {
        BlueprintApiRegistry.Builder<Object> builder = BlueprintApiRegistry.builder();

        assertThrows(NullPointerException.class, () -> builder.registerCaptureAdapter(null));
        assertThrows(NullPointerException.class, () -> builder.registerPlacementAdapter(null));
        assertThrows(NullPointerException.class, () -> builder.registerPreviewAdapter(null));
        assertThrows(NullPointerException.class, () -> builder.registerMaterialResolver(null));
        assertThrows(NullPointerException.class, () -> builder.registerPlacementPolicy(null));
        assertThrows(NullPointerException.class, () -> builder.registerNodeType(null));
        assertThrows(NullPointerException.class, () -> builder.registerConfigSerializer(null));
        assertThrows(NullPointerException.class, () -> builder.registerConstraintProvider(null));
        assertThrows(NullPointerException.class, () -> builder.registerNodeSchema(null));
        assertThrows(NullPointerException.class, () -> builder.schemaValidator(null));

        assertThrows(IllegalArgumentException.class, () -> BlueprintApiRegistry.<Object>builder()
                .registerNodeType(new BlueprintNodeType(blockKey, "Block", Set.of(), Set.of()))
                .registerNodeType(new BlueprintNodeType(blockKey, "Block Copy", Set.of(), Set.of())));
        assertThrows(IllegalArgumentException.class, () -> BlueprintApiRegistry.<Object>builder()
                .registerCaptureAdapter(captureAdapter(captureRegion))
                .registerCaptureAdapter(captureAdapter(captureRegion)));
        assertThrows(IllegalArgumentException.class, () -> BlueprintApiRegistry.<Object>builder()
                .registerPlacementAdapter(placementAdapter(blockKey))
                .registerPlacementAdapter(placementAdapter(blockKey)));
        assertThrows(IllegalArgumentException.class, () -> BlueprintApiRegistry.<Object>builder()
                .registerPreviewAdapter(previewAdapter(blockKey))
                .registerPreviewAdapter(previewAdapter(blockKey)));
        assertThrows(IllegalArgumentException.class, () -> BlueprintApiRegistry.<Object>builder()
                .registerMaterialResolver(materialResolver(blockKey))
                .registerMaterialResolver(materialResolver(blockKey)));
        assertThrows(IllegalArgumentException.class, () -> BlueprintApiRegistry.<Object>builder()
                .registerConfigSerializer(configSerializer(blockKey, 1))
                .registerConfigSerializer(configSerializer(blockKey, 1)));
        assertThrows(IllegalArgumentException.class, () -> BlueprintApiRegistry.<Object>builder()
                .registerConstraintProvider(constraintProvider(ResourceKey.parse("blueprint:bounds")))
                .registerConstraintProvider(constraintProvider(ResourceKey.parse("blueprint:bounds"))));
        assertThrows(IllegalArgumentException.class, () -> BlueprintApiRegistry.<Object>builder()
                .registerNodeSchema(schema(blockKey, 1, "block", NodeSchema.FieldType.string, true))
                .registerNodeSchema(schema(blockKey, 1, "other", NodeSchema.FieldType.string, true)));
        assertThrows(IllegalArgumentException.class, () -> BlueprintApiRegistry.empty().nodeSchema(blockKey, 0));
    }

    @Test
    void compatibleDocumentRequiresExactDeclaredSchemaVersionAndCoreAdapters() {
        BlueprintDocument document = document(
                List.of(
                        node("stone", blockKey,
                                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone")))),
                        node("machine", machineKey, BlueprintData.object(Map.of("tier", BlueprintData.integer(2))))),
                Map.of(blockKey.toString(), "1", machineKey.toString(), "3"));
        BlueprintApiRegistry<Object> registry = BlueprintApiRegistry.<Object>builder()
                .registerPlacementAdapter(placementAdapter(blockKey))
                .registerPlacementAdapter(placementAdapter(machineKey))
                .registerPreviewAdapter(previewAdapter(blockKey))
                .registerPreviewAdapter(previewAdapter(machineKey))
                .registerMaterialResolver(materialResolver(blockKey))
                .registerMaterialResolver(materialResolver(machineKey))
                .registerNodeSchema(schema(blockKey, 1, "block", NodeSchema.FieldType.resourceId, true))
                .registerNodeSchema(schema(machineKey, 3, "tier", NodeSchema.FieldType.number, true))
                .build();

        BlueprintApiCompatibilityResult result = registry.checkCompatibility(document);

        assertTrue(result.compatible());
        assertEquals(Map.of(blockKey, 1, machineKey, 3), result.declaredSchemaVersions());
        assertTrue(result.diagnostics().diagnostics().isEmpty());
    }

    @Test
    void compatibilityReportsMissingSchemaVersionsAdaptersResolversAndPreviewWarnings() {
        BlueprintDocument document = document(
                List.of(
                        node("stone", blockKey,
                                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone")))),
                        node("machine", machineKey, BlueprintData.object(Map.of("tier", BlueprintData.integer(2))))),
                Map.of(blockKey.toString(), "1"));
        BlueprintApiRegistry<Object> registry = BlueprintApiRegistry.<Object>builder()
                .registerPlacementAdapter(placementAdapter(blockKey))
                .registerMaterialResolver(materialResolver(blockKey))
                .registerNodeSchema(schema(blockKey, 1, "block", NodeSchema.FieldType.resourceId, true))
                .build();

        BlueprintApiCompatibilityResult result = registry.checkCompatibility(document);

        assertFalse(result.compatible());
        assertEquals(List.of(
                "missing_preview_adapter",
                "missing_schema_version",
                "missing_placement_adapter",
                "missing_material_resolver",
                "missing_preview_adapter"), result.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
        assertEquals(List.of(
                DiagnosticSeverity.warning,
                DiagnosticSeverity.error,
                DiagnosticSeverity.error,
                DiagnosticSeverity.error,
                DiagnosticSeverity.warning),
                result.diagnostics().diagnostics().stream().map(Diagnostic::severity).toList());
    }

    @Test
    void compatibilityReportsInvalidDeclaredVersionsAndSchemaConfigErrors() {
        BlueprintDocument document = document(
                List.of(
                        node("invalid", blockKey, BlueprintData.object(Map.of("block", BlueprintData.integer(3)))),
                        node("unknown", machineKey, BlueprintData.object(Map.of("tier", BlueprintData.integer(2))))),
                Map.of(blockKey.toString(), "1", machineKey.toString(), "future", "bad key", "1"));
        BlueprintApiRegistry<Object> registry = BlueprintApiRegistry.<Object>builder()
                .registerPlacementAdapter(placementAdapter(blockKey))
                .registerPlacementAdapter(placementAdapter(machineKey))
                .registerPreviewAdapter(previewAdapter(blockKey))
                .registerPreviewAdapter(previewAdapter(machineKey))
                .registerMaterialResolver(materialResolver(blockKey))
                .registerMaterialResolver(materialResolver(machineKey))
                .registerNodeSchema(schema(blockKey, 1, "block", NodeSchema.FieldType.resourceId, true))
                .build();

        BlueprintApiCompatibilityResult result = registry.checkCompatibility(document);

        assertFalse(result.compatible());
        assertEquals(List.of(
                "invalid_schema_version_key",
                "invalid_schema_version",
                "invalid_field_type",
                "missing_schema_version"), result.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
        assertEquals("module:root/node:invalid/field:block", result.diagnostics().diagnostics().get(2).location());
        assertEquals(Map.of(blockKey, 1), result.declaredSchemaVersions());
    }

    @Test
    void compatibilityResultDefensivelyCopiesDiagnosticsAndVersions() {
        ValidationReport diagnostics = ValidationReport.empty();
        diagnostics.add(new Diagnostic(DiagnosticSeverity.warning, "first", "First", "plan"));
        BlueprintApiCompatibilityResult result = new BlueprintApiCompatibilityResult(diagnostics, Map.of(blockKey, 1));

        diagnostics.add(new Diagnostic(DiagnosticSeverity.error, "second", "Second", "plan"));

        assertTrue(result.compatible());
        assertEquals(List.of("first"), result.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
        assertThrows(UnsupportedOperationException.class, () -> result.declaredSchemaVersions().put(machineKey, 1));
        assertThrows(IllegalArgumentException.class,
                () -> new BlueprintApiCompatibilityResult(ValidationReport.empty(), Map.of(blockKey, 0)));
    }

    private static CaptureAdapter<Object> captureAdapter(ResourceKey captureType) {
        return new CaptureAdapter<>() {
            @Override
            public ResourceKey captureType() {
                return captureType;
            }

            @Override
            public boolean supports(CaptureContext<Object> context) {
                return true;
            }

            @Override
            public CaptureResult capture(CaptureContext<Object> context) {
                return CaptureResult.empty(ValidationReport.empty());
            }
        };
    }

    private static PlacementAdapter<Object> placementAdapter(ResourceKey nodeType) {
        return new PlacementAdapter<>() {
            @Override
            public ResourceKey nodeType() {
                return nodeType;
            }

            @Override
            public boolean supports(PlacementStep step) {
                return nodeType.equals(step.nodeType());
            }

            @Override
            public ValidationReport dryRun(PlacementContext<Object> context, PlacementStep step) {
                return ValidationReport.empty();
            }

            @Override
            public PlacementResult apply(PlacementContext<Object> context, PlacementStep step) {
                return PlacementResult.applied();
            }

            @Override
            public ValidationReport verify(PlacementContext<Object> context, PlacementStep step) {
                return ValidationReport.empty();
            }
        };
    }

    private static PreviewAdapter<Object> previewAdapter(ResourceKey nodeType) {
        return new PreviewAdapter<>() {
            @Override
            public ResourceKey nodeType() {
                return nodeType;
            }

            @Override
            public boolean supports(PreviewContext<Object> context) {
                return nodeType.equals(context.step().nodeType());
            }

            @Override
            public PreviewResult preview(PreviewContext<Object> context) {
                return PreviewResult.hidden(ValidationReport.empty());
            }
        };
    }

    private static MaterialResolver materialResolver(ResourceKey nodeType) {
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
                return List.of(new MaterialRequirement(ResourceKey.parse("minecraft:stone"), 1, false));
            }
        };
    }

    private static ConfigSerializer configSerializer(ResourceKey nodeType, int schemaVersion) {
        return new ConfigSerializer() {
            @Override
            public ResourceKey nodeType() {
                return nodeType;
            }

            @Override
            public int schemaVersion() {
                return schemaVersion;
            }

            @Override
            public BlueprintData normalize(BlueprintData config) {
                return config;
            }

            @Override
            public BlueprintData transform(BlueprintData config, Transform transform) {
                return config;
            }

            @Override
            public ValidationReport validate(BlueprintData config) {
                return ValidationReport.empty();
            }
        };
    }

    private static ConstraintProvider constraintProvider(ResourceKey id) {
        return new ConstraintProvider() {
            @Override
            public ResourceKey id() {
                return id;
            }

            @Override
            public boolean supports(ConstraintContext context) {
                return true;
            }

            @Override
            public ValidationReport validate(ConstraintContext context) {
                return ValidationReport.empty();
            }
        };
    }

    private static NodeSchema schema(
            ResourceKey nodeType,
            int version,
            String fieldName,
            NodeSchema.FieldType fieldType,
            boolean required) {
        return new NodeSchema(
                nodeType,
                version,
                Map.of(fieldName, new NodeSchema.Field(fieldType, required, null)));
    }

    private static BlueprintDocument document(List<BlueprintNode> nodes, Map<String, String> schemaVersions) {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", nodes, List.of(), List.of(), Map.of())),
                schemaVersions);
    }

    private static BlueprintNode node(String id, ResourceKey nodeType, BlueprintData config) {
        return new BlueprintNode(
                id,
                nodeType,
                new Vec3i(0, 0, 0),
                Transform.identity,
                config,
                Set.of(),
                PlacementStrategy.requireEmpty,
                List.of());
    }

    @SuppressWarnings("unused")
    private static CaptureContext<Object> captureContext() {
        return new CaptureContext<>(
                new Object(),
                new SelectionBox(new Vec3i(0, 0, 0), new Vec3i(1, 1, 1)),
                ClipboardMode.copy,
                Map.of());
    }
}
