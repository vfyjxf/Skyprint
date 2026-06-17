package dev.vfyjxf.skyprint.api.schema;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

final class NodeSchemaValidatorTest {
    @Test
    void validatesRequiredFieldsAndFieldTypes() {
        NodeSchema schema = schema(Map.of(
                "block", new NodeSchema.Field(NodeSchema.FieldType.resourceId, true, null),
                "powered", new NodeSchema.Field(NodeSchema.FieldType.bool, true, null),
                "count", new NodeSchema.Field(NodeSchema.FieldType.number, false, BlueprintData.integer(1))));
        BlueprintData config = BlueprintData.object(Map.of(
                "block", BlueprintData.string("minecraft:stone"),
                "powered", BlueprintData.string("yes")));

        NodeSchemaValidationResult result = new NodeSchemaValidator().validate(schema, config);

        assertTrue(result.hasErrors());
        assertEquals(ListOf.codes("invalid_field_type"),
                result.report().diagnostics().stream().map(Diagnostic::code).toList());
        assertEquals("field:powered", result.report().diagnostics().getFirst().location());
    }

    @Test
    void appliesDefaultsForMissingOptionalFields() {
        NodeSchema schema = schema(Map.of(
                "block", new NodeSchema.Field(NodeSchema.FieldType.resourceId, true, null),
                "count", new NodeSchema.Field(NodeSchema.FieldType.number, false, BlueprintData.integer(4))));
        BlueprintData config = BlueprintData.object(Map.of(
                "block", BlueprintData.string("minecraft:stone")));

        NodeSchemaValidationResult result = new NodeSchemaValidator().validate(schema, config);

        assertTrue(result.report().diagnostics().isEmpty());
        assertEquals("minecraft:stone", result.normalizedConfig().required("block").asText());
        assertEquals(4, result.normalizedConfig().required("count").asInt());
    }

    @Test
    void reportsMissingRequiredFields() {
        NodeSchema schema = schema(Map.of(
                "block", new NodeSchema.Field(NodeSchema.FieldType.resourceId, true, null)));

        NodeSchemaValidationResult result = new NodeSchemaValidator().validate(schema, BlueprintData.emptyObject());

        assertTrue(result.hasErrors());
        assertEquals("missing_required_field", result.report().diagnostics().getFirst().code());
        assertEquals("field:block", result.report().diagnostics().getFirst().location());
    }

    @Test
    void reportsUnknownFieldsButPreservesThemInNormalizedConfig() {
        NodeSchema schema = schema(Map.of(
                "block", new NodeSchema.Field(NodeSchema.FieldType.resourceId, true, null)));
        BlueprintData config = BlueprintData.object(Map.of(
                "block", BlueprintData.string("minecraft:stone"),
                "extra", BlueprintData.bool(true)));

        NodeSchemaValidationResult result = new NodeSchemaValidator().validate(schema, config);

        assertEquals("unknown_field", result.report().diagnostics().getFirst().code());
        assertEquals(true, result.normalizedConfig().required("extra").asBoolean());
    }

    @Test
    void rejectsNonObjectConfig() {
        NodeSchema schema = schema(Map.of(
                "block", new NodeSchema.Field(NodeSchema.FieldType.resourceId, true, null)));

        NodeSchemaValidationResult result = new NodeSchemaValidator().validate(schema,
                BlueprintData.string("minecraft:stone"));

        assertTrue(result.hasErrors());
        assertEquals("invalid_config_type", result.report().diagnostics().getFirst().code());
        assertTrue(result.normalizedConfig().node().isJsonObject());
    }

    @Test
    void validatesAllSupportedFieldTypes() {
        NodeSchema schema = schema(Map.of(
                "string", new NodeSchema.Field(NodeSchema.FieldType.string, true, null),
                "number", new NodeSchema.Field(NodeSchema.FieldType.number, true, null),
                "boolean", new NodeSchema.Field(NodeSchema.FieldType.bool, true, null),
                "list", new NodeSchema.Field(NodeSchema.FieldType.list, true, null),
                "map", new NodeSchema.Field(NodeSchema.FieldType.map, true, null),
                "binary", new NodeSchema.Field(NodeSchema.FieldType.binary, true, null),
                "resource", new NodeSchema.Field(NodeSchema.FieldType.resourceId, true, null)));
        BlueprintData config = BlueprintData.fromJson("""
                {
                  "string": "text",
                  "number": 2,
                  "boolean": true,
                  "list": [1, 2],
                  "map": {"key": "value"},
                  "binary": "AQID",
                  "resource": "minecraft:stone"
                }
                """);

        NodeSchemaValidationResult result = new NodeSchemaValidator().validate(schema, config);

        assertTrue(result.report().diagnostics().isEmpty());
    }

    @Test
    void rejectsInvalidResourceIdsAndBinaryValues() {
        NodeSchema schema = schema(Map.of(
                "binary", new NodeSchema.Field(NodeSchema.FieldType.binary, true, null),
                "resource", new NodeSchema.Field(NodeSchema.FieldType.resourceId, true, null)));
        BlueprintData config = BlueprintData.object(Map.of(
                "binary", BlueprintData.string("not base64!"),
                "resource", BlueprintData.string("stone")));

        NodeSchemaValidationResult result = new NodeSchemaValidator().validate(schema, config);

        assertEquals(ListOf.codes("invalid_field_type", "invalid_field_type"),
                result.report().diagnostics().stream().map(Diagnostic::code).toList());
    }

    @Test
    void rejectsNullInputs() {
        NodeSchema schema = schema(Map.of());
        NodeSchemaValidator validator = new NodeSchemaValidator();

        assertThrows(NullPointerException.class, () -> validator.validate(null, BlueprintData.emptyObject()));
        assertThrows(NullPointerException.class, () -> validator.validate(schema, null));
    }

    private static NodeSchema schema(Map<String, NodeSchema.Field> fields) {
        return new NodeSchema(ResourceKey.parse("blueprint:block"), 1, fields);
    }

    private static final class ListOf {
        static List<String> codes(String... codes) {
            return List.of(codes);
        }
    }
}
