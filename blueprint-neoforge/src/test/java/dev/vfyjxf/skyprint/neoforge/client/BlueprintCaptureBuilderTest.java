package dev.vfyjxf.skyprint.neoforge.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationContext;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationParser;
import dev.vfyjxf.skyprint.neoforge.data.BlueprintNbtData;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeBlockPlacementAdapter;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;

import org.junit.jupiter.api.Test;

final class BlueprintCaptureBuilderTest {
    @Test
    void blockEntityCaptureKeepsOnlyPortableData() {
        CompoundTag raw = new CompoundTag();
        raw.putString("id", "minecraft:barrel");
        raw.putInt("x", 10);
        raw.putInt("y", 64);
        raw.putInt("z", 10);
        raw.putString("UUID", "not-portable");
        raw.putString("Lock", "secret");
        raw.putString("CustomName", "\"Input\"");
        raw.putInt("TransferCooldown", 3);

        BlueprintNode node = BlueprintCaptureBuilder.blockNode(
                new Vec3i(0, 0, 0),
                Blocks.BARREL.defaultBlockState(),
                raw);

        assertTrue(node.config().has(BlockConfigurationParser.configureKey));
        assertTrue(node.tags().contains("block_entity"));
        BlockConfigurationContext configuration = BlockConfigurationParser.parse(node.config()).getFirst();
        assertEquals(BlockConfigurationParser.blockEntityDataType, configuration.type());
        CompoundTag safe = BlueprintNbtData.toCompound(configuration.payload());
        assertFalse(safe.contains("id"));
        assertFalse(safe.contains("x"));
        assertFalse(safe.contains("y"));
        assertFalse(safe.contains("z"));
        assertFalse(safe.contains("UUID"));
        assertFalse(safe.contains("Lock"));
        assertEquals("\"Input\"", safe.getString("CustomName"));
        assertEquals(3, safe.getInt("TransferCooldown"));
    }

    @Test
    void waterCaptureCreatesPlaceableBlockStateWithFluidMetadata() {
        BlueprintNode node = BlueprintCaptureBuilder.fluidNode(new Vec3i(1, 0, 2), Fluids.WATER.defaultFluidState());

        assertEquals(NeoForgeBlockPlacementAdapter.nodeTypeKey, node.nodeType());
        assertEquals("minecraft:water", node.config().required("fluid").asText());
        assertEquals(true, node.config().required("source").asBoolean());
        assertTrue(node.config().required("state").asText().startsWith("minecraft:water"));
        assertTrue(node.tags().contains("fluid"));
    }

    @Test
    void entityCaptureStripsVolatileDataAndKeepsReservedNodePayload() {
        CompoundTag raw = new CompoundTag();
        raw.putString("UUID", "volatile");
        raw.putString("Dimension", "minecraft:overworld");
        raw.putInt("PortalCooldown", 80);
        raw.putString("CustomName", "\"Marker\"");

        BlueprintNode node = BlueprintCaptureBuilder.entityNode(
                "0",
                new Vec3i(2, 1, 3),
                "minecraft:item_display",
                raw,
                2.5,
                1.0,
                3.5);

        assertEquals(NeoForgeEntityBlueprint.nodeTypeKey, node.nodeType());
        assertEquals("minecraft:item_display", node.config().required(NeoForgeEntityBlueprint.entityTypeKey).asText());
        assertTrue(node.tags().contains("reserved_api"));
        CompoundTag safe = BlueprintNbtData.toCompound(node.config().required(NeoForgeEntityBlueprint.entityDataKey));
        assertEquals("minecraft:item_display", safe.getString("id"));
        assertEquals("\"Marker\"", safe.getString("CustomName"));
        assertFalse(safe.contains("UUID"));
        assertFalse(safe.contains("Dimension"));
        assertFalse(safe.contains("PortalCooldown"));
        BlueprintData relative = node.config().required(NeoForgeEntityBlueprint.relativePositionKey);
        assertEquals("[2.5,1.0,3.5]", relative.toJson());
    }
}
