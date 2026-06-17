package dev.vfyjxf.skyprint.api.schema;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.Base64;
import java.util.Map;
import java.util.Objects;

public final class NodeSchemaValidator {
    public NodeSchemaValidationResult validate(NodeSchema schema, BlueprintData config) {
        Objects.requireNonNull(schema, "schema");
        Objects.requireNonNull(config, "config");

        ValidationReport report = ValidationReport.empty();
        JsonElement configNode = config.node();
        if (!configNode.isJsonObject()) {
            report.add(error(
                    "invalid_config_type",
                    "Node config must be an object for schema " + schema.nodeType(),
                    "config"));
            return new NodeSchemaValidationResult(BlueprintData.emptyObject(), report);
        }

        JsonObject normalized = configNode.deepCopy().getAsJsonObject();
        reportUnknownFields(schema, normalized, report);
        for (Map.Entry<String, NodeSchema.Field> entry : schema.fields().entrySet()) {
            String fieldName = entry.getKey();
            NodeSchema.Field field = entry.getValue();
            JsonElement value = normalized.get(fieldName);
            if (value == null || value.isJsonNull()) {
                if (field.required()) {
                    report.add(error(
                            "missing_required_field",
                            "Missing required field " + fieldName,
                            location(fieldName)));
                } else if (!field.defaultValue().equals(BlueprintData.emptyObject())) {
                    normalized.add(fieldName, field.defaultValue().node());
                }
                continue;
            }
            if (!matches(field.type(), value)) {
                report.add(error(
                        "invalid_field_type",
                        "Field " + fieldName + " must be " + field.type(),
                        location(fieldName)));
            }
        }

        return new NodeSchemaValidationResult(new BlueprintData(normalized), report);
    }

    private static void reportUnknownFields(NodeSchema schema, JsonObject normalized, ValidationReport report) {
        for (String fieldName : normalized.keySet()) {
            if (!schema.fields().containsKey(fieldName)) {
                report.add(error(
                        "unknown_field",
                        "Unknown field " + fieldName + " for schema " + schema.nodeType(),
                        location(fieldName)));
            }
        }
    }

    private static boolean matches(NodeSchema.FieldType type, JsonElement value) {
        return switch (type) {
            case string -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isString();
            case number -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber();
            case bool -> value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean();
            case list -> value.isJsonArray();
            case map -> value.isJsonObject();
            case binary ->
                value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() && isBase64(value.getAsString());
            case resourceId ->
                value.isJsonPrimitive() && value.getAsJsonPrimitive().isString() && isResourceId(value.getAsString());
        };
    }

    private static boolean isResourceId(String value) {
        try {
            ResourceKey.parse(value);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static boolean isBase64(String value) {
        try {
            Base64.getDecoder().decode(value);
            return true;
        } catch (IllegalArgumentException exception) {
            return false;
        }
    }

    private static String location(String fieldName) {
        return "field:" + fieldName;
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
