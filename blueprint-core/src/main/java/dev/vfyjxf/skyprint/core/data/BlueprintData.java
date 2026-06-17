package dev.vfyjxf.skyprint.core.data;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public record BlueprintData(JsonElement node) {
    private static final Gson gson = new GsonBuilder().disableHtmlEscaping().create();

    public BlueprintData {
        node = Objects.requireNonNull(node, "node").deepCopy();
    }

    public static BlueprintData emptyObject() {
        return new BlueprintData(new JsonObject());
    }

    public static BlueprintData string(String value) {
        return new BlueprintData(new JsonPrimitive(value));
    }

    public static BlueprintData bool(boolean value) {
        return new BlueprintData(new JsonPrimitive(value));
    }

    public static BlueprintData integer(int value) {
        return new BlueprintData(new JsonPrimitive(value));
    }

    public static BlueprintData object(Map<String, BlueprintData> values) {
        Objects.requireNonNull(values, "values");
        JsonObject object = new JsonObject();
        values.forEach((key, value) -> {
            Objects.requireNonNull(key, "key");
            Objects.requireNonNull(value, "value");
            object.add(key, value.node());
        });
        return new BlueprintData(object);
    }

    public static BlueprintData array(List<BlueprintData> values) {
        Objects.requireNonNull(values, "values");
        JsonArray array = new JsonArray();
        values.forEach(value -> array.add(Objects.requireNonNull(value, "value").node()));
        return new BlueprintData(array);
    }

    public static BlueprintData fromJson(String json) {
        Objects.requireNonNull(json, "json");
        try {
            return new BlueprintData(JsonParser.parseString(json));
        } catch (JsonParseException exception) {
            throw new IllegalArgumentException("Invalid blueprint data JSON", exception);
        }
    }

    @Override
    public JsonElement node() {
        return node.deepCopy();
    }

    public BlueprintData required(String field) {
        JsonObject object = asObject();
        JsonElement child = object.get(field);
        if (child == null || child.isJsonNull()) {
            throw new IllegalArgumentException("Missing blueprint data field: " + field);
        }
        return new BlueprintData(child);
    }

    public boolean has(String field) {
        JsonObject object = asObject();
        JsonElement child = object.get(field);
        return child != null && !child.isJsonNull();
    }

    public boolean isObject() {
        return node.isJsonObject();
    }

    public boolean isArray() {
        return node.isJsonArray();
    }

    public String asText() {
        return node.getAsString();
    }

    public boolean asBoolean() {
        return node.getAsBoolean();
    }

    public int asInt() {
        return node.getAsInt();
    }

    public List<BlueprintData> asArray() {
        if (!node.isJsonArray()) {
            throw new IllegalArgumentException("Blueprint data is not an array");
        }
        List<BlueprintData> values = new ArrayList<>();
        node.getAsJsonArray().forEach(element -> values.add(new BlueprintData(element)));
        return List.copyOf(values);
    }

    public String toJson() {
        return gson.toJson(node);
    }

    private JsonObject asObject() {
        if (!node.isJsonObject()) {
            throw new IllegalArgumentException("Blueprint data is not an object");
        }
        return node.getAsJsonObject();
    }
}
