package dev.vfyjxf.skyprint.neoforge.configuration;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.placement.PlacementPlanner;
import dev.vfyjxf.skyprint.neoforge.data.BlueprintNbtData;

import net.minecraft.nbt.CompoundTag;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class BlockConfigurationParser {
    public static final String configureKey = PlacementPlanner.configureKey;
    public static final String operationsKey = "operations";
    public static final String typeKey = "type";
    public static final String payloadKey = "payload";
    public static final ResourceKey blockEntityDataType = ResourceKey.parse("neoforge:block_entity_data");

    private BlockConfigurationParser() {
    }

    public static BlueprintData singleBlockEntityData(CompoundTag data) {
        Objects.requireNonNull(data, "data");
        BlueprintData operation = operation(blockEntityDataType, BlueprintNbtData.fromCompound(data));
        return BlueprintData.object(Map.of(operationsKey, BlueprintData.array(List.of(operation))));
    }

    public static BlueprintData operation(ResourceKey type, BlueprintData payload) {
        Objects.requireNonNull(type, "type");
        return BlueprintData.object(Map.of(
                typeKey,
                BlueprintData.string(type.toString()),
                payloadKey,
                payload == null ? BlueprintData.emptyObject() : payload));
    }

    public static BlueprintData configure(BlueprintData operation) {
        BlueprintData configure = BlueprintData.object(Map.of(operationsKey, BlueprintData.array(List.of(operation))));
        return BlueprintData.object(Map.of(PlacementPlanner.configureKey, configure));
    }

    public static BlueprintData mergeIntoNodeConfig(
            String stateText,
            BlueprintData configure,
            int round,
            int delayTicks) {
        Map<String, BlueprintData> values = new LinkedHashMap<>();
        values.put("state", BlueprintData.string(stateText));
        values.put(PlacementPlanner.configureKey, configure);
        if (round > 0) {
            values.put(PlacementPlanner.configureRoundKey, BlueprintData.integer(round));
        }
        if (delayTicks > 0) {
            values.put(PlacementPlanner.configureDelayTicksKey, BlueprintData.integer(delayTicks));
        }
        return BlueprintData.object(values);
    }

    public static List<BlockConfigurationContext> parse(BlueprintData nodeConfig) {
        if (!nodeConfig.isObject() || !nodeConfig.has(PlacementPlanner.configureKey)) {
            return List.of();
        }
        BlueprintData configure = nodeConfig.required(PlacementPlanner.configureKey);
        if (!configure.has(operationsKey)) {
            return List.of();
        }
        BlueprintData operations = configure.required(operationsKey);
        return operations.asArray().stream()
                .map(BlockConfigurationParser::parseOperation)
                .toList();
    }

    private static BlockConfigurationContext parseOperation(BlueprintData operation) {
        ResourceKey type = ResourceKey.parse(operation.required(typeKey).asText());
        BlueprintData payload = operation.has(payloadKey)
                ? operation.required(payloadKey)
                : BlueprintData.emptyObject();
        return new BlockConfigurationContext(type, payload);
    }
}
