package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.adapter.PlacementAdapter;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.api.placement.PlacementResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

public final class NeoForgeBlockPlacementAdapter implements PlacementAdapter<NeoForgePlacementTarget> {
    public static final ResourceKey nodeTypeKey = ResourceKey.parse("blueprint:block");

    private final Map<String, BlueprintNode> nodesById;

    public NeoForgeBlockPlacementAdapter(Iterable<BlueprintNode> nodes) {
        Objects.requireNonNull(nodes, "nodes");
        this.nodesById = StreamSupport.stream(nodes.spliterator(), false)
                .collect(Collectors.toUnmodifiableMap(BlueprintNode::id, Function.identity(), (left, right) -> left));
    }

    @Override
    public ResourceKey nodeType() {
        return nodeTypeKey;
    }

    @Override
    public boolean supports(PlacementStep step) {
        return step.nodeType().equals(nodeTypeKey) && step.type() != PlacementStepType.configureNode;
    }

    @Override
    public ValidationReport dryRun(PlacementContext<NeoForgePlacementTarget> context, PlacementStep step) {
        ValidationReport report = ValidationReport.empty();
        Optional<BlockState> state = blockStateFor(context, step, report);
        if (state.isEmpty()) {
            return report;
        }
        if (step.type() == PlacementStepType.verifyNode) {
            return report;
        }
        var position = NeoForgePlacementDiagnostics.position(step);
        if (!context.target().world().isLoaded(position)) {
            report.add(NeoForgePlacementDiagnostics.error(
                    "unloaded_placement_position",
                    "Placement target is not loaded at "
                            + NeoForgePlacementDiagnostics.positionString(position)
                            + " while placing " + blockKey(state.get()),
                    step));
            return report;
        }
        BlockState existing = context.target().world().blockState(position);
        if (!canPlace(context, step.strategy(), position, existing, state.get())) {
            report.add(NeoForgePlacementDiagnostics.error(
                    "blocked_placement_position",
                    "Cannot place " + blockKey(state.get()) + " at "
                            + NeoForgePlacementDiagnostics.positionString(position)
                            + " because " + blockKey(existing) + " is already there; replaceable="
                            + existing.canBeReplaced()
                            + ", sameState=" + existing.equals(state.get())
                            + ", destroySpeed=" + context.target().world().destroySpeed(position, existing),
                    step));
        }
        if (!existing.equals(state.get())) {
            if (!context.target().world().canSurvive(state.get(), position)
                    && !hasPendingPlanSupport(context, step, position)) {
                BlockPos below = position.below();
                BlockState belowState = context.target().world().blockState(below);
                report.add(NeoForgePlacementDiagnostics.error(
                        "block_cannot_survive",
                        "Cannot place " + blockKey(state.get()) + " at "
                                + NeoForgePlacementDiagnostics.positionString(position)
                                + " because the target state cannot survive there; below="
                                + blockKey(belowState)
                                + " at " + NeoForgePlacementDiagnostics.positionString(below),
                        step));
                return report;
            }
            ValidationReport targetReport = context.target().builder().validateConstruction(
                    context,
                    NeoForgeBlockConstructionRequest.of(step, state.get()));
            targetReport.diagnostics().stream()
                    .map(diagnostic -> NeoForgePlacementDiagnostics.withStepContext(diagnostic, step))
                    .forEach(report::add);
        }
        return report;
    }

    @Override
    public PlacementResult apply(PlacementContext<NeoForgePlacementTarget> context, PlacementStep step) {
        if (step.type() == PlacementStepType.configureNode) {
            return PlacementResult.skipped(ValidationReport.empty());
        }
        ValidationReport report = dryRun(context, step);
        if (report.hasErrors()) {
            return PlacementResult.failed(report);
        }
        BlockState state = blockStateFor(context, step, report).orElseThrow();
        if (report.hasErrors()) {
            return PlacementResult.failed(report);
        }
        var position = NeoForgePlacementDiagnostics.position(step);
        BlockState existing = context.target().world().blockState(position);
        if (existing.equals(state)) {
            return PlacementResult.skipped(ValidationReport.empty());
        }
        NeoForgeConstructionResult placed = context.target().builder().build(
                context,
                NeoForgeBlockConstructionRequest.of(step, state));
        if (!placed.successful()) {
            ValidationReport failed = ValidationReport.empty();
            failed.add(NeoForgePlacementDiagnostics.error(
                    placed.failureCode(),
                    placed.failureMessage()
                            + "; target=" + blockKey(state)
                            + ", existingBeforeBuild=" + blockKey(existing)
                            + ", executionMode=" + context.target().executionMode()
                            + ", metadata=" + placed.metadata(),
                    step));
            return PlacementResult.failed(failed);
        }
        return PlacementResult.applied(Map.of(
                "block",
                BlueprintData.string(blockKey(state)),
                "construction",
                BlueprintData.object(placed.metadata())));
    }

