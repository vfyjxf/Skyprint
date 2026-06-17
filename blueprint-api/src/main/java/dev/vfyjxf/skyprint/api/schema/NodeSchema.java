package dev.vfyjxf.skyprint.api.schema;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.Map;
import java.util.Objects;

public record NodeSchema(
        ResourceKey nodeType,
        int schemaVersion,
        Map<String, Field> fields) {
    public NodeSchema {
        Objects.requireNonNull(nodeType, "nodeType");
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("Node schema version must be positive");
        }
        fields = Map.copyOf(Objects.requireNonNull(fields, "fields"));
        fields.forEach((name, field) -> {
            if (name == null || name.isBlank()) {
                throw new IllegalArgumentException("Node schema field name must not be blank");
            }
            Objects.requireNonNull(field, "field");
        });
    }

    public record Field(
            FieldType type,
            boolean required,
            BlueprintData defaultValue) {
        public Field {
            Objects.requireNonNull(type, "type");
            defaultValue = defaultValue == null ? BlueprintData.emptyObject() : defaultValue;
        }
    }

    public enum FieldType {
        string, number, bool, list, map, binary, resourceId
    }
}
