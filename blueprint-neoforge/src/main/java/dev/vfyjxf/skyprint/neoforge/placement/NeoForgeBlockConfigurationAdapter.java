package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.adapter.PlacementAdapter;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.api.placement.PlacementResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationAction;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationContext;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationParser;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockEntityDataConfigurationAction;
import dev.vfyjxf.skyprint.neoforge.configuration.ConfigurationResult;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

public final class NeoForgeBlockConfigurationAdapter implements PlacementAdapter<NeoForgePlacementTarget> {
    private final Map<String, BlueprintNode> nodesById;
    private final Map<ResourceKey, BlockConfigurationAction> actionsByType;

    public NeoForgeBlockConfigurationAdapter(Iterable<BlueprintNode> nodes) {
        this(nodes, List.of(new BlockEntityDataConfigurationAction()));
    }

    public NeoForgeBlockConfigurationAdapter(
            Iterable<BlueprintNode> nodes,
            List<BlockConfigurationAction> actions) {
        Objects.requireNonNull(nodes, "nodes");
        Objects.requireNonNull(actions, "actions");
        this.nodesById = StreamSupport.stream(nodes.spliterator(), false)
                .collect(Collectors.toUnmodifiableMap(BlueprintNode::id, Function.identity(), (left, right) -> left));
        this.actionsByType = actions.stream()
                .collect(Collectors.toUnmodifiableMap(BlockConfigurationAction::type, Function.identity()));
    }

    @Override
    public ResourceKey nodeType() {
        return NeoForgeBlockPlacementAdapter.nodeTypeKey;
    }

    @Override
    public boolean supports(PlacementStep step) {
        return step.nodeType().equals(nodeType()) && step.type() == PlacementStepType.configureNode;
    }

    @Override
    public ValidationReport dryRun(PlacementContext<NeoForgePlacementTarget> context, PlacementStep step) {
        ValidationReport report = ValidationReport.empty();
        BlueprintNode node = nodesById.get(step.nodeId());
        if (node == null) {
            report.add(error("missing_blueprint_node", "No blueprint node for configuration step " + step.id(),
                    "step:" + step.id()));
            return report;
        }
        BlockPos position = NeoForgePlacementDiagnostics.position(step);
        if (!context.target().world().isLoaded(position)) {
            report.add(NeoForgePlacementDiagnostics.error(
                    "unloaded_configuration_position",
                    "Configuration target is not loaded at "
                            + NeoForgePlacementDiagnostics.positionString(position),
                    step));
            return report;
        }
        BlockState state = context.target().world().blockState(position);
        for (ActionInvocation invocation : invocations(node, report)) {
            if (report.hasErrors()) {
                continue;
            }
            ValidationReport actionReport = invocation.action.validate(
                    context,
                    step,
                    node,
                    position,
                    state,
                    invocation.configuration.payload());
            actionReport.diagnostics().stream()
                    .map(diagnostic -> NeoForgePlacementDiagnostics.withStepContext(diagnostic, step))
                    .forEach(report::add);
        }
        return report;
    }

    @Override
    public PlacementResult apply(PlacementContext<NeoForgePlacementTarget> context, PlacementStep step) {
        ValidationReport dryRun = dryRun(context, step);
        if (dryRun.hasErrors()) {
            return PlacementResult.failed(dryRun);
        }
        BlueprintNode node = nodesById.get(step.nodeId());
        BlockPos position = NeoForgePlacementDiagnostics.position(step);
        BlockState state = context.target().world().blockState(position);
        List<String> applied = new ArrayList<>();
        for (ActionInvocation invocation : invocations(node, ValidationReport.empty())) {
            ConfigurationResult result = invocation.action.apply(
                    context,
                    step,
                    node,
                    position,
                    state,
                    invocation.configuration.payload());
            if (result.report().hasErrors()) {
                ValidationReport failed = ValidationReport.empty();
                result.report().diagnostics().stream()
                        .map(diagnostic -> NeoForgePlacementDiagnostics.withStepContext(diagnostic, step))
                        .forEach(failed::add);
                return PlacementResult.failed(failed);
            }
            if (result.applied()) {
                applied.add(result.action());
            }
        }
        return applied.isEmpty()
                ? PlacementResult.skipped(ValidationReport.empty())
                : PlacementResult.applied(Map.of(
                        "configuredActions",
                        BlueprintData.array(applied.stream().map(BlueprintData::string).toList())));
    }

    @Override
    public ValidationReport verify(PlacementContext<NeoForgePlacementTarget> context, PlacementStep step) {
        return ValidationReport.empty();
    }

    private List<ActionInvocation> invocations(BlueprintNode node, ValidationReport report) {
        List<ActionInvocation> invocations = new ArrayList<>();
        for (BlockConfigurationContext configuration : BlockConfigurationParser.parse(node.config())) {
            Optional<BlockConfigurationAction> action = actionFor(node, configuration, report);
            action.ifPresent(value -> invocations.add(new ActionInvocation(configuration, value)));
        }
        return invocations;
    }

    private Optional<BlockConfigurationAction> actionFor(
            BlueprintNode node,
            BlockConfigurationContext configuration,
            ValidationReport report) {
        BlockConfigurationAction action = actionsByType.get(configuration.type());
        if (action == null) {
            report.add(error(
                    "missing_block_configuration_action",
                    "No block configuration action registered for " + configuration.type(),
                    "node:" + node.id()));
            return Optional.empty();
        }
        if (!action.supports(node, configuration.payload())) {
            report.add(error(
                    "unsupported_block_configuration_action",
                    "Block configuration action " + configuration.type() + " does not support node " + node.id(),
                    "node:" + node.id()));
            return Optional.empty();
        }
        return Optional.of(action);
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }

    private record ActionInvocation(
            BlockConfigurationContext configuration,
            BlockConfigurationAction action) {
    }
}