    @Override
    public ValidationReport verify(PlacementContext<NeoForgePlacementTarget> context, PlacementStep step) {
        ValidationReport report = ValidationReport.empty();
        Optional<BlockState> expected = blockStateFor(context, step, report);
        if (expected.isEmpty()) {
            return report;
        }
        var position = NeoForgePlacementDiagnostics.position(step);
        BlockState actual = context.target().world().blockState(position);
        if (!actual.equals(expected.get())) {
            report.add(NeoForgePlacementDiagnostics.error(
                    "block_verification_failed",
                    "Expected " + blockKey(expected.get()) + " at "
                            + NeoForgePlacementDiagnostics.positionString(position)
                            + " but found " + blockKey(actual),
                    step));
        }
        return report;
    }

    private Optional<BlockState> blockStateFor(
            PlacementContext<NeoForgePlacementTarget> context,
            PlacementStep step,
            ValidationReport report) {
        BlueprintNode node = nodesById.get(step.nodeId());
        if (node == null) {
            report.add(error("missing_blueprint_node", "No blueprint node for placement step " + step.id(),
                    "step:" + step.id()));
            return Optional.empty();
        }
        BlueprintData config = node.config();
        if (config.has("state")) {
            String stateText = config.required("state").asText();
            try {
                return Optional.of(BlockStateParser.parseForBlock(
                        context.target().world().blockLookup(),
                        stateText,
                        false).blockState());
            } catch (CommandSyntaxException exception) {
                report.add(error(
                        "invalid_block_state",
                        "Invalid block state for node " + node.id() + ": " + stateText,
                        "node:" + node.id()));
                return Optional.empty();
            }
        }
        if (config.has("block")) {
            String blockId = config.required("block").asText();
            ResourceLocation location = ResourceLocation.tryParse(blockId);
            if (location == null || !BuiltInRegistries.BLOCK.containsKey(location)) {
                report.add(error("unknown_block", "Unknown block id for node " + node.id() + ": " + blockId,
                        "node:" + node.id()));
                return Optional.empty();
            }
            return Optional.of(BuiltInRegistries.BLOCK.get(location).defaultBlockState());
        }
        report.add(error("missing_block_config", "Block node " + node.id() + " must define block or state",
                "node:" + node.id()));
        return Optional.empty();
    }

    private static boolean canPlace(
            PlacementContext<NeoForgePlacementTarget> context,
            PlacementStrategy strategy,
            BlockPos position,
            BlockState existing,
            BlockState target) {
        return switch (strategy) {
            case requireEmpty -> existing.isAir() || existing.canBeReplaced() || existing.equals(target);
            case matchOrPlace -> existing.isAir() || existing.canBeReplaced() || existing.equals(target);
            case replaceSoft -> context.target().world().destroySpeed(position, existing) >= 0.0F;
            case ignoreExisting -> existing.equals(target);
            case adapterDefined -> existing.isAir() || existing.canBeReplaced() || existing.equals(target);
        };
    }

    private static boolean hasPendingPlanSupport(
            PlacementContext<NeoForgePlacementTarget> context,
            PlacementStep step,
            BlockPos position) {
        BlockPos support = position.below();
        return context.plan().steps().stream()
                .anyMatch(candidate -> candidate.type() == PlacementStepType.verifyNode
                        && step.dependsOn().contains(candidate.id())
                        && NeoForgePlacementDiagnostics.position(candidate).equals(support));
    }

    private static String blockKey(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key == null ? state.toString() : key.toString();
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }

}
