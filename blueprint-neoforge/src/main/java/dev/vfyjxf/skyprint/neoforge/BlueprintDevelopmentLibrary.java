package dev.vfyjxf.skyprint.neoforge;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.placement.PlacementPlanner;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationParser;
import dev.vfyjxf.skyprint.neoforge.data.BlueprintNbtData;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;

import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

public final class BlueprintDevelopmentLibrary {
    private static final List<BlueprintDocument> documents = List.of(
            document(
                    "blueprint:dev_starter_pad",
                    "Dev Starter Pad",
                    List.of(
                            block("floor_0_0", 0, 0, 0, "minecraft:stone"),
                            block("floor_1_0", 1, 0, 0, "minecraft:stone"),
                            block("floor_0_1", 0, 0, 1, "minecraft:stone"),
                            block("floor_1_1", 1, 0, 1, "minecraft:stone"),
                            block("marker", 0, 1, 0, "minecraft:glass"))),
            document(
                    "blueprint:dev_tower_slice",
                    "Dev Tower Slice",
                    List.of(
                            block("base", 0, 0, 0, "minecraft:deepslate"),
                            block("middle", 0, 1, 0, "minecraft:glass"),
                            block("top", 0, 2, 0, "minecraft:lantern"))),
            document(
                    "blueprint:dev_conveyor_line",
                    "Dev Conveyor Line",
                    List.of(
                            block("input", 0, 0, 0, "minecraft:barrel"),
                            block("line_1", 1, 0, 0, "minecraft:smooth_stone"),
                            block("line_2", 2, 0, 0, "minecraft:smooth_stone"),
                            block("output", 3, 0, 0, "minecraft:chest"))),
            document(
                    "blueprint:dev_configured_lamps",
                    "Dev Configured Lamps",
                    List.of(
                            state("lamp_off", 0, 0, 0, "minecraft:redstone_lamp[lit=false]"),
                            state("lamp_on", 1, 0, 0, "minecraft:redstone_lamp[lit=true]"),
                            state("facing_observer", 0, 1, 0, "minecraft:observer[facing=north,powered=false]"))),
            document(
                    "blueprint:dev_layered_factory_cell",
                    "Dev Layered Factory Cell",
                    List.of(
                            block("floor_0_0", 0, 0, 0, "minecraft:polished_andesite"),
                            block("floor_1_0", 1, 0, 0, "minecraft:polished_andesite"),
                            block("floor_2_0", 2, 0, 0, "minecraft:polished_andesite"),
                            block("floor_0_1", 0, 0, 1, "minecraft:polished_andesite"),
                            block("floor_1_1", 1, 0, 1, "minecraft:smooth_stone"),
                            block("floor_2_1", 2, 0, 1, "minecraft:polished_andesite"),
                            block("input_barrel", 0, 1, 0, "minecraft:barrel"),
                            state("processing_observer", 1, 1, 0, "minecraft:observer[facing=east,powered=false]"),
                            block("output_chest", 2, 1, 0, "minecraft:chest"),
                            block("upper_support_left", 0, 2, 1, "minecraft:glass"),
                            state("upper_status_lamp", 1, 2, 1, "minecraft:redstone_lamp[lit=true]"),
                            block("upper_support_right", 2, 2, 1, "minecraft:glass"))),
            document(
                    "blueprint:dev_fluid_factory_island",
                    "Dev Fluid Factory Island",
                    List.of(
                            block("base_0_0", 0, 0, 0, "minecraft:stone_bricks"),
                            block("base_1_0", 1, 0, 0, "minecraft:stone_bricks"),
                            block("base_2_0", 2, 0, 0, "minecraft:stone_bricks"),
                            block("base_0_1", 0, 0, 1, "minecraft:stone_bricks"),
                            block("base_1_1", 1, 0, 1, "minecraft:glass"),
                            block("base_2_1", 2, 0, 1, "minecraft:stone_bricks"),
                            state("water_channel", 1, 1, 1, "minecraft:water[level=0]"),
                            state("waterlogged_slab", 1, 1, 0,
                                    "minecraft:oak_slab[type=bottom,waterlogged=true]"),
                            state("input_barrel", 0, 1, 0,
                                    "minecraft:barrel[facing=north,open=false]",
                                    BlueprintData.object(Map.of(
                                            "state",
                                            BlueprintData.string("minecraft:barrel[facing=north,open=false]"),
                                            PlacementPlanner.configureKey,
                                            BlockConfigurationParser.singleBlockEntityData(named("Input Buffer")))),
                                    Set.of("block_entity", "captured")),
                            state("observer", 2, 1, 0, "minecraft:observer[facing=west,powered=false]"),
                            state("lamp", 2, 2, 0, "minecraft:redstone_lamp[lit=true]"),
                            block("safety_glass", 1, 2, 1, "minecraft:tinted_glass"))),
            document(
                    "blueprint:dev_storage_with_data",
                    "Dev Storage With Data",
                    List.of(
                            state("named_barrel", 0, 0, 0,
                                    "minecraft:barrel[facing=north,open=false]",
                                    BlueprintData.object(Map.of(
                                            "state",
                                            BlueprintData.string("minecraft:barrel[facing=north,open=false]"),
                                            PlacementPlanner.configureKey,
                                            BlockConfigurationParser.singleBlockEntityData(named("Blueprint Barrel")),
                                            PlacementPlanner.configureDelayTicksKey,
                                            BlueprintData.integer(1))),
                                    Set.of("block_entity")),
                            state("named_chest", 1, 0, 0,
                                    "minecraft:chest[facing=north,type=single,waterlogged=false]",
                                    BlueprintData.object(Map.of(
                                            "state",
                                            BlueprintData.string(
                                                    "minecraft:chest[facing=north,type=single,waterlogged=false]"),
                                            PlacementPlanner.configureKey,
                                            BlockConfigurationParser.singleBlockEntityData(named("Output Chest")))),
                                    Set.of("block_entity")),
                            block("label_glass", 0, 1, 0, "minecraft:glass"))),
            document(
                    "blueprint:dev_survival_ordering_lab",
                    "Dev Survival Ordering Lab",
                    List.of(
                            state("redstone_line_0", 0, 1, 0, "minecraft:redstone_wire[power=0]"),
                            state("redstone_line_1", 1, 1, 0, "minecraft:redstone_wire[power=0]"),
                            state("rail_path", 2, 1, 0,
                                    "minecraft:rail[shape=north_south,waterlogged=false]"),
                            state("carpet_marker", 3, 1, 0, "minecraft:white_carpet"),
                            state("repeater", 4, 1, 0,
                                    "minecraft:repeater[delay=2,facing=east,locked=false,powered=false]"),
                            block("support_0", 0, 0, 0, "minecraft:smooth_stone"),
                            block("support_1", 1, 0, 0, "minecraft:smooth_stone"),
                            block("support_2", 2, 0, 0, "minecraft:smooth_stone"),
                            block("support_3", 3, 0, 0, "minecraft:smooth_stone"),
                            block("support_4", 4, 0, 0, "minecraft:smooth_stone"),
                            state("target_lamp", 5, 1, 0, "minecraft:redstone_lamp[lit=false]"),
                            block("lamp_support", 5, 0, 0, "minecraft:smooth_stone"))),
            document(
                    "blueprint:dev_multilayer_fluid_entity_cell",
                    "Dev Multilayer Fluid Entity Cell",
                    List.of(
                            state("foundation_0_0", 0, 0, 0, "minecraft:cut_copper"),
                            state("foundation_1_0", 1, 0, 0, "minecraft:cut_copper"),
                            state("foundation_2_0", 2, 0, 0, "minecraft:cut_copper"),
                            state("foundation_3_0", 3, 0, 0, "minecraft:cut_copper"),
                            state("foundation_0_1", 0, 0, 1, "minecraft:cut_copper"),
                            state("foundation_1_1", 1, 0, 1, "minecraft:glass"),
                            state("foundation_2_1", 2, 0, 1, "minecraft:glass"),
                            state("foundation_3_1", 3, 0, 1, "minecraft:cut_copper"),
                            state("water_source", 1, 1, 1, "minecraft:water[level=0]"),
                            state("flowing_water_preview", 2, 1, 1, "minecraft:water[level=3]"),
                            state("waterlogged_output", 3, 1, 1,
                                    "minecraft:oak_stairs[facing=west,half=bottom,shape=straight,waterlogged=true]"),
                            state("configured_barrel", 0, 1, 0,
                                    "minecraft:barrel[facing=east,open=false]",
                                    BlueprintData.object(Map.of(
                                            "state",
                                            BlueprintData.string("minecraft:barrel[facing=east,open=false]"),
                                            PlacementPlanner.configureKey,
                                            BlockConfigurationParser.singleBlockEntityData(
                                                    nbt("{\"CustomName\":\"\\\"Filtered Input\\\"\",\"Items\":[]}")))),
                                    Set.of("block_entity", "configured")),
                            state("configured_hopper", 1, 1, 0,
                                    "minecraft:hopper[enabled=true,facing=east]",
                                    BlueprintData.object(Map.of(
                                            "state",
                                            BlueprintData.string("minecraft:hopper[enabled=true,facing=east]"),
                                            PlacementPlanner.configureKey,
                                            BlockConfigurationParser.singleBlockEntityData(
                                                    nbt("{\"TransferCooldown\":0,\"Items\":[]}")),
                                            PlacementPlanner.configureRoundKey,
                                            BlueprintData.integer(1),
                                            PlacementPlanner.configureDelayTicksKey,
                                            BlueprintData.integer(1))),
                                    Set.of("block_entity", "configured"),
                                    List.of("configured_barrel")),
                            state("observer_clock", 2, 2, 0, "minecraft:observer[facing=west,powered=false]",
                                    List.of("configured_hopper")),
                            state("status_lamp", 3, 2, 0, "minecraft:redstone_lamp[lit=true]",
                                    List.of("observer_clock")),
                            entity("item_display_candidate", 2, 2, 1, "minecraft:item_display",
                                    "{\"item\":{\"id\":\"minecraft:diamond\",\"count\":1}}"))),
            document(
                    "blueprint:dev_large_fluid_processing_yard",
                    "Dev Large Fluid Processing Yard",
                    largeFluidProcessingYardNodes()),
            document(
                    "blueprint:dev_ultra_factory_stress_grid",
                    "Dev Ultra Factory Stress Grid",
                    ultraFactoryStressGridNodes()));

