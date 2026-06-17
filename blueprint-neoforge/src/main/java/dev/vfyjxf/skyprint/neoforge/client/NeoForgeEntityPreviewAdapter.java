package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.api.adapter.PreviewAdapter;
import dev.vfyjxf.skyprint.api.preview.PreviewContext;
import dev.vfyjxf.skyprint.api.preview.PreviewElement;
import dev.vfyjxf.skyprint.api.preview.PreviewLayer;
import dev.vfyjxf.skyprint.api.preview.PreviewResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.entity.NeoForgeEntityBlueprint;

import java.util.List;
import java.util.Map;

public final class NeoForgeEntityPreviewAdapter implements PreviewAdapter<ClientPreviewTarget> {
    @Override
    public ResourceKey nodeType() {
        return NeoForgeEntityBlueprint.nodeTypeKey;
    }

    @Override
    public boolean supports(PreviewContext<ClientPreviewTarget> context) {
        return nodeType().equals(context.step().nodeType()) && context.nodeOptional().isPresent();
    }

    @Override
    public PreviewResult preview(PreviewContext<ClientPreviewTarget> context) {
        BlueprintNode node = context.nodeOptional().orElse(null);
        if (node == null || !node.config().has(NeoForgeEntityBlueprint.entityTypeKey)) {
            ValidationReport report = ValidationReport.empty();
            report.add(new Diagnostic(
                    DiagnosticSeverity.warning,
                    "missing_entity_preview_config",
                    "Entity preview node must define entityType",
                    context.step().id()));
            return PreviewResult.visible(
                    List.of(entityElement(context, "minecraft:unknown", "missing_entity_preview_config")),
                    report,
                    Map.of());
        }
        return PreviewResult.visible(
                List.of(entityElement(
                        context,
                        node.config().required(NeoForgeEntityBlueprint.entityTypeKey).asText(),
                        "entity_preview_placeholder")),
                ValidationReport.empty(),
                Map.of("adapter", BlueprintData.string("neoforge:entity")));
    }

    private static PreviewElement entityElement(PreviewContext<ClientPreviewTarget> context, String entityType,
            String reason) {
        return new PreviewElement(
                context.step().id() + "#entity",
                PreviewLayer.diagnostic,
                NeoForgePreviewRenderTypes.fallbackBox,
                context.step().position(),
                context.step().transform(),
                0x88FFD166,
                true,
                context.step().id(),
                context.step().nodeId(),
                Map.of(
                        "entityType",
                        BlueprintData.string(entityType),
                        "reason",
                        BlueprintData.string(reason)));
    }
}
