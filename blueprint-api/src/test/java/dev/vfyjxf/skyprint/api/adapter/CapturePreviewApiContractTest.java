package dev.vfyjxf.skyprint.api.adapter;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.api.capture.CaptureContext;
import dev.vfyjxf.skyprint.api.capture.CaptureResult;
import dev.vfyjxf.skyprint.api.preview.PreviewContext;
import dev.vfyjxf.skyprint.api.preview.PreviewElement;
import dev.vfyjxf.skyprint.api.preview.PreviewLayer;
import dev.vfyjxf.skyprint.api.preview.PreviewResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.SelectionBox;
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

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class CapturePreviewApiContractTest {
    @Test
    void captureContextPreservesTargetSelectionModeAndOptions() {
        Object target = new Object();
        SelectionBox selection = SelectionBox.between(new Vec3i(1, 2, 3), new Vec3i(2, 4, 6));
        Map<String, BlueprintData> options = Map.of("include_air", BlueprintData.bool(false));

        CaptureContext<Object> context = new CaptureContext<>(target, selection, ClipboardMode.copy, options);

        assertSame(target, context.target());
        assertEquals(selection, context.selection());
        assertEquals(ClipboardMode.copy, context.mode());
        assertEquals(false, context.options().get("include_air").asBoolean());
        assertThrows(UnsupportedOperationException.class,
                () -> context.options().put("x", BlueprintData.emptyObject()));
        assertThrows(NullPointerException.class,
                () -> new CaptureContext<>(null, selection, ClipboardMode.copy, Map.of()));
        assertThrows(NullPointerException.class,
                () -> new CaptureContext<>(target, null, ClipboardMode.copy, Map.of()));
        assertThrows(NullPointerException.class, () -> new CaptureContext<>(target, selection, null, Map.of()));
        assertThrows(IllegalArgumentException.class, () -> new CaptureContext<>(target, selection, ClipboardMode.copy,
                Map.of(" ", BlueprintData.emptyObject())));
    }

    @Test
    void captureResultCarriesNodesPortsReportAndMetadata() {
        BlueprintNode node = node("machine");
        ValidationReport report = ValidationReport.empty();
        report.add(new Diagnostic(DiagnosticSeverity.info, "capture", "Captured one node", "selection"));

        CaptureResult result = CaptureResult.captured(
                List.of(node),
                List.of(),
                report,
                Map.of("adapter", BlueprintData.string("vanilla")));

        assertFalse(result.isEmpty());
        assertEquals(List.of(node), result.nodes());
        assertTrue(result.ports().isEmpty());
        assertEquals("capture", result.report().diagnostics().getFirst().code());
        assertEquals("vanilla", result.metadata().get("adapter").asText());
        assertThrows(UnsupportedOperationException.class, () -> result.nodes().add(node));
        assertThrows(UnsupportedOperationException.class,
                () -> result.metadata().put("x", BlueprintData.emptyObject()));
        assertTrue(CaptureResult.empty(ValidationReport.empty()).isEmpty());
    }

    @Test
    void fakeCaptureAdapterCanUseTypedContextAndReturnDiagnostics() {
        CaptureAdapter<Object> adapter = new CaptureAdapter<>() {
            @Override
            public ResourceKey captureType() {
                return ResourceKey.parse("blueprint:block_capture");
            }

            @Override
            public boolean supports(CaptureContext<Object> context) {
                return context.selection().volume() == 1;
            }

            @Override
            public CaptureResult capture(CaptureContext<Object> context) {
                ValidationReport report = ValidationReport.empty();
                report.add(new Diagnostic(DiagnosticSeverity.info, "volume", "Captured volume", "selection"));
                return CaptureResult.captured(
                        List.of(node("selection")),
                        List.of(),
                        report,
                        Map.of("mode", BlueprintData.string(context.mode().name())));
            }
        };
        CaptureContext<Object> context = new CaptureContext<>(
                new Object(),
                SelectionBox.between(new Vec3i(0, 0, 0), new Vec3i(0, 0, 0)),
                ClipboardMode.cut,
                Map.of());

        assertTrue(adapter.supports(context));
        CaptureResult result = adapter.capture(context);
        assertEquals("cut", result.metadata().get("mode").asText());
        assertEquals("volume", result.report().diagnostics().getFirst().code());
    }

    @Test
    void previewContextPreservesTargetRequestAndStep() {
        Object target = new Object();
        PlacementRequest request = request();
        PlacementStep step = step(PlacementStepType.placeNode);
        BlueprintNode node = node("machine");

        PreviewContext<Object> context = new PreviewContext<>(
                target,
                request,
                step,
                node,
                Map.of("ghost_color_argb", BlueprintData.integer(0x55FFFFFF)));

        assertSame(target, context.target());
        assertSame(request, context.request());
        assertSame(step, context.step());
        assertEquals(node, context.nodeOptional().orElseThrow());
        assertEquals(0x55FFFFFF, context.options().get("ghost_color_argb").asInt());
        assertThrows(UnsupportedOperationException.class,
                () -> context.options().put("x", BlueprintData.emptyObject()));
        assertThrows(NullPointerException.class, () -> new PreviewContext<>(null, request, step));
        assertThrows(NullPointerException.class, () -> new PreviewContext<>(target, null, step));
        assertThrows(NullPointerException.class, () -> new PreviewContext<>(target, request, null));
        assertThrows(IllegalArgumentException.class,
                () -> new PreviewContext<>(target, request, step, node, Map.of(" ", BlueprintData.emptyObject())));
    }

    @Test
    void previewResultCarriesLayeredElementsDiagnosticsAndMetadata() {
        PreviewElement element = new PreviewElement(
                "machine-preview",
                PreviewLayer.ghost,
                ResourceKey.parse("blueprint:block_outline"),
                new Vec3i(1, 2, 3),
                Transform.identity,
                0x66FFFFFF,
                true,
                "machine#place",
                "machine",
                Map.of("node", BlueprintData.string("machine")));
        ValidationReport report = ValidationReport.empty();
        report.add(new Diagnostic(DiagnosticSeverity.warning, "preview", "Fallback preview", "machine#place"));

        PreviewResult result = PreviewResult.visible(
                List.of(element),
                report,
                Map.of("adapter", BlueprintData.string("vanilla")));

        assertTrue(result.visible());
        assertEquals(List.of(element), result.elements());
        assertEquals("preview", result.report().diagnostics().getFirst().code());
        assertEquals("vanilla", result.metadata().get("adapter").asText());
        assertEquals("machine#place", element.sourceStepId());
        assertEquals("machine", element.candidateKey());
        assertThrows(UnsupportedOperationException.class, () -> result.elements().add(element));
        assertThrows(UnsupportedOperationException.class,
                () -> element.metadata().put("x", BlueprintData.emptyObject()));
        assertFalse(PreviewResult.hidden(ValidationReport.empty()).visible());
    }

    @Test
    void fakePreviewAdapterCanPreviewPlannedStepsWithoutRawNodes() {
        PreviewAdapter<Object> adapter = new PreviewAdapter<>() {
            @Override
            public ResourceKey nodeType() {
                return ResourceKey.parse("blueprint:block");
            }

            @Override
            public boolean supports(PreviewContext<Object> context) {
                return nodeType().equals(context.step().nodeType());
            }

            @Override
            public PreviewResult preview(PreviewContext<Object> context) {
                PreviewElement element = new PreviewElement(
                        context.step().id(),
                        PreviewLayer.ghost,
                        ResourceKey.parse("blueprint:block_outline"),
                        context.step().position(),
                        context.step().transform(),
                        0x55FFFFFF,
                        true,
                        Map.of("mode", BlueprintData.string(context.request().mode().name())));
                return PreviewResult.visible(List.of(element), ValidationReport.empty(), Map.of());
            }
        };
        PreviewContext<Object> context = new PreviewContext<>(new Object(), request(),
                step(PlacementStepType.placeNode));

        assertTrue(adapter.supports(context));
        PreviewResult result = adapter.preview(context);
        assertTrue(result.visible());
        assertEquals("preview", result.elements().getFirst().metadata().get("mode").asText());
    }

    private static PlacementRequest request() {
        return new PlacementRequest(
                document(node("machine")),
                "root",
                new Vec3i(0, 64, 0),
                Transform.identity,
                PlacementExecutionMode.preview);
    }

    private static BlueprintDocument document(BlueprintNode... nodes) {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:test"),
                "Test",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(nodes), List.of(), List.of(), Map.of())),
                Map.of());
    }

    private static PlacementStep step(PlacementStepType type) {
        PlacementPhase phase = switch (type) {
            case placeNode -> PlacementPhase.place;
            case configureNode -> PlacementPhase.configure;
            case verifyNode -> PlacementPhase.verify;
        };
        return new PlacementStep(
                "machine#place",
                type,
                phase,
                "machine",
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 64, 0),
                Transform.identity,
                PlacementStrategy.requireEmpty,
                List.of());
    }

    private static BlueprintNode node(String id) {
        return new BlueprintNode(
                id,
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.requireEmpty,
                List.of());
    }
}