    private BlueprintDevelopmentLibrary() {
    }

    public static List<BlueprintDocument> documents() {
        return documents;
    }

    public static BlueprintDocument first() {
        if (documents.isEmpty()) {
            throw new IllegalStateException("Blueprint development library is empty");
        }
        return documents.getFirst();
    }

    public static Optional<BlueprintDocument> find(ResourceKey id) {
        return documents.stream()
                .filter(document -> document.id().equals(id))
                .findFirst();
    }

    private static BlueprintDocument document(String id, String name, List<BlueprintNode> nodes) {
        return new BlueprintDocument(
                ResourceKey.parse(id),
                name,
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", nodes, List.of(), List.of(), Map.of())),
                Map.of(
                        "blueprint:block",
                        "1",
                        NeoForgeEntityBlueprint.nodeTypeKey.toString(),
                        "1"));
    }

    private static List<BlueprintNode> largeFluidProcessingYardNodes() {
        List<BlueprintNode> nodes = new ArrayList<>();
        for (int x = 0; x < 12; x++) {
            for (int z = 0; z < 10; z++) {
                String block = (x + z) % 3 == 0 ? "minecraft:polished_andesite" : "minecraft:smooth_stone";
                nodes.add(block("yard_floor_" + x + "_" + z, x, 0, z, block));
            }
        }
        for (int x = 1; x < 11; x++) {
            int level = x == 1 || x == 10 ? 0 : Math.min(7, x - 1);
            nodes.add(state("main_channel_water_" + x, x, 1, 4, "minecraft:water[level=" + level + "]"));
            nodes.add(state("side_channel_water_" + x, x, 1, 6,
                    "minecraft:water[level=" + Math.min(7, 11 - x) + "]"));
        }
        for (int x = 0; x < 12; x++) {
            nodes.add(block("main_channel_back_wall_" + x, x, 1, 3, "minecraft:stone_bricks"));
            nodes.add(block("side_channel_front_wall_" + x, x, 1, 8, "minecraft:stone_bricks"));
        }
        for (int z = 4; z <= 7; z++) {
            nodes.add(block("channel_left_end_wall_" + z, 0, 1, z, "minecraft:stone_bricks"));
            nodes.add(block("channel_right_end_wall_" + z, 11, 1, z, "minecraft:stone_bricks"));
        }
        for (int x = 2; x < 10; x += 2) {
            nodes.add(state("waterlogged_slab_bridge_" + x, x, 1, 5,
                    "minecraft:oak_slab[type=bottom,waterlogged=true]"));
            nodes.add(state("waterlogged_stair_baffle_" + x, x, 1, 7,
                    "minecraft:oak_stairs[facing=east,half=bottom,shape=straight,waterlogged=true]"));
        }
        for (int z = 1; z < 9; z += 2) {
            if (z != 3 && z != 5 && z != 7) {
                nodes.add(state("pipe_glass_left_" + z, 0, 1, z, "minecraft:glass"));
                nodes.add(state("pipe_glass_right_" + z, 11, 1, z, "minecraft:glass"));
            }
            if (z == 1) {
                nodes.add(state("redstone_monitor_" + z, 6, 1, z, "minecraft:redstone_wire[power=0]"));
            }
        }
        nodes.add(configuredBlock(
                "yard_input_barrel",
                1,
                1,
                1,
                "minecraft:barrel[facing=east,open=false]",
                named("Yard Input")));
        nodes.add(configuredBlock(
                "yard_output_chest",
                10,
                1,
                9,
                "minecraft:chest[facing=west,type=single,waterlogged=false]",
                named("Yard Output")));
        nodes.add(state("yard_hopper", 2, 1, 1, "minecraft:hopper[enabled=true,facing=east]",
                List.of("yard_input_barrel")));
        nodes.add(state("yard_status_lamp", 9, 2, 8, "minecraft:redstone_lamp[lit=true]",
                List.of("yard_output_chest")));
        nodes.add(entity("yard_item_display_marker", 6, 2, 5, "minecraft:item_display",
                "{\"item\":{\"id\":\"minecraft:water_bucket\",\"count\":1}}"));
        return List.copyOf(nodes);
    }

