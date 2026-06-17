package dev.vfyjxf.skyprint.neoforge.placement;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.execution.PlacementSession;
import dev.vfyjxf.skyprint.api.execution.PlacementStepStatus;
import dev.vfyjxf.skyprint.api.material.ElementAvailability;
import dev.vfyjxf.skyprint.api.material.MaterialReservation;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.api.placement.PlacementResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.PlacementIntent;
import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.placement.PlacementExecutionMode;
import dev.vfyjxf.skyprint.core.placement.PlacementPhase;
import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.placement.PlacementPlanner;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.BlueprintDevelopmentLibrary;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationAction;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationParser;
import dev.vfyjxf.skyprint.neoforge.configuration.ConfigurationResult;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;
import dev.vfyjxf.skyprint.neoforge.material.NeoForgeBlockElementResolver;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.RedstoneLampBlock;
import net.minecraft.world.level.block.state.BlockState;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

final class NeoForgeBlockPlacementAdapterTest {
    @Test
    void adapterReportsSupportedNodeType() {
        NeoForgeBlockPlacementAdapter adapter = new NeoForgeBlockPlacementAdapter(List.of(node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty)));

        assertEquals(NeoForgeBlockPlacementAdapter.nodeTypeKey, adapter.nodeType());
        assertTrue(adapter.supports(step("stone", PlacementStepType.placeNode, PlacementStrategy.requireEmpty)));
        assertFalse(adapter.supports(new PlacementStep(
                "other#place",
                PlacementStepType.placeNode,
                PlacementPhase.place,
                "other",
                ResourceKey.parse("blueprint:other"),
                new Vec3i(0, 64, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                List.of())));
        assertThrows(NullPointerException.class, () -> new NeoForgeBlockPlacementAdapter(null));
    }

    @Test
    void dryRunReportsConfigurationAndTargetProblems() {
        NeoForgeBlockPlacementAdapter missingNode = new NeoForgeBlockPlacementAdapter(List.of());
        assertEquals("missing_blueprint_node", code(missingNode.dryRun(context(
                List.of(),
                inMemoryTarget(false, Blocks.AIR.defaultBlockState(), false)),
                step("missing", PlacementStepType.placeNode, PlacementStrategy.requireEmpty))));

        assertEquals("missing_block_config", code(adapter(node(
                "empty",
                BlueprintData.emptyObject(),
                PlacementStrategy.requireEmpty)).dryRun(context(
                        List.of(node("empty", BlueprintData.emptyObject(), PlacementStrategy.requireEmpty)),
                        inMemoryTarget(false, Blocks.AIR.defaultBlockState(), false)),
                        step("empty", PlacementStepType.placeNode, PlacementStrategy.requireEmpty))));

        BlueprintNode invalidState = node(
                "invalid",
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:observer[facing=sideways]"))),
                PlacementStrategy.requireEmpty);
        assertEquals("invalid_block_state", code(adapter(invalidState).dryRun(context(
                List.of(invalidState),
                inMemoryTarget(false, Blocks.AIR.defaultBlockState(), false)),
                step("invalid", PlacementStepType.placeNode, PlacementStrategy.requireEmpty))));

        BlueprintNode unknownBlock = node(
                "unknown",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:not_a_block"))),
                PlacementStrategy.requireEmpty);
        assertEquals("unknown_block", code(adapter(unknownBlock).dryRun(context(
                List.of(unknownBlock),
                inMemoryTarget(false, Blocks.AIR.defaultBlockState(), false)),
                step("unknown", PlacementStepType.placeNode, PlacementStrategy.requireEmpty))));

        BlueprintNode stone = node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        assertEquals("unloaded_placement_position", code(adapter(stone).dryRun(context(
                List.of(stone),
                memoryTarget(false, Blocks.AIR.defaultBlockState(), false, false)),
                step("stone", PlacementStepType.placeNode, PlacementStrategy.requireEmpty))));

        assertEquals("blocked_placement_position", code(adapter(stone).dryRun(context(
                List.of(stone),
                inMemoryTarget(false, Blocks.DIAMOND_BLOCK.defaultBlockState(), false)),
                step("stone", PlacementStepType.placeNode, PlacementStrategy.requireEmpty))));
    }

    @Test
    void dryRunHonorsMaterialAndStrategyRules() {
        BlueprintNode stone = node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        NeoForgeBlockPlacementAdapter adapter = adapter(stone);

        assertEquals("missing_element", code(adapter.dryRun(context(
                List.of(stone),
                inMemoryTarget(false, Blocks.AIR.defaultBlockState(), false)),
                step("stone", PlacementStepType.placeNode, PlacementStrategy.requireEmpty))));

        assertFalse(adapter.dryRun(context(
                List.of(stone),
                inMemoryTarget(false, Blocks.AIR.defaultBlockState(), true)),
                step("stone", PlacementStepType.placeNode, PlacementStrategy.requireEmpty)).hasErrors());

        assertFalse(adapter.dryRun(context(
                List.of(stone),
                inMemoryTarget(true, Blocks.AIR.defaultBlockState(), false)),
                step("stone", PlacementStepType.placeNode, PlacementStrategy.requireEmpty)).hasErrors());

        assertFalse(adapter.dryRun(context(
                List.of(stone),
                inMemoryTarget(false, Blocks.STONE.defaultBlockState(), false)),
                step("stone", PlacementStepType.verifyNode, PlacementStrategy.requireEmpty)).hasErrors());

        assertEquals("blocked_placement_position", code(adapter.dryRun(context(
                List.of(stone),
                inMemoryTarget(false, Blocks.DIRT.defaultBlockState(), true)),
                step("stone", PlacementStepType.placeNode, PlacementStrategy.ignoreExisting))));

        assertFalse(adapter.dryRun(context(
                List.of(stone),
                inMemoryTarget(false, Blocks.DIRT.defaultBlockState(), true)),
                step("stone", PlacementStepType.placeNode, PlacementStrategy.replaceSoft)).hasErrors());
    }

