package dev.vfyjxf.skyprint.neoforge.network;

import static java.nio.charset.StandardCharsets.UTF_8;

import dev.vfyjxf.skyprint.core.math.Mirror;
import dev.vfyjxf.skyprint.core.math.Rotation;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.storage.BlueprintStorage;
import dev.vfyjxf.skyprint.neoforge.BlueprintMod;

import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.Map;
import java.util.TreeMap;

public record BlueprintBuildRequestPayload(
        ResourceLocation blueprintId,
        BlockPos anchor,
        Rotation rotation,
        Mirror mirror,
        Map<Integer, Integer> layerOffsets,
        String documentJson) implements CustomPacketPayload {
    private static final int maxDocumentJsonBytes = 1_048_576;

    public BlueprintBuildRequestPayload {
        layerOffsets = Map.copyOf(layerOffsets == null ? Map.of() : layerOffsets);
        documentJson = documentJson == null || documentJson.isBlank() ? null : documentJson;
    }

    public BlueprintBuildRequestPayload(ResourceLocation blueprintId, BlockPos anchor, Rotation rotation,
            Mirror mirror, Map<Integer, Integer> layerOffsets) {
        this(blueprintId, anchor, rotation, mirror, layerOffsets, null);
    }

    public BlueprintBuildRequestPayload(ResourceLocation blueprintId, BlockPos anchor, Rotation rotation,
            Mirror mirror) {
        this(blueprintId, anchor, rotation, mirror, Map.of(), null);
    }

    public static BlueprintBuildRequestPayload withDocument(
            BlueprintDocument document,
            BlockPos anchor,
            Rotation rotation,
            Mirror mirror,
            Map<Integer, Integer> layerOffsets) {
        return new BlueprintBuildRequestPayload(
                ResourceLocation.parse(document.id().toString()),
                anchor,
                rotation,
                mirror,
                layerOffsets,
                BlueprintStorage.toJson(document));
    }

    public static final Type<BlueprintBuildRequestPayload> payloadType = new Type<>(
            ResourceLocation.fromNamespaceAndPath(BlueprintMod.modId, "build_request"));
    public static final StreamCodec<RegistryFriendlyByteBuf, BlueprintBuildRequestPayload> streamCodec = CustomPacketPayload
            .codec(
                    BlueprintBuildRequestPayload::write,
                    BlueprintBuildRequestPayload::read);

    @Override
    public Type<BlueprintBuildRequestPayload> type() {
        return payloadType;
    }

    private static BlueprintBuildRequestPayload read(RegistryFriendlyByteBuf buffer) {
        return new BlueprintBuildRequestPayload(
                buffer.readResourceLocation(),
                buffer.readBlockPos(),
                buffer.readEnum(Rotation.class),
                buffer.readEnum(Mirror.class),
                readLayerOffsets(buffer),
                readDocumentJson(buffer));
    }

    private void write(RegistryFriendlyByteBuf buffer) {
        buffer.writeResourceLocation(blueprintId);
        buffer.writeBlockPos(anchor);
        buffer.writeEnum(rotation);
        buffer.writeEnum(mirror);
        buffer.writeVarInt(layerOffsets.size());
        layerOffsets.entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .forEach(entry -> {
                    buffer.writeVarInt(entry.getKey());
                    buffer.writeVarInt(entry.getValue());
                });
        writeDocumentJson(buffer);
    }

    private static Map<Integer, Integer> readLayerOffsets(RegistryFriendlyByteBuf buffer) {
        int size = buffer.readVarInt();
        Map<Integer, Integer> offsets = new TreeMap<>();
        for (int index = 0; index < size; index++) {
            offsets.put(buffer.readVarInt(), buffer.readVarInt());
        }
        return offsets;
    }

    private static String readDocumentJson(RegistryFriendlyByteBuf buffer) {
        byte[] bytes = buffer.readByteArray(maxDocumentJsonBytes);
        return bytes.length == 0 ? null : new String(bytes, UTF_8);
    }

    private void writeDocumentJson(RegistryFriendlyByteBuf buffer) {
        byte[] bytes = documentJson == null
                ? new byte[0]
                : documentJson.getBytes(UTF_8);
        if (bytes.length > maxDocumentJsonBytes) {
            throw new IllegalArgumentException("Blueprint document JSON exceeds network payload limit");
        }
        buffer.writeByteArray(bytes);
    }
}