    private static List<BlueprintNode> ultraFactoryStressGridNodes() {
        List<BlueprintNode> nodes = new ArrayList<>();
        int size = 28;
        for (int x = 0; x < size; x++) {
            for (int z = 0; z < size; z++) {
                String block = megaFloorBlock(x, z);
                nodes.add(block("mega_floor_" + x + "_" + z, x, 0, z, block));
            }
        }
        for (int z = 3; z < size - 3; z += 6) {
            if (z == 15) {
                continue;
            }
            for (int x = 2; x < size - 2; x++) {
                nodes.add(state("mega_rail_" + x + "_" + z, x, 1, z,
                        "minecraft:rail[shape=east_west,waterlogged=false]"));
                if (x % 3 == 0) {
                    nodes.add(state("mega_redstone_" + x + "_" + (z + 1), x, 1, z + 1,
                            "minecraft:redstone_wire[power=0]"));
                }
            }
        }
        for (int x = 3; x < size - 3; x++) {
            nodes.add(block("mega_water_back_wall_" + x, x, 1, 12, "minecraft:stone_bricks"));
            nodes.add(block("mega_water_front_wall_" + x, x, 1, 16, "minecraft:stone_bricks"));
        }
        for (int z = 13; z <= 15; z++) {
            nodes.add(block("mega_water_left_end_wall_" + z, 3, 1, z, "minecraft:stone_bricks"));
            nodes.add(block("mega_water_right_end_wall_" + z, size - 4, 1, z, "minecraft:stone_bricks"));
        }
        for (int x = 4; x < size - 4; x++) {
            int level = x % 8;
            nodes.add(state("mega_water_channel_a_" + x, x, 1, 13, "minecraft:water[level=" + level + "]"));
            nodes.add(state("mega_water_channel_b_" + x, x, 1, 14,
                    "minecraft:water[level=" + (7 - level) + "]"));
            if (x % 4 == 0) {
                nodes.add(state("mega_waterlogged_bridge_" + x, x, 1, 15,
                        "minecraft:oak_slab[type=bottom,waterlogged=true]"));
            }
        }
        for (int x = 5; x < size - 4; x += 6) {
            for (int z = 5; z < size - 4; z += 6) {
                if (z >= 11 && z <= 17) {
                    continue;
                }
                addSupportTower(nodes, x, z);
                nodes.add(configuredBlock(
                        "mega_barrel_" + x + "_" + z,
                        x + 2,
                        1,
                        z,
                        "minecraft:barrel[facing=north,open=false]",
                        named("Cell " + x + "," + z)));
                nodes.add(state("mega_hopper_" + x + "_" + z, x + 2, 1, z + 1,
                        "minecraft:hopper[enabled=true,facing=south]",
                        List.of("mega_barrel_" + x + "_" + z)));
            }
        }
        for (int x = 5; x < size - 4; x += 7) {
            nodes.add(entity("mega_item_display_" + x, x, 3, 20, "minecraft:item_display",
                    "{\"item\":{\"id\":\"minecraft:redstone\",\"count\":1}}"));
        }
        return List.copyOf(nodes);
    }

