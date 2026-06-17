package dev.vfyjxf.skyprint.neoforge;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.execution.PlacementSessionSnapshot;
import dev.vfyjxf.skyprint.api.execution.PlacementStepExecution;
import dev.vfyjxf.skyprint.api.placement.PlacementResult;
import dev.vfyjxf.skyprint.api.preview.PreviewContext;
import dev.vfyjxf.skyprint.api.preview.PreviewElement;
import dev.vfyjxf.skyprint.api.preview.PreviewResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.placement.PlacementExecutionMode;
import dev.vfyjxf.skyprint.core.placement.PlacementPhase;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.client.ClientPreviewTarget;
import dev.vfyjxf.skyprint.neoforge.client.NeoForgeBlockPreviewAdapter;
import dev.vfyjxf.skyprint.neoforge.client.NeoForgeEntityPreviewAdapter;
import dev.vfyjxf.skyprint.neoforge.client.NeoForgePreviewRenderTypes;
import dev.vfyjxf.skyprint.neoforge.data.BlueprintNbtData;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeBlockPlacementAdapter;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeEntityPlacementAdapter;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementSummary;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementTarget;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeSceneAccess;

import net.minecraft.nbt.CompoundTag;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

final class NeoForgePreviewAndPlacementTest {
    @Test
    void blockPreviewAdapterProducesBlockStateElementsAndHonorsColorOption() {
        PreviewContext<ClientPreviewTarget> context = context(node(
                "lamp",
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:redstone_lamp[lit=true]")))),
                Map.of("ghost_color_argb", BlueprintData.integer(0x44ABCDEF)));

        PreviewResult result = new NeoForgeBlockPreviewAdapter().preview(context);

        assertTrue(result.visible());
        assertTrue(result.report().diagnostics().isEmpty());
        PreviewElement element = result.elements().getFirst();
        assertEquals(NeoForgePreviewRenderTypes.blockState, element.renderType());
        assertEquals(0x44ABCDEF, element.colorArgb());
        assertEquals("minecraft:redstone_lamp", element.metadata().get("block").asText());
        assertEquals("minecraft:redstone_lamp[lit=true]", element.metadata().get("state").asText());
    }

    @Test
    void blockPreviewAdapterSupportsOnlyBlockStepsWithSourceNodes() {
        NeoForgeBlockPreviewAdapter adapter = new NeoForgeBlockPreviewAdapter();
        PreviewContext<ClientPreviewTarget> withNode = context(node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone")))), Map.of());
        PreviewContext<ClientPreviewTarget> withoutNode = new PreviewContext<>(
                ClientPreviewTarget.empty(),
                withNode.request(),
                withNode.step(),
                null,
                Map.of());
        PreviewContext<ClientPreviewTarget> wrongType = new PreviewContext<>(
                ClientPreviewTarget.empty(),
                withNode.request(),
                new PlacementStep(
                        "stone#place",
                        PlacementStepType.placeNode,
                        PlacementPhase.place,
                        "stone",
                        ResourceKey.parse("blueprint:other"),
                        new Vec3i(0, 64, 0),
                        Transform.identity,
                        PlacementStrategy.requireEmpty,
                        List.of()),
                withNode.node(),
                Map.of());

        assertEquals(NeoForgeBlockPlacementAdapter.nodeTypeKey, adapter.nodeType());
        assertTrue(adapter.supports(withNode));
        assertFalse(adapter.supports(withoutNode));
        assertFalse(adapter.supports(wrongType));
    }

    @Test
    void blockPreviewAdapterHandlesBlockConfigAndInvalidColorOption() {
        PreviewResult result = new NeoForgeBlockPreviewAdapter().preview(context(node(
                "stone",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone")))),
                Map.of("ghost_color_argb", BlueprintData.string("not-an-int"))));

        PreviewElement element = result.elements().getFirst();
        assertEquals(NeoForgePreviewRenderTypes.blockState, element.renderType());
        assertEquals(0x99FFFFFF, element.colorArgb());
        assertEquals("minecraft:stone", element.metadata().get("block").asText());
        assertEquals("neoforge:block", result.metadata().get("adapter").asText());
    }

    @Test
    void blockPreviewAdapterAddsFluidVolumeElementsForFluidStates() {
        PreviewResult water = new NeoForgeBlockPreviewAdapter().preview(context(node(
                "water",
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:water[level=0]")))), Map.of()));
        PreviewResult flowing = new NeoForgeBlockPreviewAdapter().preview(context(node(
                "flowing",
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:water[level=3]")))), Map.of()));
        PreviewResult waterlogged = new NeoForgeBlockPreviewAdapter().preview(context(node(
                "waterlogged",
                BlueprintData.object(Map.of(
                        "state",
                        BlueprintData.string("minecraft:oak_slab[type=bottom,waterlogged=true]")))),
                Map.of()));

        PreviewElement waterFluid = water.elements().stream()
                .filter(element -> element.renderType().equals(NeoForgePreviewRenderTypes.fluidVolume))
                .findFirst()
                .orElseThrow();
        PreviewElement waterloggedFluid = waterlogged.elements().stream()
                .filter(element -> element.renderType().equals(NeoForgePreviewRenderTypes.fluidVolume))
                .findFirst()
                .orElseThrow();
        PreviewElement flowingFluid = flowing.elements().stream()
                .filter(element -> element.renderType().equals(NeoForgePreviewRenderTypes.fluidVolume))
                .findFirst()
                .orElseThrow();
        assertEquals("minecraft:water", waterFluid.metadata().get("fluid").asText());
        assertEquals(true, waterFluid.metadata().get("source").asBoolean());
        assertEquals(false, flowingFluid.metadata().get("source").asBoolean());
        assertEquals("minecraft:water[level=3]", flowingFluid.metadata().get("state").asText());
        assertEquals("minecraft:water", waterloggedFluid.metadata().get("fluid").asText());
        assertEquals("minecraft:oak_slab[type=bottom,waterlogged=true]",
                waterloggedFluid.metadata().get("state").asText());
        assertEquals(2, waterlogged.elements().size());
    }

    @Test
    void blockPreviewAdapterFallsBackForMissingOrInvalidConfig() {
        NeoForgeBlockPreviewAdapter adapter = new NeoForgeBlockPreviewAdapter();

        PreviewResult missing = adapter.preview(context(node("empty", BlueprintData.emptyObject()), Map.of()));
        PreviewResult invalid = adapter.preview(context(node(
                "bad",
                BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:missing_block")))), Map.of()));

        assertEquals(NeoForgePreviewRenderTypes.fallbackBox, missing.elements().getFirst().renderType());
        assertEquals("missing_or_invalid_block_state", missing.elements().getFirst().metadata().get("reason").asText());
        assertEquals("missing_preview_block_config", missing.report().diagnostics().getFirst().code());
        assertEquals(NeoForgePreviewRenderTypes.fallbackBox, invalid.elements().getFirst().renderType());
        assertEquals("unknown_preview_block", invalid.report().diagnostics().getFirst().code());
    }

    @Test
    void blockPreviewAdapterFallsBackForMissingNodeAndInvalidState() {
        NeoForgeBlockPreviewAdapter adapter = new NeoForgeBlockPreviewAdapter();
        PreviewContext<ClientPreviewTarget> base = context(node(
                "bad_state",
                BlueprintData.object(Map.of("state", BlueprintData.string("minecraft:observer[facing=sideways]")))),
                Map.of());

        PreviewResult missingNode = adapter.preview(new PreviewContext<>(
                ClientPreviewTarget.empty(),
                base.request(),
                base.step(),
                null,
                Map.of()));
        PreviewResult invalidState = adapter.preview(base);

        assertEquals(NeoForgePreviewRenderTypes.fallbackBox, missingNode.elements().getFirst().renderType());
        assertEquals("missing_preview_node", missingNode.report().diagnostics().getFirst().code());
        assertEquals(NeoForgePreviewRenderTypes.fallbackBox, invalidState.elements().getFirst().renderType());
        assertEquals("invalid_preview_block_state", invalidState.report().diagnostics().getFirst().code());
    }

    @Test
    void entityPreviewAdapterProducesReservedCandidateBoxes() {
        BlueprintNode entity = new BlueprintNode(
                "display",
                NeoForgeEntityBlueprint.nodeTypeKey,
                new Vec3i(0, 0, 0),
                Transform.identity,
                BlueprintData.object(Map.of(
                        NeoForgeEntityBlueprint.entityTypeKey,
                        BlueprintData.string("minecraft:item_display"))),
                null,
                PlacementStrategy.ignoreExisting,
                List.of());
        PlacementStep step = new PlacementStep(
                "display#place",
                PlacementStepType.placeNode,
                PlacementPhase.place,
                "display",
                NeoForgeEntityBlueprint.nodeTypeKey,
                new Vec3i(0, 64, 0),
                Transform.identity,
                PlacementStrategy.ignoreExisting,
                List.of());
        PreviewContext<ClientPreviewTarget> context = new PreviewContext<>(
                ClientPreviewTarget.empty(),
                new PlacementRequest(
                        document(entity),
                        "root",
                        new Vec3i(0, 64, 0),
                        Transform.identity,
                        PlacementExecutionMode.preview),
                step,
                entity,
                Map.of());

        PreviewResult result = new NeoForgeEntityPreviewAdapter().preview(context);

        assertTrue(result.visible());
        PreviewElement element = result.elements().getFirst();
        assertEquals(NeoForgePreviewRenderTypes.fallbackBox, element.renderType());
        assertEquals("minecraft:item_display", element.metadata().get(NeoForgeEntityBlueprint.entityTypeKey).asText());
        assertEquals("entity_preview_placeholder", element.metadata().get("reason").asText());
    }

    @Test
    void entityPlacementAdapterReservesApiAndSkipsSafely() {
        NeoForgeEntityPlacementAdapter adapter = new NeoForgeEntityPlacementAdapter();
        PlacementStep step = new PlacementStep(
                "display#place",
                PlacementStepType.placeNode,
                PlacementPhase.place,
                "display",
                NeoForgeEntityBlueprint.nodeTypeKey,
                new Vec3i(0, 64, 0),
                Transform.identity,
                PlacementStrategy.ignoreExisting,
                List.of());

        PlacementResult result = adapter.apply(null, step);

        assertFalse(result.isApplied());
        assertFalse(result.report().hasErrors());
        assertEquals("skipped_reserved_api", result.metadata().get("entityPlacement").asText());
    }

    @Test
    void clientPreviewTargetDefaultsEmptyAndRejectsNullLevelFactory() {
        assertTrue(ClientPreviewTarget.empty().level().isEmpty());
        assertTrue(new ClientPreviewTarget(null).level().isEmpty());
        assertThrows(NullPointerException.class, () -> ClientPreviewTarget.forLevel(null));
    }

    @Test
    void nbtBlueprintDataRoundTripsCompoundPayloads() {
        CompoundTag tag = new CompoundTag();
        tag.putString("CustomName", "\"Buffer\"");
        tag.putInt("TransferCooldown", 8);

        CompoundTag restored = BlueprintNbtData.toCompound(BlueprintNbtData.fromCompound(tag));

        assertEquals("\"Buffer\"", restored.getString("CustomName"));
        assertEquals(8, restored.getInt("TransferCooldown"));
    }

    @Test
    void placementTargetRejectsNullLevelAndPlayer() {
        assertThrows(NullPointerException.class, () -> new NeoForgePlacementTarget(null, null));
        assertThrows(
                NullPointerException.class,
                () -> new NeoForgePlacementTarget((NeoForgeSceneAccess) null, null, null));
    }

    @Test
    void placementSummaryCountsTerminalStatesAndReportsFirstError() {
        ValidationReport report = ValidationReport.empty();
        report.add(new Diagnostic(DiagnosticSeverity.error, "failed", "Cannot place block", "step:bad"));
        PlacementSessionSnapshot snapshot = new PlacementSessionSnapshot(
                List.of(
                        PlacementStepExecution.applied(step("a"), PlacementResult.applied()),
                        PlacementStepExecution.skipped(step("b"), PlacementResult.skipped(ValidationReport.empty())),
                        PlacementStepExecution.verified(step("c"), ValidationReport.empty()),
                        PlacementStepExecution.failed(step("d"), report),
                        PlacementStepExecution.blocked(step("e"), ValidationReport.empty())),
                report);

        NeoForgePlacementSummary summary = NeoForgePlacementSummary.from(snapshot);

        assertEquals(1, summary.applied());
        assertEquals(1, summary.skipped());
        assertEquals(1, summary.verified());
        assertEquals(1, summary.failed());
        assertEquals(1, summary.blocked());
        assertTrue(summary.message().contains("[failed] Cannot place block"));
        assertTrue(summary.message().contains("@ step:bad"));
        assertTrue(summary.message().contains("failed=1"));
        assertTrue(summary.message().contains("blocked=1"));
        assertTrue(!summary.successful());
    }

    private static PreviewContext<ClientPreviewTarget> context(BlueprintNode node, Map<String, BlueprintData> options) {
        PlacementRequest request = new PlacementRequest(
                document(node),
                "root",
                new Vec3i(0, 64, 0),
                Transform.identity,
                PlacementExecutionMode.preview);
        return new PreviewContext<>(
                ClientPreviewTarget.empty(),
                request,
                step(node.id()),
                node,
                options);
    }

    private static BlueprintDocument document(BlueprintNode node) {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(node), List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1"));
    }

    private static BlueprintNode node(String id, BlueprintData config) {
        return new BlueprintNode(
                id,
                NeoForgeBlockPlacementAdapter.nodeTypeKey,
                new Vec3i(0, 0, 0),
                Transform.identity,
                config,
                null,
                PlacementStrategy.requireEmpty,
                List.of());
    }

    private static PlacementStep step(String id) {
        return new PlacementStep(
                id + "#place",
                PlacementStepType.placeNode,
                PlacementPhase.place,
                id,
                NeoForgeBlockPlacementAdapter.nodeTypeKey,
                new Vec3i(0, 64, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                List.of());
    }
}
