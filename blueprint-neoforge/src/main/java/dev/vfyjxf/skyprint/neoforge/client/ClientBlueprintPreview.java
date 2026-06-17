package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.api.adapter.PreviewAdapter;
import dev.vfyjxf.skyprint.api.preview.PreviewContext;
import dev.vfyjxf.skyprint.api.preview.PreviewElement;
import dev.vfyjxf.skyprint.api.preview.PreviewResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.graph.GraphResolver;
import dev.vfyjxf.skyprint.core.interaction.PastePreview;
import dev.vfyjxf.skyprint.core.interaction.PreviewLayerMode;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.placement.PlacementExecutionMode;
import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.placement.PlacementPlanner;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

public record ClientBlueprintPreview(
        PastePreview preview,
        PlacementPlan plan,
        PreviewBlockageChecker blockageChecker,
        ClientPreviewTarget target,
        List<PreviewAdapter<ClientPreviewTarget>> previewAdapters,
        Map<String, BlueprintData> previewOptions,
        Map<String, BlueprintNode> nodesById,
        List<ClientPreviewStep> visiblePreviewSteps,
        List<Diagnostic> previewDiagnostics) {
    public ClientBlueprintPreview {
        Objects.requireNonNull(preview, "preview");
        Objects.requireNonNull(plan, "plan");
        blockageChecker = blockageChecker == null ? PreviewBlockageChecker.none : blockageChecker;
        target = target == null ? ClientPreviewTarget.empty() : target;
        previewAdapters = List.copyOf(previewAdapters == null ? List.of() : previewAdapters);
        previewOptions = Map.copyOf(previewOptions == null ? Map.of() : previewOptions);
        nodesById = Map.copyOf(nodesById == null ? Map.of() : nodesById);
        if (visiblePreviewSteps == null) {
            visiblePreviewSteps = buildVisiblePreviewSteps(
                    preview,
                    plan,
                    blockageChecker,
                    target,
                    previewAdapters,
                    previewOptions,
                    nodesById);
        } else {
            visiblePreviewSteps = List.copyOf(visiblePreviewSteps);
        }
        previewDiagnostics = previewDiagnostics == null
                ? buildPreviewDiagnostics(visiblePreviewSteps)
                : List.copyOf(previewDiagnostics);
    }

    public ClientBlueprintPreview(PastePreview preview, PlacementPlan plan) {
        this(
                preview,
                plan,
                PreviewBlockageChecker.none,
                ClientPreviewTarget.empty(),
                List.of(),
                Map.of(),
                nodesById(preview),
                null,
                null);
    }

    public static ClientBlueprintPreview from(PastePreview preview) {
        Minecraft minecraft = Minecraft.getInstance();
        ClientPreviewTarget target = minecraft == null || minecraft.level == null
                ? ClientPreviewTarget.empty()
                : ClientPreviewTarget.forLevel(minecraft.level);
        return from(
                preview,
                ClientBlueprintPreview::minecraftBlocked,
                target,
                List.of(new NeoForgeBlockPreviewAdapter(), new NeoForgeEntityPreviewAdapter()),
                Map.of());
    }

    public static ClientBlueprintPreview from(
            PastePreview preview,
            PreviewBlockageChecker blockageChecker,
            ClientPreviewTarget target,
            List<PreviewAdapter<ClientPreviewTarget>> previewAdapters,
            Map<String, BlueprintData> previewOptions) {
        PlacementRequest request = new PlacementRequest(
                preview.document(),
                "root",
                preview.toPlacementIntent().anchor(),
                preview.toPlacementIntent().transform(),
                PlacementExecutionMode.preview,
                preview.layerOffsets());
        return new ClientBlueprintPreview(
                preview,
                new PlacementPlanner().plan(request),
                blockageChecker,
                target,
                previewAdapters,
                previewOptions,
                nodesById(preview),
                null,
                null);
    }

    public List<PlacementStep> visibleSteps() {
        return visiblePreviewSteps.stream()
                .map(ClientPreviewStep::step)
                .toList();
    }

    @Override
    public List<ClientPreviewStep> visiblePreviewSteps() {
        return visiblePreviewSteps;
    }

    @Override
    public List<Diagnostic> previewDiagnostics() {
        return previewDiagnostics;
    }

    private static List<ClientPreviewStep> buildVisiblePreviewSteps(
            PastePreview preview,
            PlacementPlan plan,
            PreviewBlockageChecker blockageChecker,
            ClientPreviewTarget target,
            List<PreviewAdapter<ClientPreviewTarget>> previewAdapters,
            Map<String, BlueprintData> previewOptions,
            Map<String, BlueprintNode> nodesById) {
        return plan.steps().stream()
                .filter(step -> step.type() == PlacementStepType.placeNode)
                .filter(step -> preview.layerMode() == PreviewLayerMode.allLayers
                        || step.sourceLayer() == preview.activeLayer())
                .map(step -> previewStep(
                        preview,
                        plan,
                        blockageChecker,
                        target,
                        previewAdapters,
                        previewOptions,
                        nodesById,
                        step))
                .toList();
    }

    public Vec3i boundsMin() {
        return visibleSteps().stream()
                .map(PlacementStep::position)
                .reduce(ClientBlueprintPreview::min)
                .orElse(plan.request().anchor());
    }

    public Vec3i boundsMax() {
        return visibleSteps().stream()
                .map(PlacementStep::position)
                .reduce(ClientBlueprintPreview::max)
                .orElse(plan.request().anchor());
    }

    private static ClientPreviewStep previewStep(
            PastePreview preview,
            PlacementPlan plan,
            PreviewBlockageChecker blockageChecker,
            ClientPreviewTarget target,
            List<PreviewAdapter<ClientPreviewTarget>> previewAdapters,
            Map<String, BlueprintData> previewOptions,
            Map<String, BlueprintNode> nodesById,
            PlacementStep step) {
        return new ClientPreviewStep(
                step,
                step.sourceLayer(),
                step.sourceLayer() == preview.activeLayer(),
                blockageChecker.isBlocked(step),
                previewElements(plan, target, previewAdapters, previewOptions, nodesById, step));
    }

    private static List<PreviewElement> previewElements(
            PlacementPlan plan,
            ClientPreviewTarget target,
            List<PreviewAdapter<ClientPreviewTarget>> previewAdapters,
            Map<String, BlueprintData> previewOptions,
            Map<String, BlueprintNode> nodesById,
            PlacementStep step) {
        PreviewContext<ClientPreviewTarget> context = new PreviewContext<>(
                target,
                plan.request(),
                step,
                nodesById.get(step.nodeId()),
                previewOptions);
        for (PreviewAdapter<ClientPreviewTarget> adapter : previewAdapters) {
            try {
                if (!adapter.nodeType().equals(step.nodeType()) || !adapter.supports(context)) {
                    continue;
                }
                PreviewResult result = adapter.preview(context);
                if (result.visible() && !result.elements().isEmpty()) {
                    return result.elements();
                }
            } catch (RuntimeException exception) {
                return List.of(NeoForgeBlockPreviewAdapter.fallbackElement(
                        context,
                        0x66FF3D2E,
                        Map.of(
                                "reason",
                                BlueprintData.string("preview_adapter_failed"),
                                "adapter",
                                BlueprintData.string(adapter.nodeType().toString()),
                                "message",
                                BlueprintData.string(exception.getMessage() == null
                                        ? exception.getClass().getSimpleName()
                                        : exception.getMessage()))));
            }
        }
        return List.of(NeoForgeBlockPreviewAdapter.fallbackElement(
                context,
                0x55FFFFFF,
                Map.of("reason", BlueprintData.string("missing_preview_adapter"))));
    }

    private static List<Diagnostic> buildPreviewDiagnostics(List<ClientPreviewStep> visiblePreviewSteps) {
        List<Diagnostic> diagnostics = new ArrayList<>();
        for (ClientPreviewStep previewStep : visiblePreviewSteps) {
            for (PreviewElement element : previewStep.elements()) {
                BlueprintData reason = element.metadata().get("reason");
                if (reason != null) {
                    diagnostics.add(new Diagnostic(
                            DiagnosticSeverity.warning,
                            reason.asText(),
                            "Preview fallback for " + previewStep.step().nodeId(),
                            previewStep.step().id()));
                }
            }
        }
        return List.copyOf(diagnostics);
    }

    private static boolean minecraftBlocked(PlacementStep step) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft == null || minecraft.level == null) {
            return false;
        }
        BlockPos position = new BlockPos(step.position().x(), step.position().y(), step.position().z());
        if (!minecraft.level.isLoaded(position)) {
            return true;
        }
        BlockState existing = minecraft.level.getBlockState(position);
        return !existing.isAir() && !existing.canBeReplaced();
    }

    private static Vec3i min(Vec3i left, Vec3i right) {
        return new Vec3i(
                Math.min(left.x(), right.x()),
                Math.min(left.y(), right.y()),
                Math.min(left.z(), right.z()));
    }

    private static Vec3i max(Vec3i left, Vec3i right) {
        return new Vec3i(
                Math.max(left.x(), right.x()),
                Math.max(left.y(), right.y()),
                Math.max(left.z(), right.z()));
    }

    private static Map<String, BlueprintNode> nodesById(PastePreview preview) {
        try {
            return new GraphResolver().resolve(preview.document(), "root").nodes().stream()
                    .collect(Collectors.toUnmodifiableMap(BlueprintNode::id, Function.identity(),
                            (left, right) -> left));
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }
}