    private static String megaFloorBlock(int x, int z) {
        if (x == 0 || z == 0 || x == 27 || z == 27) {
            return "minecraft:deepslate_tiles";
        }
        if ((x + z) % 11 == 0) {
            return "minecraft:cut_copper";
        }
        if ((x - z) % 5 == 0) {
            return "minecraft:polished_andesite";
        }
        return "minecraft:smooth_stone";
    }

    private static void addSupportTower(List<BlueprintNode> nodes, int x, int z) {
        nodes.add(state("mega_tower_core_" + x + "_" + z + "_1", x, 1, z, "minecraft:copper_block"));
        nodes.add(state("mega_tower_core_" + x + "_" + z + "_2", x, 2, z, "minecraft:glass"));
        nodes.add(state("mega_tower_core_" + x + "_" + z + "_3", x, 3, z, "minecraft:glass"));
        nodes.add(state("mega_tower_lamp_" + x + "_" + z, x, 4, z, "minecraft:redstone_lamp[lit=true]"));
        nodes.add(state("mega_tower_stair_" + x + "_" + z + "_north", x, 1, z - 1,
                "minecraft:oak_stairs[facing=south,half=bottom,shape=straight,waterlogged=false]"));
        nodes.add(state("mega_tower_stair_" + x + "_" + z + "_south", x, 1, z + 1,
                "minecraft:oak_stairs[facing=north,half=bottom,shape=straight,waterlogged=false]"));
        nodes.add(state("mega_tower_stair_" + x + "_" + z + "_west", x - 1, 1, z,
                "minecraft:oak_stairs[facing=east,half=bottom,shape=straight,waterlogged=false]"));
        nodes.add(state("mega_tower_stair_" + x + "_" + z + "_east", x + 1, 1, z,
                "minecraft:oak_stairs[facing=west,half=bottom,shape=straight,waterlogged=false]"));
    }

