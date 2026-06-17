package dev.vfyjxf.skyprint.core.data;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import com.google.gson.JsonObject;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

final class BlueprintDataTest {
    @Test
    void createsStableObjectData() {
        BlueprintData data = BlueprintData.object(Map.of(
                "id", BlueprintData.string("minecraft:oak_planks"),
                "waterlogged", BlueprintData.bool(false),
                "delay", BlueprintData.integer(2)));

        assertEquals("minecraft:oak_planks", data.required("id").asText());
        assertEquals(false, data.required("waterlogged").asBoolean());
        assertEquals(2, data.required("delay").asInt());
        assertTrue(data.has("id"));
        assertTrue(data.toJson().contains("oak_planks"));
    }

    @Test
    void nodeAccessorReturnsDefensiveCopy() {
        BlueprintData data = BlueprintData.object(Map.of(
                "id", BlueprintData.string("minecraft:oak_planks")));

        JsonObject exposed = data.node().getAsJsonObject();
        exposed.addProperty("id", "minecraft:birch_planks");
        exposed.addProperty("extra", true);

        assertEquals("minecraft:oak_planks", data.required("id").asText());
        assertThrows(IllegalArgumentException.class, () -> data.required("extra"));
    }

    @Test
    void parsesJsonIntoBlueprintData() {
        BlueprintData data = BlueprintData.fromJson("""
                {
                  "id": "minecraft:oak_planks",
                  "count": 3,
                  "nested": {"enabled": true}
                }
                """);

        assertEquals("minecraft:oak_planks", data.required("id").asText());
        assertEquals(3, data.required("count").asInt());
        assertEquals(true, data.required("nested").required("enabled").asBoolean());
    }

    @Test
    void rejectsInvalidJson() {
        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> BlueprintData.fromJson("{"));

        assertEquals("Invalid blueprint data JSON", exception.getMessage());
    }

    @Test
    void rejectsNullObjectValues() {
        NullPointerException nullMap = assertThrows(NullPointerException.class, () -> BlueprintData.object(null));
        assertEquals("values", nullMap.getMessage());

        Map<String, BlueprintData> nullKey = new HashMap<>();
        nullKey.put(null, BlueprintData.string("minecraft:stone"));
        NullPointerException nullKeyException = assertThrows(
                NullPointerException.class,
                () -> BlueprintData.object(nullKey));
        assertEquals("key", nullKeyException.getMessage());

        Map<String, BlueprintData> nullValue = new HashMap<>();
        nullValue.put("id", null);
        NullPointerException nullValueException = assertThrows(
                NullPointerException.class,
                () -> BlueprintData.object(nullValue));
        assertEquals("value", nullValueException.getMessage());
    }

    @Test
    void rejectsInvalidResourceKeys() {
        assertEquals("minecraft:stone", ResourceKey.parse("minecraft:stone").toString());
        assertThrows(IllegalArgumentException.class, () -> ResourceKey.parse("MissingNamespace"));
        assertThrows(IllegalArgumentException.class, () -> ResourceKey.parse("minecraft:"));
    }
}