    @Test
    void dryRunRequiresPlayerPlacementPermissionEvenWithMaterials() {
        BlueprintNode stone = node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        blocks.allowPlacement = false;

        ValidationReport report = adapter(stone).dryRun(
                context(List.of(stone), memoryTarget(blocks, false, false, true)),
                step("stone", PlacementStepType.placeNode, PlacementStrategy.requireEmpty));

        assertEquals("missing_player_permission", code(report));
    }

    @Test
    void constructionUsesAbstractElementSourcesWithoutAdapterItemCoupling() {
        BlueprintNode machine = node(
                "machine",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:crafter"))),
                PlacementStrategy.requireEmpty);
        ElementKey machineElement = ElementKey.block(ResourceKey.parse("minecraft:crafter"));
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        blocks.availableElements.put(machineElement, 1L);
        NeoForgePlacementTarget target = memoryTarget(blocks, false, false, false);

        PlacementResult result = adapter(machine).apply(
                context(List.of(machine), target),
                step("machine", PlacementStepType.placeNode, PlacementStrategy.requireEmpty));

        assertTrue(result.isApplied());
        assertEquals(Blocks.CRAFTER.defaultBlockState(), blocks.blockState(position()));
        assertEquals(0, blocks.elementQuantity(machineElement));
        assertEquals(machineElement, blocks.lastReserved.requirements().getFirst().element());
        assertEquals(1, blocks.commitCalls);
    }

    @Test
    void applyPlacesBlocksConsumesMaterialsSkipsConfiguredAndReportsFailures() {
        BlueprintNode stone = node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        blocks.availableElements.put(ElementKey.block(ResourceKey.parse("minecraft:stone")), 2L);
        NeoForgePlacementTarget target = memoryTarget(blocks, false, false, false);
        NeoForgeBlockPlacementAdapter adapter = adapter(stone);

        PlacementResult placed = adapter.apply(context(List.of(stone), target), step(
                "stone",
                PlacementStepType.placeNode,
                PlacementStrategy.requireEmpty));

        assertTrue(placed.isApplied());
        assertEquals("minecraft:stone", placed.metadata().get("block").asText());
        assertEquals(Blocks.STONE.defaultBlockState(), blocks.blockState(position()));
        assertEquals(1, blocks.placeCalls);
        assertEquals(1, blocks.elementQuantity(ElementKey.block(ResourceKey.parse("minecraft:stone"))));
        assertEquals(2, blocks.availabilityCalls);
        assertEquals(1, blocks.reserveCalls);
        assertEquals(1, blocks.commitCalls);

        PlacementResult skippedExisting = adapter.apply(context(List.of(stone), target), step(
                "stone",
                PlacementStepType.placeNode,
                PlacementStrategy.requireEmpty));
        assertFalse(skippedExisting.isApplied());
        assertFalse(skippedExisting.report().hasErrors());
        assertEquals(1, blocks.placeCalls);
        assertEquals(1, blocks.elementQuantity(ElementKey.block(ResourceKey.parse("minecraft:stone"))));

        PlacementResult skippedConfigure = adapter.apply(context(List.of(stone), target), step(
                "stone",
                PlacementStepType.configureNode,
                PlacementStrategy.requireEmpty));
        assertFalse(skippedConfigure.isApplied());
        assertFalse(skippedConfigure.report().hasErrors());

        MemoryBlocks rejectingBlocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        rejectingBlocks.rejectPlacements = true;
        PlacementResult rejected = adapter.apply(context(
                List.of(stone),
                memoryTarget(rejectingBlocks, false, true, true)),
                step("stone", PlacementStepType.placeNode, PlacementStrategy.requireEmpty));
        assertEquals("block_place_failed", code(rejected.report()));
    }

    @Test
    void blockConfigurationAdapterRestoresSafeBlockEntityData() {
        CompoundTag blockEntityData = new CompoundTag();
        blockEntityData.putString("CustomName", "\"Input\"");
        BlueprintNode barrel = node(
                "barrel",
                BlueprintData.object(Map.of(
                        "block",
                        BlueprintData.string("minecraft:barrel"),
                        BlockConfigurationParser.configureKey,
                        BlockConfigurationParser.singleBlockEntityData(blockEntityData))),
                PlacementStrategy.requireEmpty);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        blocks.states.put(position(), Blocks.BARREL.defaultBlockState());
        NeoForgePlacementTarget target = memoryTarget(blocks, true, false, false);

        PlacementResult result = new NeoForgeBlockConfigurationAdapter(List.of(barrel)).apply(
                context(List.of(barrel), target),
                step("barrel", PlacementStepType.configureNode, PlacementStrategy.requireEmpty));

        assertTrue(result.isApplied());
        assertEquals(Blocks.BARREL.defaultBlockState(), blocks.blockState(position()));
        assertEquals("\"Input\"", blocks.blockEntityData(position()).orElseThrow().getString("CustomName"));
    }

    @Test
    void configurationAdapterSupportsDirectApiStyleActions() {
        ResourceKey actionType = ResourceKey.parse("test:direct_api");
        BlueprintData payload = BlueprintData.object(Map.of("mode", BlueprintData.string("export")));
        BlueprintData operation = BlockConfigurationParser.operation(actionType, payload);
        BlueprintData configure = BlueprintData.object(Map.of(
                BlockConfigurationParser.operationsKey,
                BlueprintData.array(List.of(operation))));
        BlueprintNode barrel = node(
                "barrel",
                BlueprintData.object(Map.of(
                        "block",
                        BlueprintData.string("minecraft:barrel"),
                        BlockConfigurationParser.configureKey,
                        configure)),
                PlacementStrategy.requireEmpty);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.BARREL.defaultBlockState());
        RecordingConfigurationAction action = new RecordingConfigurationAction(actionType);

        PlacementResult result = new NeoForgeBlockConfigurationAdapter(List.of(barrel), List.of(action)).apply(
                context(List.of(barrel), memoryTarget(blocks, true, false, false)),
                step("barrel", PlacementStepType.configureNode, PlacementStrategy.requireEmpty));

