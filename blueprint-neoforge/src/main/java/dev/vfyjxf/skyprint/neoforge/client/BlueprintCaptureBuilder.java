package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationParser;
import dev.vfyjxf.skyprint.neoforge.data.BlueprintNbtData;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeBlockPlacementAdapter;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class BlueprintCaptureBuilder {
    private static final Set<String> unsafeBlockEntityKeys = Set.of("id", "x", "y", "z", "UUID", "Lock");
    private static final Set<String> unsafeEntityKeys = Set.of("UUID", "Pos", "Motion", "Rotation", "Dimension",
            "PortalCooldown");

    private BlueprintCaptureBuilder() {
    }

    public static BlueprintNode blockNode(Vec3i relative, BlockState state, CompoundTag blockEntityData) {
        Objects.requireNonNull(relative, "relative");
        Objects.requireNonNull(state, "state");
        Map<String, BlueprintData> config = new LinkedHashMap<>();
        config.put("state", BlueprintData.string(BlockStateParser.serialize(state)));
        Set<String> tags = Set.of("captured");
        if (blockEntityData != null) {
            CompoundTag safeData = safeBlockEntityData(blockEntityData);
            if (!safeData.isEmpty()) {
                config.put(
                        BlockConfigurationParser.configureKey,
                        BlockConfigurationParser.singleBlockEntityData(safeData));
                tags = Set.of("captured", "block_entity");
            }
        }
        return blockNode("block", relative, BlueprintData.object(config), tags);
    }

    public static BlueprintNode fluidNode(Vec3i relative, FluidState fluid) {
        Objects.requireNonNull(relative, "relative");
        Objects.requireNonNull(fluid, "fluid");
        ResourceLocation fluidKey = BuiltInRegistries.FLUID.getKey(fluid.getType());
        Map<String, BlueprintData> config = Map.of(
                "state",
                BlueprintData.string(BlockStateParser.serialize(fluid.createLegacyBlock())),
                "fluid",
                BlueprintData.string(fluidKey == null ? "minecraft:empty" : fluidKey.toString()),
                "source",
                BlueprintData.bool(fluid.isSource()));
        return blockNode("fluid", relative, BlueprintData.object(config), Set.of("captured", "fluid"));
    }

    public static BlueprintNode entityNode(
            String idSuffix,
            Vec3i blockRelative,
            String entityType,
            CompoundTag entityData,
            double relativeX,
            double relativeY,
            double relativeZ) {
        Objects.requireNonNull(idSuffix, "idSuffix");
        Objects.requireNonNull(blockRelative, "blockRelative");
        Objects.requireNonNull(entityType, "entityType");
        CompoundTag safeData = safeEntityData(entityData == null ? new CompoundTag() : entityData);
        safeData.putString("id", entityType);
        Map<String, BlueprintData> config = new LinkedHashMap<>();
        config.put(NeoForgeEntityBlueprint.entityTypeKey, BlueprintData.string(entityType));
        config.put(NeoForgeEntityBlueprint.entityDataKey, BlueprintNbtData.fromCompound(safeData));
        config.put(NeoForgeEntityBlueprint.relativePositionKey, BlueprintData.fromJson(
                "[" + relativeX + "," + relativeY + "," + relativeZ + "]"));
        return new BlueprintNode(
                nodeId("entity_" + idSuffix, blockRelative),
                NeoForgeEntityBlueprint.nodeTypeKey,
                blockRelative,
                Transform.identity,
                BlueprintData.object(config),
                Set.of("captured", "entity", "reserved_api"),
                PlacementStrategy.ignoreExisting,
                List.of());
    }

    public static CompoundTag safeBlockEntityData(CompoundTag data) {
        CompoundTag copy = Objects.requireNonNull(data, "data").copy();
        unsafeBlockEntityKeys.forEach(copy::remove);
        return copy;
    }

    public static CompoundTag safeEntityData(CompoundTag data) {
        CompoundTag copy = Objects.requireNonNull(data, "data").copy();
        unsafeEntityKeys.forEach(copy::remove);
        return copy;
    }

    private static BlueprintNode blockNode(String prefix, Vec3i relative, BlueprintData config, Set<String> tags) {
        return new BlueprintNode(
                nodeId(prefix, relative),
                NeoForgeBlockPlacementAdapter.nodeTypeKey,
                relative,
                Transform.identity,
                config,
                tags,
                PlacementStrategy.requireEmpty,
                List.of());
    }

    private static String nodeId(String prefix, Vec3i position) {
        return prefix + "_" + position.x() + "_" + position.y() + "_" + position.z();
    }
}
