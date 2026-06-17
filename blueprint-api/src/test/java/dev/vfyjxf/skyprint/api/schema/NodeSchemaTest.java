package dev.vfyjxf.skyprint.api.schema;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

final class NodeSchemaTest {
    @Test
    void schemaFieldsCarryTypeRequiredFlagAndDefaultValue() {
        NodeSchema.Field field = new NodeSchema.Field(
                NodeSchema.FieldType.string,
                true,
                BlueprintData.string("stone"));
        Map<String, NodeSchema.Field> fields = new HashMap<>();
        fields.put("block", field);

        NodeSchema schema = new NodeSchema(ResourceKey.parse("blueprint:block"), 2, fields);
        fields.clear();

        assertEquals(2, schema.schemaVersion());
        assertEquals(field, schema.fields().get("block"));
        assertTrue(schema.fields().get("block").required());
        assertEquals("stone", schema.fields().get("block").defaultValue().asText());
        assertThrows(UnsupportedOperationException.class, () -> schema.fields().put("other", field));
    }

    @Test
    void fieldDefaultsNullDefaultValueToEmptyObject() {
        NodeSchema.Field field = new NodeSchema.Field(NodeSchema.FieldType.map, false, null);

        assertTrue(field.defaultValue().node().isJsonObject());
        assertTrue(field.defaultValue().node().getAsJsonObject().isEmpty());
    }

    @Test
    void schemaRejectsInvalidFields() {
        assertThrows(NullPointerException.class, () -> new NodeSchema.Field(null, true, BlueprintData.emptyObject()));
        assertThrows(NullPointerException.class, () -> new NodeSchema(ResourceKey.parse("blueprint:block"), 1, null));
        assertThrows(IllegalArgumentException.class,
                () -> new NodeSchema(ResourceKey.parse("blueprint:block"), 0, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new NodeSchema(
                ResourceKey.parse("blueprint:block"),
                1,
                Map.of(" ", new NodeSchema.Field(NodeSchema.FieldType.string, false, null))));
    }
}