        assertTrue(result.isApplied());
        assertEquals("barrel:export", action.applied);
    }

    @Test
    void configurationAdapterReportsMissingActionAndPermissionFailures() {
        BlueprintData missingOperation = BlockConfigurationParser.operation(
                ResourceKey.parse("test:missing"),
                BlueprintData.emptyObject());
        BlueprintData unknownConfigure = BlueprintData.object(Map.of(
                BlockConfigurationParser.operationsKey,
                BlueprintData.array(List.of(missingOperation))));
        BlueprintNode unknownAction = node(
                "barrel",
                BlueprintData.object(Map.of(
                        "block",
                        BlueprintData.string("minecraft:barrel"),
                        BlockConfigurationParser.configureKey,
                        unknownConfigure)),
                PlacementStrategy.requireEmpty);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.BARREL.defaultBlockState());

        assertEquals("missing_block_configuration_action", code(new NeoForgeBlockConfigurationAdapter(
                List.of(unknownAction)).dryRun(
                        context(List.of(unknownAction), memoryTarget(blocks, true, false, false)),
                        step("barrel", PlacementStepType.configureNode, PlacementStrategy.requireEmpty))));

        CompoundTag blockEntityData = new CompoundTag();
        blockEntityData.putString("CustomName", "\"Input\"");
        BlueprintNode nbt = node(
                "barrel",
                BlueprintData.object(Map.of(
                        "block",
                        BlueprintData.string("minecraft:barrel"),
                        BlockConfigurationParser.configureKey,
                        BlockConfigurationParser.singleBlockEntityData(blockEntityData))),
                PlacementStrategy.requireEmpty);
        blocks.allowBlockEntityData = false;
        assertEquals("missing_block_configuration_permission", code(new NeoForgeBlockConfigurationAdapter(
                List.of(nbt)).dryRun(
                        context(List.of(nbt), memoryTarget(blocks, true, false, false)),
                        step("barrel", PlacementStepType.configureNode, PlacementStrategy.requireEmpty))));
    }

    @Test
    void blockElementResolverMapsBlockAndConfigurationCapabilities() {
        BlueprintNode barrel = node(
                "barrel",
                BlueprintData.object(Map.of(
                        "state",
                        BlueprintData.string("minecraft:barrel[facing=north,open=false]"),
                        BlockConfigurationParser.configureKey,
                        BlockConfigurationParser.singleBlockEntityData(new CompoundTag()))),
                PlacementStrategy.requireEmpty);
        NeoForgeBlockElementResolver resolver = new NeoForgeBlockElementResolver(List.of(barrel));

        List<MaterialRequirement> place = resolver.resolve(
                context(List.of(barrel), inMemoryTarget(false, Blocks.AIR.defaultBlockState(), true)).request(),
                step("barrel", PlacementStepType.placeNode, PlacementStrategy.requireEmpty));
        List<MaterialRequirement> configure = resolver.resolve(
                context(List.of(barrel), inMemoryTarget(false, Blocks.AIR.defaultBlockState(), true)).request(),
                step("barrel", PlacementStepType.configureNode, PlacementStrategy.requireEmpty));

        assertEquals(ElementKey.block(ResourceKey.parse("minecraft:barrel")), place.getFirst().element());
        assertEquals("player_placement", place.getFirst().sourcePolicy());
        assertEquals(ElementKey.capability(BlockConfigurationParser.blockEntityDataType),
                configure.getFirst().element());
        assertTrue(configure.getFirst().nonConsumed());
    }

    @Test
    void sourceFluidPlacementUsesBucketMaterial() {
        BlueprintNode water = node(
                "water",
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:water[level=0]"))),
                PlacementStrategy.requireEmpty);
        NeoForgeBlockElementResolver resolver = new NeoForgeBlockElementResolver(List.of(water));
        List<MaterialRequirement> place = resolver.resolve(
                context(List.of(water), inMemoryTarget(false, Blocks.AIR.defaultBlockState(), true)).request(),
                step("water", PlacementStepType.placeNode, PlacementStrategy.requireEmpty));
        MemoryBlocks waterSource = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        waterSource.availableElements.put(ElementKey.block(ResourceKey.parse("minecraft:water")), 1L);

        assertEquals(ElementKey.block(ResourceKey.parse("minecraft:water")), place.getFirst().element());
        assertEquals("player_placement", place.getFirst().sourcePolicy());
        assertEquals("missing_element", code(adapter(water).dryRun(
                context(List.of(water), memoryTarget(true, Blocks.AIR.defaultBlockState(), false, false)),
                step("water", PlacementStepType.placeNode, PlacementStrategy.requireEmpty))));
        assertFalse(adapter(water).dryRun(
                context(List.of(water), memoryTarget(waterSource, false, false, false)),
                step("water", PlacementStepType.placeNode, PlacementStrategy.requireEmpty)).hasErrors());
    }

    @Test
    void creativePlacementCanApplyFlowingWaterWithoutSourceMaterial() {
        BlueprintNode water = node(
                "water",
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:water[level=3]"))),
                PlacementStrategy.requireEmpty);
        BlueprintDocument document = document(List.of(water));
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());

        NeoForgePlacementSummary summary = new NeoForgePlacementExecutor().execute(
                memoryTarget(blocks, true, false, false),
                new PlacementIntent(document, new Vec3i(10, 64, 10), Transform.identity, ClipboardMode.copy));

        assertTrue(summary.successful());
        assertEquals(PlacementExecutionMode.creative, blocks.lastRequestMode);
        assertEquals(Blocks.WATER.defaultBlockState().setValue(LiquidBlock.LEVEL, 3), blocks.blockState(position()));
    }

    @Test
    void dryRunAllowsPlanProvidedSupportForFloorAttachedBlocks() {
        BlueprintNode floor = node(
                "floor",
                new Vec3i(0, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:smooth_stone"))),
                PlacementStrategy.requireEmpty);
        BlueprintNode rail = node(
                "rail",
                new Vec3i(0, 1, 0),
                BlueprintData.object(Map.of("state", BlueprintData.string(
                        "minecraft:rail[shape=east_west,waterlogged=false]"))),
                PlacementStrategy.requireEmpty);
        BlueprintDocument document = document(List.of(floor, rail));
        PlacementRequest request = new PlacementRequest(
                document,
                "root",
                new Vec3i(10, 64, 10),
                Transform.identity,
                PlacementExecutionMode.creative);
        PlacementPlan plan = new PlacementPlanner().plan(request);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        blocks.survivalFailures.add(new BlockPos(10, 65, 10));
        PlacementContext<NeoForgePlacementTarget> context = new PlacementContext<>(
                memoryTarget(blocks, true, false, false),
                request,
                plan);
        PlacementStep railPlace = plan.steps().stream()
                .filter(step -> step.id().equals("rail#place"))
                .findFirst()
                .orElseThrow();

        ValidationReport report = new NeoForgeBlockPlacementAdapter(List.of(floor, rail)).dryRun(context, railPlace);

        assertFalse(report.hasErrors());
    }

    @Test
    void verifyComparesActualState() {
        BlueprintNode lamp = node(
                "lamp",
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:redstone_lamp[lit=true]"))),
                PlacementStrategy.requireEmpty);
        NeoForgeBlockPlacementAdapter adapter = adapter(lamp);

        assertFalse(adapter.verify(context(
                List.of(lamp),
                inMemoryTarget(false, Blocks.REDSTONE_LAMP.defaultBlockState().setValue(
                        RedstoneLampBlock.LIT,
                        true), false)),
                step("lamp", PlacementStepType.verifyNode, PlacementStrategy.requireEmpty)).hasErrors());

        assertEquals("block_verification_failed", code(adapter.verify(context(
                List.of(lamp),
                inMemoryTarget(false, Blocks.REDSTONE_LAMP.defaultBlockState(), false)),
                step("lamp", PlacementStepType.verifyNode, PlacementStrategy.requireEmpty))));
    }

    @Test
    void executorRunsPlacementSessionAgainstTargetAccess() {
        BlueprintNode stone = node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        BlueprintDocument document = document(List.of(stone));
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        blocks.availableElements.put(ElementKey.block(ResourceKey.parse("minecraft:stone")), 1L);

        NeoForgePlacementSummary summary = new NeoForgePlacementExecutor().execute(
                memoryTarget(blocks, false, false, false),
                new PlacementIntent(document, new Vec3i(10, 64, 10), Transform.identity, ClipboardMode.copy));

        assertTrue(summary.successful());
        assertEquals(1, summary.applied());
        assertEquals(1, summary.verified());
        assertEquals(Blocks.STONE.defaultBlockState(), blocks.blockState(new BlockPos(10, 64, 10)));
        assertEquals(0, blocks.elementQuantity(ElementKey.block(ResourceKey.parse("minecraft:stone"))));
    }

    @Test
    void placementRunHonorsConfigureRoundAndDelayBeforeVerification() {
        CompoundTag blockEntityData = new CompoundTag();
        blockEntityData.putString("CustomName", "\"Delayed\"");
        BlueprintNode barrel = node(
                "barrel",
                BlueprintData.object(Map.of(
                        "block",
                        BlueprintData.string("minecraft:barrel"),
                        BlockConfigurationParser.configureKey,
                        BlockConfigurationParser.singleBlockEntityData(blockEntityData),
                        PlacementPlanner.configureRoundKey,
                        BlueprintData.integer(1),
                        PlacementPlanner.configureDelayTicksKey,
                        BlueprintData.integer(1))),
                PlacementStrategy.requireEmpty);
        PlacementRequest request = new PlacementRequest(
                document(List.of(barrel)),
                "root",
                new Vec3i(10, 64, 10),
                Transform.identity,
                PlacementExecutionMode.batchSurvival);
        PlacementPlan plan = new PlacementPlanner().plan(request);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        blocks.availableElements.put(ElementKey.block(ResourceKey.parse("minecraft:barrel")), 1L);
        PlacementContext<NeoForgePlacementTarget> context = new PlacementContext<>(
                memoryTarget(blocks, false, false, false),
                request,
                plan);
        PlacementSession<NeoForgePlacementTarget> session = PlacementSession.start(
                context,
                List.of(new NeoForgeBlockPlacementAdapter(List.of(barrel)), new NeoForgeBlockConfigurationAdapter(
                        List.of(barrel))));
        NeoForgePlacementRun run = new NeoForgePlacementRun(session);

        assertTrue(run.tick(100));
        assertTrue(blocks.blockEntityData(position()).isEmpty());
        assertFalse(run.complete());
        assertTrue(run.tick(101));

        assertTrue(run.complete());
        assertEquals("\"Delayed\"", blocks.blockEntityData(position()).orElseThrow().getString("CustomName"));
    }

    @Test
    void placementRunRollsBackWorldAndMaterialsWhenLaterStepFails() {
        BlueprintNode first = node(
                "first",
                new Vec3i(0, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        BlueprintNode second = node(
                "second",
                new Vec3i(1, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:glass"))),
                PlacementStrategy.requireEmpty);
        PlacementRequest request = new PlacementRequest(
                document(List.of(first, second)),
                "root",
                new Vec3i(10, 64, 10),
                Transform.identity,
                PlacementExecutionMode.batchSurvival);
        PlacementPlan plan = new PlacementPlanner().plan(request);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        ElementKey stone = ElementKey.block(ResourceKey.parse("minecraft:stone"));
        ElementKey glass = ElementKey.block(ResourceKey.parse("minecraft:glass"));
        blocks.availableElements.put(stone, 1L);
        blocks.availableElements.put(glass, 1L);
        blocks.buildRejectedPositions.add(new BlockPos(11, 64, 10));
        PlacementContext<NeoForgePlacementTarget> context = new PlacementContext<>(
                memoryTarget(blocks, false, false, false),
                request,
                plan);
        PlacementSession<NeoForgePlacementTarget> session = PlacementSession.start(
                context,
                List.of(new NeoForgeBlockPlacementAdapter(List.of(first, second))));
        NeoForgePlacementRun run = new NeoForgePlacementRun(session);

        assertTrue(run.tick(0));
        NeoForgePlacementSummary summary = run.summary();

        assertFalse(summary.successful());
        assertTrue(summary.message().contains("block_place_failed"));
        assertTrue(summary.message().contains("position=11 64 10"));
        assertEquals(Blocks.AIR.defaultBlockState(), blocks.blockState(new BlockPos(10, 64, 10)));
        assertEquals(Blocks.AIR.defaultBlockState(), blocks.blockState(new BlockPos(11, 64, 10)));
        assertEquals(1L, blocks.elementQuantity(stone));
        assertEquals(1L, blocks.elementQuantity(glass));
        assertEquals(1, blocks.rollbackCalls);
    }

    @Test
    void preflightReportsPermissionsAndMaterialsBeforeConstruction() {
        BlueprintNode first = node(
                "first",
                new Vec3i(0, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        BlueprintNode second = node(
                "second",
                new Vec3i(1, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:glass"))),
                PlacementStrategy.requireEmpty);
        BlueprintDocument document = document(List.of(first, second));
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        ElementKey stone = ElementKey.block(ResourceKey.parse("minecraft:stone"));
        ElementKey glass = ElementKey.block(ResourceKey.parse("minecraft:glass"));
        blocks.availableElements.put(stone, 1L);
        blocks.availableElements.put(glass, 1L);
        blocks.rejectedPositions.add(new BlockPos(11, 64, 10));
        NeoForgePlacementTarget target = memoryTarget(blocks, false, false, false);

        NeoForgePlacementSummary summary = new NeoForgePlacementPreflight().check(
                target,
                new PlacementIntent(document, new Vec3i(10, 64, 10), Transform.identity, ClipboardMode.copy));

        assertFalse(summary.successful());
        assertTrue(summary.message().contains("failed=1"));
        assertEquals(Blocks.AIR.defaultBlockState(), blocks.blockState(new BlockPos(10, 64, 10)));
        assertEquals(Blocks.AIR.defaultBlockState(), blocks.blockState(new BlockPos(11, 64, 10)));
        assertEquals(1L, blocks.elementQuantity(stone));
        assertEquals(1L, blocks.elementQuantity(glass));
        assertEquals(0, blocks.placeCalls);
        assertEquals(0, blocks.commitCalls);
    }

    @Test
    void preflightAggregatesMaterialRequirementsBeforeConstruction() {
        BlueprintNode first = node(
                "first",
                new Vec3i(0, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        BlueprintNode second = node(
                "second",
                new Vec3i(1, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        blocks.availableElements.put(ElementKey.block(ResourceKey.parse("minecraft:stone")), 1L);

        NeoForgePlacementSummary summary = new NeoForgePlacementPreflight().check(
                memoryTarget(blocks, false, false, false),
                new PlacementIntent(document(List.of(first, second)), new Vec3i(10, 64, 10), Transform.identity,
                        ClipboardMode.copy));

        assertFalse(summary.successful());
        assertTrue(summary.message().contains("Preflight requires 2"));
        assertEquals(Blocks.AIR.defaultBlockState(), blocks.blockState(new BlockPos(10, 64, 10)));
        assertEquals(0, blocks.placeCalls);
        assertEquals(0, blocks.commitCalls);
    }

    @Test
    void preflightAcceptsEntityPlacementStepsWithoutMaterialRequirements() {
        BlueprintNode itemDisplay = new BlueprintNode(
                "mega_item_display_5",
                NeoForgeEntityBlueprint.nodeTypeKey,
                new Vec3i(0, 1, 0),
                Transform.identity,
                BlueprintData.object(Map.of(
                        NeoForgeEntityBlueprint.entityTypeKey,
                        BlueprintData.string("minecraft:item_display"))),
                null,
                PlacementStrategy.adapterDefined,
                List.of());
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());

        NeoForgePlacementSummary summary = new NeoForgePlacementPreflight().check(
                memoryTarget(blocks, false, true, false),
                new PlacementIntent(document(List.of(itemDisplay)), new Vec3i(10, 64, 10), Transform.identity,
                        ClipboardMode.copy));

        assertTrue(summary.successful());
        assertFalse(summary.message().contains("missing_material_resolver"));
    }

    @Test
    void placementMessagesKeepFullErrorsForChatAndShortStatusForActionBar() {
        String longError = "No material resolver for placement step mega_item_display_5#place "
                + "at position 10 64 10 with a very long diagnostic payload that should not be hidden";
        NeoForgePlacementSummary summary = new NeoForgePlacementSummary(0, 0, 0, 1, 2, longError);

        String full = NeoForgePlacementMessages.fullMessage(summary, "Blueprint built: ", "Blueprint blocked: ");
        String shortStatus = NeoForgePlacementMessages.shortMessage(
                summary,
                "Blueprint built: ",
                "Blueprint blocked: ");

        assertEquals("Blueprint blocked: " + longError, full);
        assertEquals("Blueprint blocked: 1 failed, 2 blocked. See chat.", shortStatus);
        assertFalse(shortStatus.contains("mega_item_display_5#place"));
    }

    @Test
    void preflightDoesNotRequireFinalVerifyStateBeforeConstructionStarts() {
        BlueprintNode stone = node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());
        blocks.availableElements.put(ElementKey.block(ResourceKey.parse("minecraft:stone")), 1L);

        NeoForgePlacementSummary summary = new NeoForgePlacementPreflight().check(
                memoryTarget(blocks, false, false, false),
                new PlacementIntent(document(List.of(stone)), new Vec3i(10, 64, 10), Transform.identity,
                        ClipboardMode.copy));

        assertTrue(summary.successful());
        assertEquals(Blocks.AIR.defaultBlockState(), blocks.blockState(new BlockPos(10, 64, 10)));
        assertEquals(0, blocks.placeCalls);
        assertEquals(0, blocks.commitCalls);
    }

    @Test
    void creativePreflightTreatsPerStepInfiniteAvailabilityAsAggregateSufficient() {
        BlueprintNode first = node(
                "first",
                new Vec3i(0, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        BlueprintNode second = node(
                "second",
                new Vec3i(1, 0, 0),
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.STONE.defaultBlockState());
        blocks.states.put(new BlockPos(11, 64, 10), Blocks.STONE.defaultBlockState());
        blocks.reportInfiniteElementsPerStep = true;

        NeoForgePlacementSummary summary = new NeoForgePlacementPreflight().check(
                memoryTarget(blocks, true, false, false),
                new PlacementIntent(document(List.of(first, second)), new Vec3i(10, 64, 10), Transform.identity,
                        ClipboardMode.copy));

        assertTrue(summary.successful());
        assertEquals(0, blocks.placeCalls);
        assertEquals(0, blocks.commitCalls);
    }

    @Test
    void executorSkipsReservedEntityNodesWithoutFailingBlockPlacement() {
        BlueprintDocument document = BlueprintDevelopmentLibrary.find(
                ResourceKey.parse("blueprint:dev_multilayer_fluid_entity_cell")).orElseThrow();
        MemoryBlocks blocks = new MemoryBlocks(true, Blocks.AIR.defaultBlockState());

        NeoForgePlacementSummary summary = new NeoForgePlacementExecutor().execute(
                memoryTarget(blocks, true, false, false),
                new PlacementIntent(document, new Vec3i(10, 64, 10), Transform.identity, ClipboardMode.copy));

        assertTrue(summary.successful());
        assertTrue(summary.applied() > 0);
        assertTrue(summary.skipped() > 0);
    }

    @Test
    void placementSessionBlocksVerificationWhenPlacementFails() {
        BlueprintNode stone = node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone"))),
                PlacementStrategy.requireEmpty);
        PlacementRequest request = new PlacementRequest(
                document(List.of(stone)),
                "root",
                new Vec3i(10, 64, 10),
                Transform.identity,
                PlacementExecutionMode.batchSurvival);
        PlacementPlan plan = new PlacementPlanner().plan(request);
        PlacementContext<NeoForgePlacementTarget> context = new PlacementContext<>(
                memoryTarget(true, Blocks.DIAMOND_BLOCK.defaultBlockState(), false, true),
                request,
                plan);

        PlacementSession<NeoForgePlacementTarget> session = PlacementSession.start(
                context,
                List.of(new NeoForgeBlockPlacementAdapter(List.of(stone)), new NeoForgeBlockConfigurationAdapter(
                        List.of(stone))));
        while (session.advance().isPresent()) {
            // Exhaust the session to expose blocked dependents.
        }

        assertTrue(session.snapshot().steps().stream()
                .anyMatch(execution -> execution.status() == PlacementStepStatus.failed));
        assertTrue(session.snapshot().steps().stream()
                .anyMatch(execution -> execution.status() == PlacementStepStatus.blocked));
    }

    private static NeoForgeBlockPlacementAdapter adapter(BlueprintNode node) {
        return new NeoForgeBlockPlacementAdapter(List.of(node));
    }

    private static PlacementContext<NeoForgePlacementTarget> context(
            List<BlueprintNode> nodes,
            NeoForgePlacementTarget target) {
        PlacementRequest request = new PlacementRequest(
                document(nodes),
                "root",
                new Vec3i(10, 64, 10),
                Transform.identity,
                PlacementExecutionMode.batchSurvival);
        PlacementPlan plan = new PlacementPlanner().plan(request);
        return new PlacementContext<>(target, request, plan);
    }

    private static BlueprintDocument document(List<BlueprintNode> nodes) {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", nodes, List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1"));
    }

    private static BlueprintNode node(String id, BlueprintData config, PlacementStrategy strategy) {
        return node(id, new Vec3i(0, 0, 0), config, strategy);
    }

    private static BlueprintNode node(
            String id,
            Vec3i position,
            BlueprintData config,
            PlacementStrategy strategy) {
        return new BlueprintNode(
                id,
                NeoForgeBlockPlacementAdapter.nodeTypeKey,
                position,
                Transform.identity,
                config,
                null,
                strategy,
                List.of());
    }

    private static PlacementStep step(String nodeId, PlacementStepType type, PlacementStrategy strategy) {
        PlacementPhase phase = switch (type) {
            case configureNode -> PlacementPhase.configure;
            case verifyNode -> PlacementPhase.verify;
            case placeNode -> PlacementPhase.place;
        };
        return new PlacementStep(
                nodeId + "#" + phase.name().toLowerCase(),
                type,
                phase,
                nodeId,
                NeoForgeBlockPlacementAdapter.nodeTypeKey,
                new Vec3i(10, 64, 10),
                Transform.identity,
                strategy,
                List.of());
    }

    private static BlockPos position() {
        return new BlockPos(10, 64, 10);
    }

    private static NeoForgePlacementTarget inMemoryTarget(
            boolean infiniteMaterials,
            BlockState existing,
            boolean hasMaterial) {
        return memoryTarget(true, existing, infiniteMaterials, hasMaterial);
    }

    private static NeoForgePlacementTarget memoryTarget(
            boolean loaded,
            BlockState existing,
            boolean infiniteElements,
            boolean hasStoneElement) {
        return memoryTarget(new MemoryBlocks(loaded, existing), infiniteElements, true, hasStoneElement);
    }

    private static NeoForgePlacementTarget memoryTarget(
            MemoryBlocks memory,
            boolean infiniteElements,
            boolean seedStoneElement,
            boolean hasStoneElement) {
        memory.infiniteElements = infiniteElements;
        if (seedStoneElement) {
            memory.availableElements.put(ElementKey.block(ResourceKey.parse("minecraft:stone")),
                    hasStoneElement ? 1L : 0L);
        }
        return new NeoForgePlacementTarget(memory, memory, memory);
    }

    private static String code(ValidationReport report) {
        return report.diagnostics().getFirst().code();
    }

    private static final class MemoryBlocks
            implements
                NeoForgeSceneAccess,
                NeoForgeElementSourceAccess,
                NeoForgeConstructionExecutor {
        private final boolean loaded;
        private final Map<BlockPos, BlockState> states = new HashMap<>();
        private final Map<BlockPos, CompoundTag> blockEntityData = new HashMap<>();
        private final Map<ElementKey, Long> availableElements = new HashMap<>();
        private final Set<BlockPos> rejectedPositions = new HashSet<>();
        private final Set<BlockPos> buildRejectedPositions = new HashSet<>();
        private final Set<BlockPos> survivalFailures = new HashSet<>();
        private int placeCalls;
        private int availabilityCalls;
        private int reserveCalls;
        private int commitCalls;
        private int releaseCalls;
        private int rollbackCalls;
        private boolean rejectPlacements;
        private boolean allowPlacement = true;
        private boolean allowBlockEntityData = true;
        private boolean infiniteElements;
        private boolean reportInfiniteElementsPerStep;
        private MaterialReservation lastReserved;
        private PlacementExecutionMode lastRequestMode;

        private MemoryBlocks(boolean loaded, BlockState initial) {
            this.loaded = loaded;
            states.put(position(), initial);
        }

        @Override
        public boolean isLoaded(BlockPos position) {
            return loaded;
        }

        @Override
        public BlockState blockState(BlockPos position) {
            return states.getOrDefault(position, Blocks.AIR.defaultBlockState());
        }

        @Override
        public float destroySpeed(BlockPos position, BlockState state) {
            return state.getBlock() == Blocks.BEDROCK ? -1.0F : 1.0F;
        }

        @Override
        public boolean canSurvive(BlockState state, BlockPos position) {
            return !survivalFailures.contains(position);
        }

        @Override
        public HolderLookup<Block> blockLookup() {
            return BuiltInRegistries.BLOCK.asLookup();
        }

        @Override
        public RegistryAccess registryAccess() {
            return RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        }

        @Override
        public Optional<CompoundTag> blockEntityData(BlockPos position) {
            CompoundTag data = blockEntityData.get(position);
            return data == null ? Optional.empty() : Optional.of(data.copy());
        }

        @Override
        public boolean restore(NeoForgeBlockSnapshot snapshot) {
            states.put(snapshot.position(), snapshot.state());
            Optional<CompoundTag> data = snapshot.blockEntityData();
            if (data.isPresent()) {
                blockEntityData.put(snapshot.position(), data.get());
            } else {
                blockEntityData.remove(snapshot.position());
            }
            return true;
        }

        @Override
        public boolean hasInfiniteElements() {
            return infiniteElements;
        }

        @Override
        public NeoForgeElementSourceSnapshot snapshot() {
            return new MemoryElementSourceSnapshot(availableElements);
        }

        @Override
        public boolean restore(NeoForgeElementSourceSnapshot snapshot) {
            if (!(snapshot instanceof MemoryElementSourceSnapshot memorySnapshot)) {
                return false;
            }
            availableElements.clear();
            availableElements.putAll(memorySnapshot.elements());
            rollbackCalls++;
            return true;
        }

        @Override
        public ElementAvailability availability(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request) {
            availabilityCalls++;
            return availability(request.requirements(), request.stepId());
        }

        @Override
        public ElementAvailability availability(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request) {
            availabilityCalls++;
            return availability(request.requirements(), request.stepId());
        }

        @Override
        public MaterialReservation reserve(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request) {
            reserveCalls++;
            ElementAvailability availability = availability(request.requirements(), request.stepId());
            lastReserved = availability.sufficient()
                    ? MaterialReservation.reserved(request.requirements(), Map.of("reserved", BlueprintData.bool(
                            true)))
                    : MaterialReservation.rejected(request.requirements(), availability.diagnostics());
            return lastReserved;
        }

        @Override
        public MaterialReservation reserve(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request) {
            reserveCalls++;
            ElementAvailability availability = availability(request.requirements(), request.stepId());
            lastReserved = availability.sufficient()
                    ? MaterialReservation.reserved(request.requirements(), Map.of("reserved", BlueprintData.bool(
                            true)))
                    : MaterialReservation.rejected(request.requirements(), availability.diagnostics());
            return lastReserved;
        }

        @Override
        public void commit(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request,
                MaterialReservation reservation) {
            commitCalls++;
            if (infiniteElements) {
                return;
            }
            reservation.requirements().stream()
                    .filter(requirement -> !requirement.nonConsumed())
                    .forEach(requirement -> availableElements.compute(
                            requirement.element(),
                            (element, quantity) -> Math.max(0L, (quantity == null ? 0L : quantity)
                                    - requirement.quantity())));
        }

        @Override
        public void commit(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request,
                MaterialReservation reservation) {
            commitCalls++;
        }

        @Override
        public void release(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request,
                MaterialReservation reservation) {
            releaseCalls++;
        }

        @Override
        public void release(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request,
                MaterialReservation reservation) {
            releaseCalls++;
        }

        @Override
        public ValidationReport validateConstruction(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request) {
            lastRequestMode = context.request().mode();
            ValidationReport report = ValidationReport.empty();
            if (!(request instanceof NeoForgeBlockConstructionRequest block)) {
                report.add(error(
                        "unsupported_construction_request",
                        "Unsupported construction request " + request.operationType(),
                        "step:" + request.stepId()));
                return report;
            }
            if (!isLoaded(block.position())) {
                report.add(error(
                        "unloaded_placement_position",
                        "Placement target is not loaded: " + block.position().getX() + " " + block.position().getY()
                                + " " + block.position().getZ(),
                        "step:" + block.stepId()));
                return report;
            }
            if (!allowPlacement) {
                report.add(error(
                        "missing_player_permission",
                        "Player is not allowed to place " + block.state() + " at " + block.position(),
                        "step:" + block.stepId()));
            }
            if (rejectedPositions.contains(block.position())) {
                report.add(error(
                        "block_place_failed",
                        "Rejected block placement at " + block.position().getX() + " "
                                + block.position().getY() + " " + block.position().getZ(),
                        "step:" + block.stepId()));
            }
            availability(context, request).diagnostics().diagnostics().forEach(report::add);
            return report;
        }

        @Override
        public NeoForgeConstructionResult build(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request) {
            if (!(request instanceof NeoForgeBlockConstructionRequest block)) {
                return NeoForgeConstructionResult.rejected(
                        "unsupported_construction_request",
                        "Unsupported construction request " + request.operationType());
            }
            ValidationReport report = validateConstruction(context, block);
            if (report.hasErrors()) {
                Diagnostic diagnostic = report.diagnostics().getFirst();
                return NeoForgeConstructionResult.rejected(diagnostic.code(), diagnostic.message());
            }
            MaterialReservation reservation = reserve(context, block);
            if (!reservation.reserved()) {
                Diagnostic diagnostic = reservation.diagnostics().diagnostics().getFirst();
                return NeoForgeConstructionResult.rejected(diagnostic.code(), diagnostic.message());
            }
            NeoForgeConstructionResult result = placeBlock(block.position(), block.state());
            if (result.successful()) {
                commit(context, block, reservation);
            } else {
                release(context, block, reservation);
            }
            return result;
        }

        @Override
        public ValidationReport validateConfiguration(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request) {
            ValidationReport report = ValidationReport.empty();
            if (!allowBlockEntityData) {
                report.add(error(
                        "missing_block_configuration_permission",
                        "Player is not allowed to configure " + request.configurationType(),
                        "step:" + request.stepId()));
            }
            availability(context, request).diagnostics().diagnostics().forEach(report::add);
            return report;
        }

        @Override
        public NeoForgeConstructionResult configure(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request) {
            ValidationReport report = validateConfiguration(context, request);
            if (report.hasErrors()) {
                Diagnostic diagnostic = report.diagnostics().getFirst();
                return NeoForgeConstructionResult.rejected(diagnostic.code(), diagnostic.message());
            }
            MaterialReservation reservation = reserve(context, request);
            if (!reservation.reserved()) {
                Diagnostic diagnostic = reservation.diagnostics().diagnostics().getFirst();
                return NeoForgeConstructionResult.rejected(diagnostic.code(), diagnostic.message());
            }
            NeoForgeConstructionResult result = configureBlock(request);
            if (result.successful()) {
                commit(context, request, reservation);
            } else {
                release(context, request, reservation);
            }
            return result;
        }

        private NeoForgeConstructionResult placeBlock(
                BlockPos position,
                BlockState state) {
            placeCalls++;
            if (rejectPlacements || rejectedPositions.contains(position) || buildRejectedPositions.contains(position)) {
                return NeoForgeConstructionResult.rejected(
                        "block_place_failed",
                        "Minecraft rejected block placement at " + position.getX() + " " + position.getY() + " "
                                + position.getZ());
            }
            states.put(position, state);
            return NeoForgeConstructionResult.built(Map.of("memory", BlueprintData.string("placed")));
        }

        private NeoForgeConstructionResult configureBlock(NeoForgeConfigurationRequest request) {
            if (!request.configurationType().equals(BlockConfigurationParser.blockEntityDataType)
                    || !(request.payload() instanceof CompoundTag data)
                    || !(request.target() instanceof BlockState state)) {
                return NeoForgeConstructionResult.rejected(
                        "block_configuration_failed",
                        "Unsupported memory configuration " + request.configurationType());
            }
            if (!state.hasBlockEntity()) {
                return NeoForgeConstructionResult.rejected(
                        "block_configuration_failed",
                        "No block entity exists at " + request.position());
            }
            blockEntityData.put(request.position(), data.copy());
            return NeoForgeConstructionResult.built(Map.of("memory", BlueprintData.string("configured")));
        }

        private ElementAvailability availability(List<MaterialRequirement> requirements, String stepId) {
            MaterialReport report = MaterialReport.of(requirements);
            ValidationReport diagnostics = ValidationReport.empty();
            Map<ElementKey, Long> available = new HashMap<>();
            for (MaterialRequirement requirement : requirements) {
                long quantity = elementQuantity(requirement.element(), requirement.quantity());
                available.put(requirement.element(), quantity);
                if (quantity < requirement.quantity()) {
                    diagnostics.add(error(
                            "missing_element",
                            "Missing " + requirement.quantity() + " of " + requirement.element(),
                            "step:" + stepId));
                }
            }
            return new ElementAvailability(report, available, diagnostics);
        }

        private long elementQuantity(ElementKey element) {
            return elementQuantity(element, 1L);
        }

        private long elementQuantity(ElementKey element, long requested) {
            if (reportInfiniteElementsPerStep && infiniteElements) {
                return requested;
            }
            if (element.equals(ElementKey.capability(BlockConfigurationParser.blockEntityDataType))) {
                return allowBlockEntityData ? 1L : 0L;
            }
            return infiniteElements ? Long.MAX_VALUE / 4 : availableElements.getOrDefault(element, 0L);
        }
    }

    private record MemoryElementSourceSnapshot(Map<ElementKey, Long> elements)
            implements
                NeoForgeElementSourceSnapshot {
        private MemoryElementSourceSnapshot(Map<ElementKey, Long> elements) {
            this.elements = Map.copyOf(elements);
        }
    }

    private static final class RecordingConfigurationAction implements BlockConfigurationAction {
        private final ResourceKey type;
        private String applied;

        private RecordingConfigurationAction(ResourceKey type) {
            this.type = type;
        }

        @Override
        public ResourceKey type() {
            return type;
        }

        @Override
        public boolean supports(BlueprintNode node, BlueprintData payload) {
            return payload.has("mode");
        }

        @Override
        public ValidationReport validate(
                PlacementContext<NeoForgePlacementTarget> context,
                PlacementStep step,
                BlueprintNode node,
                BlockPos position,
                BlockState state,
                BlueprintData payload) {
            return ValidationReport.empty();
        }

        @Override
        public ConfigurationResult apply(
                PlacementContext<NeoForgePlacementTarget> context,
                PlacementStep step,
                BlueprintNode node,
                BlockPos position,
                BlockState state,
                BlueprintData payload) {
            applied = node.id() + ":" + payload.required("mode").asText();
            return ConfigurationResult.applied(type.toString());
        }
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