    private static CompoundTag named(String name) {
        CompoundTag tag = new CompoundTag();
        tag.putString("CustomName", "\"" + name + "\"");
        return tag;
    }

    private static CompoundTag nbt(String json) {
        return BlueprintNbtData.toCompound(BlueprintData.fromJson(json));
    }

    private static BlueprintNode block(String id, int x, int y, int z, String blockId) {
        return node(id, x, y, z, BlueprintData.object(Map.of("block", BlueprintData.string(blockId))));
    }

    private static BlueprintNode state(String id, int x, int y, int z, String state) {
        return node(id, x, y, z, BlueprintData.object(Map.of("state", BlueprintData.string(state))));
    }

    private static BlueprintNode configuredBlock(String id, int x, int y, int z, String state, CompoundTag data) {
        return state(id, x, y, z, state, BlueprintData.object(Map.of(
                "state",
                BlueprintData.string(state),
                PlacementPlanner.configureKey,
                BlockConfigurationParser.singleBlockEntityData(data),
                PlacementPlanner.configureDelayTicksKey,
                BlueprintData.integer(1))), Set.of("block_entity", "configured"));
    }

    private static BlueprintNode state(
            String id,
            int x,
            int y,
            int z,
            String ignoredState,
            BlueprintData config,
            Set<String> tags) {
        return node(id, x, y, z, config, tags);
    }

    private static BlueprintNode state(String id, int x, int y, int z, String state, List<String> dependsOn) {
        return node(id, x, y, z, BlueprintData.object(Map.of("state", BlueprintData.string(state))), Set.of(),
                dependsOn);
    }

    private static BlueprintNode state(
            String id,
            int x,
            int y,
            int z,
            String ignoredState,
            BlueprintData config,
            Set<String> tags,
            List<String> dependsOn) {
        return node(id, x, y, z, config, tags, dependsOn);
    }

    private static BlueprintNode node(String id, int x, int y, int z, BlueprintData config) {
        return node(id, x, y, z, config, Set.of());
    }

    private static BlueprintNode node(String id, int x, int y, int z, BlueprintData config, Set<String> tags) {
        return node(id, x, y, z, config, tags, List.of());
    }

    private static BlueprintNode node(
            String id,
            int x,
            int y,
            int z,
            BlueprintData config,
            Set<String> tags,
            List<String> dependsOn) {
        return new BlueprintNode(
                id,
                ResourceKey.parse("blueprint:block"),
                new Vec3i(x, y, z),
                Transform.identity,
                config,
                tags,
                PlacementStrategy.requireEmpty,
                dependsOn);
    }

    private static BlueprintNode entity(String id, int x, int y, int z, String entityType, String entityDataJson) {
        return new BlueprintNode(
                id,
                NeoForgeEntityBlueprint.nodeTypeKey,
                new Vec3i(x, y, z),
                Transform.identity,
                BlueprintData.object(Map.of(
                        NeoForgeEntityBlueprint.entityTypeKey,
                        BlueprintData.string(entityType),
                        NeoForgeEntityBlueprint.entityDataKey,
                        BlueprintData.fromJson(entityDataJson),
                        NeoForgeEntityBlueprint.relativePositionKey,
                        BlueprintData.fromJson("[0.5,0.0,0.5]"))),
                Set.of("entity", "reserved_api"),
                PlacementStrategy.ignoreExisting,
                List.of());
    }
}
