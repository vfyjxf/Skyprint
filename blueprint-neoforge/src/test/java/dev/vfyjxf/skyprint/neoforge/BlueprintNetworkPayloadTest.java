package dev.vfyjxf.skyprint.neoforge;

import static org.junit.jupiter.api.Assertions.assertEquals;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.PlacementIntent;
import dev.vfyjxf.skyprint.core.math.Mirror;
import dev.vfyjxf.skyprint.core.math.Rotation;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.storage.BlueprintStorage;
import dev.vfyjxf.skyprint.neoforge.network.BlueprintBuildRequestPayload;
import dev.vfyjxf.skyprint.neoforge.network.BlueprintNetwork;

import net.minecraft.core.BlockPos;
import net.minecraft.core.RegistryAccess;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;

import org.junit.jupiter.api.Test;

import java.util.Map;

import io.netty.buffer.Unpooled;

final class BlueprintNetworkPayloadTest {
    @Test
    void buildRequestPayloadRoundTrips() {
        BlueprintDocument document = BlueprintDevelopmentLibrary.find(ResourceKey.parse("blueprint:dev_starter_pad"))
                .orElseThrow();
        BlueprintBuildRequestPayload payload = new BlueprintBuildRequestPayload(
                ResourceLocation.fromNamespaceAndPath("blueprint", "dev_starter_pad"),
                new BlockPos(4, 70, -2),
                Rotation.clockwise90,
                Mirror.frontBack,
                Map.of(1, -1, 3, 2),
                BlueprintStorage.toJson(document));
        RegistryFriendlyByteBuf buffer = new RegistryFriendlyByteBuf(Unpooled.buffer(), RegistryAccess.EMPTY);

        BlueprintBuildRequestPayload.streamCodec.encode(buffer, payload);
        BlueprintBuildRequestPayload decoded = BlueprintBuildRequestPayload.streamCodec.decode(buffer);

        assertEquals(payload, decoded);
        assertEquals(document.id(), BlueprintStorage.fromJson(decoded.documentJson()).id());
    }

    @Test
    void buildRequestConvertsToIntentWithoutDoubleAnchoring() {
        BlueprintDocument document = BlueprintDevelopmentLibrary.find(ResourceKey.parse("blueprint:dev_starter_pad"))
                .orElseThrow();
        BlueprintBuildRequestPayload payload = new BlueprintBuildRequestPayload(
                ResourceLocation.fromNamespaceAndPath("blueprint", "dev_starter_pad"),
                new BlockPos(4, 70, -2),
                Rotation.clockwise90,
                Mirror.frontBack,
                Map.of(1, -1));

        PlacementIntent intent = BlueprintNetwork.toPlacementIntent(document, payload);

        assertEquals(new Vec3i(4, 70, -2), intent.anchor());
        assertEquals(new Vec3i(0, 0, 0), intent.transform().translation());
        assertEquals(Map.of(1, -1), intent.layerOffsets());
    }

    @Test
    void buildRequestFactoryCarriesDocumentJsonForCapturedBlueprints() {
        BlueprintDocument document = BlueprintDevelopmentLibrary.find(
                ResourceKey.parse("blueprint:dev_multilayer_fluid_entity_cell")).orElseThrow();

        BlueprintBuildRequestPayload payload = BlueprintBuildRequestPayload.withDocument(
                document,
                new BlockPos(0, 64, 0),
                Rotation.none,
                Mirror.none,
                Map.of());

        assertEquals(document.id(), ResourceKey.parse(payload.blueprintId().toString()));
        assertEquals(document.id(), BlueprintStorage.fromJson(payload.documentJson()).id());
    }
}
