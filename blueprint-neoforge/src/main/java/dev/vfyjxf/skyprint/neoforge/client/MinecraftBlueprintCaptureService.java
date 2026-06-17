package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.SelectionBox;
import dev.vfyjxf.skyprint.core.interaction.SelectionCaptureService;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeBlockPlacementAdapter;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

public final class MinecraftBlueprintCaptureService implements SelectionCaptureService {
    private final Minecraft minecraft;

    public MinecraftBlueprintCaptureService(Minecraft minecraft) {
        this.minecraft = Objects.requireNonNull(minecraft, "minecraft");
    }

    @Override
    public BlueprintDocument capture(SelectionBox selection, ClipboardMode mode) {
        Level level = minecraft.level;
        if (level == null) {
            throw new IllegalStateException("No client level is loaded");
        }
        List<BlueprintNode> nodes = new ArrayList<>();
        Vec3i min = selection.min();
        for (int y = selection.min().y(); y <= selection.max().y(); y++) {
            for (int z = selection.min().z(); z <= selection.max().z(); z++) {
                for (int x = selection.min().x(); x <= selection.max().x(); x++) {
                    BlockPos position = new BlockPos(x, y, z);
                    if (!level.isLoaded(position)) {
                        continue;
                    }
                    BlockState state = level.getBlockState(position);
                    FluidState fluid = level.getFluidState(position);
                    if (state.isAir() && fluid.isEmpty()) {
                        continue;
                    }
                    Vec3i relative = new Vec3i(x - min.x(), y - min.y(), z - min.z());
                    if (!state.isAir()) {
                        nodes.add(blockNode(level, position, relative, state));
                    } else if (!fluid.isEmpty()) {
                        nodes.add(BlueprintCaptureBuilder.fluidNode(relative, fluid));
                    }
                }
            }
        }
        List<BlueprintNode> entityNodes = capturedEntityNodes(level, selection);
        nodes.addAll(entityNodes);
        BlueprintModule root = new BlueprintModule(
                "root",
                "Captured Selection",
                nodes,
                List.of(),
                List.of(),
                moduleParameters(selection, mode, entityNodes.size()));
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:captured_" + Long.toUnsignedString(System.nanoTime(), 36)),
                "Captured Selection",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of(
                        NeoForgeBlockPlacementAdapter.nodeTypeKey.toString(),
                        "1",
                        NeoForgeEntityBlueprint.nodeTypeKey.toString(),
                        "1"));
    }

    private static BlueprintNode blockNode(Level level, BlockPos position, Vec3i relative, BlockState state) {
        BlockEntity blockEntity = level.getBlockEntity(position);
        CompoundTag blockEntityData = blockEntity == null || blockEntity.onlyOpCanSetNbt()
                ? null
                : blockEntity.saveWithoutMetadata(level.registryAccess());
        return BlueprintCaptureBuilder.blockNode(relative, state, blockEntityData);
    }

    private static Map<String, String> moduleParameters(
            SelectionBox selection,
            ClipboardMode mode,
            int capturedEntityCount) {
        Map<String, String> parameters = new LinkedHashMap<>();
        parameters.put("captureMode", mode.name().toLowerCase(Locale.ROOT));
        parameters.put("selectionMin", selection.min().x() + "," + selection.min().y() + "," + selection.min().z());
        parameters.put("selectionMax", selection.max().x() + "," + selection.max().y() + "," + selection.max().z());
        parameters.put("volume", Long.toString(selection.volume()));
        parameters.put("capturedEntities", Integer.toString(capturedEntityCount));
        return Map.copyOf(parameters);
    }

    public static List<BlueprintNode> capturedEntityNodes(Level level, SelectionBox selection) {
        AABB bounds = new AABB(
                selection.min().x(),
                selection.min().y(),
                selection.min().z(),
                selection.max().x() + 1.0,
                selection.max().y() + 1.0,
                selection.max().z() + 1.0);
        List<BlueprintNode> entities = new ArrayList<>();
        Vec3i min = selection.min();
        int index = 0;
        for (Entity entity : level.getEntities((Entity) null, bounds, entity -> !(entity instanceof Player))) {
            if (!entity.shouldBeSaved() || entity.onlyOpCanSetNbt()) {
                continue;
            }
            CompoundTag data = new CompoundTag();
            if (entity.save(data)) {
                ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
                if (type != null) {
                    Vec3i blockRelative = new Vec3i(
                            (int) Math.floor(entity.getX()) - min.x(),
                            (int) Math.floor(entity.getY()) - min.y(),
                            (int) Math.floor(entity.getZ()) - min.z());
                    entities.add(BlueprintCaptureBuilder.entityNode(
                            Integer.toString(index++),
                            blockRelative,
                            type.toString(),
                            data,
                            entity.getX() - min.x(),
                            entity.getY() - min.y(),
                            entity.getZ() - min.z()));
                }
            }
        }
        return List.copyOf(entities);
    }
}
