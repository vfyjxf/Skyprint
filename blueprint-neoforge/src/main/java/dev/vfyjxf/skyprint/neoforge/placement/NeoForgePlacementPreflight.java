package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.adapter.PlacementAdapter;
import dev.vfyjxf.skyprint.api.material.ElementAvailability;
import dev.vfyjxf.skyprint.api.material.MaterialPlan;
import dev.vfyjxf.skyprint.api.material.MaterialPlanner;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.graph.GraphResolver;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.PlacementIntent;
import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.placement.PlacementPlan;
import dev.vfyjxf.skyprint.core.placement.PlacementPlanner;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.material.NeoForgeBlockElementResolver;
import dev.vfyjxf.skyprint.neoforge.material.NeoForgeEntityElementResolver;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class NeoForgePlacementPreflight {
    public NeoForgePlacementSummary check(NeoForgePlacementTarget target, PlacementIntent intent) {
        Objects.requireNonNull(target, "target");
        Objects.requireNonNull(intent, "intent");

        PlacementRequest request = new PlacementRequest(
                intent.document(),
                "root",
                intent.anchor(),
                intent.transform(),
                target.executionMode(),
                intent.layerOffsets());
        PlacementPlan plan = new PlacementPlanner().plan(request);
        ValidationReport report = ValidationReport.empty();
        plan.diagnostics().diagnostics().forEach(report::add);
        if (!report.hasErrors()) {
            runAdapterChecks(target, request, plan, report);
        }
        return NeoForgePlacementSummary.preflight(plan.steps().size(), report);
    }

    private static void runAdapterChecks(
            NeoForgePlacementTarget target,
            PlacementRequest request,
            PlacementPlan plan,
            ValidationReport report) {
        List<BlueprintNode> nodes;
        try {
            nodes = new GraphResolver().resolve(request.document(), request.rootModuleId()).nodes();
        } catch (IllegalArgumentException exception) {
            report.add(error(
                    "module_resolution_error",
                    exception.getMessage() == null ? "Unable to resolve placement graph" : exception.getMessage(),
                    "module:" + request.rootModuleId()));
            return;
        }
        PlacementContext<NeoForgePlacementTarget> context = new PlacementContext<>(target, request, plan);
        runAggregateMaterialCheck(context, nodes, report);
        List<PlacementAdapter<NeoForgePlacementTarget>> adapters = List.of(
                new NeoForgeBlockPlacementAdapter(nodes),
                new NeoForgeBlockConfigurationAdapter(nodes),
                new NeoForgeEntityPlacementAdapter());
        for (PlacementStep step : plan.steps()) {
            List<PlacementAdapter<NeoForgePlacementTarget>> supported = supportedAdapters(adapters, step, report);
            if (supported.size() != 1) {
                continue;
            }
            PlacementAdapter<NeoForgePlacementTarget> adapter = supported.getFirst();
            try {
                ValidationReport dryRun = adapter.dryRun(context, step);
                if (dryRun == null) {
                    report.add(NeoForgePlacementDiagnostics.error(
                            "placement_adapter_failed",
                            "Placement adapter " + adapter.nodeType() + " returned null preflight dry-run",
                            step));
                    continue;
                }
                dryRun.diagnostics().forEach(report::add);
            } catch (RuntimeException exception) {
                report.add(NeoForgePlacementDiagnostics.error(
                        "placement_adapter_failed",
                        "Placement adapter " + adapter.nodeType() + " preflight failed: "
                                + exception.getClass().getSimpleName()
                                + (exception.getMessage() == null ? "" : ": " + exception.getMessage()),
                        step));
            }
        }
    }

    private static void runAggregateMaterialCheck(
            PlacementContext<NeoForgePlacementTarget> context,
            List<BlueprintNode> nodes,
            ValidationReport report) {
        MaterialPlan materialPlan = new MaterialPlanner(List.of(
                new NeoForgeBlockElementResolver(nodes),
                new NeoForgeEntityElementResolver()))
                .plan(context.plan());
        materialPlan.diagnostics().diagnostics().forEach(report::add);
        Map<ElementKey, Long> required = materialPlan.report().consumedElements();
        if (required.isEmpty()) {
            return;
        }
        if (context.target().sources().hasInfiniteElements()) {
            return;
        }
        Map<ElementKey, Long> available = availableElements(context, materialPlan);
        required.forEach((element, quantity) -> {
            long availableQuantity = available.getOrDefault(element, 0L);
            if (availableQuantity < quantity) {
                report.add(error(
                        "missing_element",
                        "Preflight requires " + quantity + " of " + element
                                + " but only " + availableQuantity + " is available",
                        "element:" + element));
            }
        });
    }

    private static Map<ElementKey, Long> availableElements(
            PlacementContext<NeoForgePlacementTarget> context,
            MaterialPlan materialPlan) {
        Map<ElementKey, Long> available = new LinkedHashMap<>();
        materialPlan.requirementsByStep().forEach((stepId, requirements) -> {
            PlacementStep step = context.plan().steps().stream()
                    .filter(candidate -> candidate.id().equals(stepId))
                    .findFirst()
                    .orElse(null);
            if (step == null || requirements.isEmpty()) {
                return;
            }
            ElementAvailability availability = availabilityForStep(context, step, requirements);
            availability.available().forEach((element, quantity) -> available.merge(element, quantity, Math::max));
        });
        return available;
    }

    private static ElementAvailability availabilityForStep(
            PlacementContext<NeoForgePlacementTarget> context,
            PlacementStep step,
            List<MaterialRequirement> requirements) {
        if (step.type() == PlacementStepType.configureNode) {
            return context.target().sources().availability(
                    context,
                    new PreflightConfigurationRequest(step, requirements));
        }
        return context.target().sources().availability(
                context,
                new PreflightConstructionRequest(step, requirements));
    }

    private record PreflightConstructionRequest(
            PlacementStep step,
            List<MaterialRequirement> requirements) implements NeoForgeConstructionRequest {
        private PreflightConstructionRequest {
            Objects.requireNonNull(step, "step");
            requirements = List.copyOf(Objects.requireNonNull(requirements, "requirements"));
        }

        @Override
        public ResourceKey operationType() {
            return NeoForgeBlockConstructionRequest.operationTypeKey;
        }

        @Override
        public String stepId() {
            return step.id();
        }

        @Override
        public String nodeId() {
            return step.nodeId();
        }

        @Override
        public ResourceKey nodeType() {
            return step.nodeType();
        }

        @Override
        public BlockPos position() {
            return NeoForgePlacementDiagnostics.position(step);
        }

        @Override
        public PlacementStrategy strategy() {
            return step.strategy();
        }

        @Override
        public Object payload() {
            return step;
        }

        @Override
        public List<MaterialRequirement> requirements() {
            return requirements;
        }

        @Override
        public Map<String, BlueprintData> metadata() {
            return Map.of();
        }
    }

    private record PreflightConfigurationRequest(
            PlacementStep step,
            List<MaterialRequirement> requirements) implements NeoForgeConfigurationRequest {
        private PreflightConfigurationRequest {
            Objects.requireNonNull(step, "step");
            requirements = List.copyOf(Objects.requireNonNull(requirements, "requirements"));
        }

        @Override
        public ResourceKey operationType() {
            return NeoForgeBlockConfigurationRequest.operationTypeKey;
        }

        @Override
        public String stepId() {
            return step.id();
        }

        @Override
        public String nodeId() {
            return step.nodeId();
        }

        @Override
        public ResourceKey nodeType() {
            return step.nodeType();
        }

        @Override
        public BlockPos position() {
            return NeoForgePlacementDiagnostics.position(step);
        }

        @Override
        public ResourceKey configurationType() {
            return requirements.stream()
                    .map(MaterialRequirement::element)
                    .findFirst()
                    .map(ElementKey::id)
                    .orElse(NeoForgeBlockConfigurationRequest.operationTypeKey);
        }

        @Override
        public Object target() {
            return step;
        }

        @Override
        public Object payload() {
            return step;
        }

        @Override
        public List<MaterialRequirement> requirements() {
            return requirements;
        }

        @Override
        public Map<String, BlueprintData> metadata() {
            return Map.of();
        }
    }

    private static List<PlacementAdapter<NeoForgePlacementTarget>> supportedAdapters(
            List<PlacementAdapter<NeoForgePlacementTarget>> adapters,
            PlacementStep step,
            ValidationReport report) {
        List<PlacementAdapter<NeoForgePlacementTarget>> supported = new ArrayList<>();
        for (PlacementAdapter<NeoForgePlacementTarget> adapter : adapters) {
            try {
                if (adapter.supports(step)) {
                    supported.add(adapter);
                }
            } catch (RuntimeException exception) {
                report.add(NeoForgePlacementDiagnostics.error(
                        "placement_adapter_failed",
                        "Placement adapter " + adapter.nodeType() + " support check failed: "
                                + exception.getClass().getSimpleName()
                                + (exception.getMessage() == null ? "" : ": " + exception.getMessage()),
                        step));
            }
        }
        if (supported.isEmpty()) {
            report.add(NeoForgePlacementDiagnostics.error(
                    "missing_placement_adapter",
                    "No placement adapter supports node type " + step.nodeType(),
                    step));
        }
        if (supported.size() > 1) {
            report.add(NeoForgePlacementDiagnostics.error(
                    "ambiguous_placement_adapter",
                    "Multiple placement adapters support node type " + step.nodeType(),
                    step));
        }
        return supported;
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
