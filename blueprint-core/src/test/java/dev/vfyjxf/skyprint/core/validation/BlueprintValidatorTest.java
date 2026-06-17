package dev.vfyjxf.skyprint.core.validation;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Direction;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.BlueprintPort;
import dev.vfyjxf.skyprint.core.model.ModuleInstance;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

final class BlueprintValidatorTest {
    @Test
    void reportsMissingReferencedModule() {
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(),
                List.of(),
                List.of(new ModuleInstance("missing", "child", null, Map.of(), Map.of())),
                Map.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:bad"),
                "Bad",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of());

        ValidationReport report = new BlueprintValidator().validateStructure(document);

        assertTrue(report.hasErrors());
        assertEquals(DiagnosticSeverity.error, report.diagnostics().getFirst().severity());
        assertTrue(report.diagnostics().getFirst().message().contains("child"));
    }

    @Test
    void reportsDuplicateModuleIds() {
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:duplicate"),
                "Duplicate",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(
                        module("root"),
                        module("root")),
                Map.of());

        ValidationReport report = new BlueprintValidator().validateStructure(document);

        assertTrue(report.hasErrors());
        assertEquals(1, report.diagnostics().size());
        Diagnostic diagnostic = report.diagnostics().getFirst();
        assertEquals(DiagnosticSeverity.error, diagnostic.severity());
        assertEquals("duplicate_module", diagnostic.code());
        assertEquals("module:root", diagnostic.location());
    }

    @Test
    void reportsDuplicateNodePortAndInstanceIdsWithinModule() {
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(node("machine", List.of()), node("machine", List.of())),
                List.of(port("input"), port("input")),
                List.of(
                        new ModuleInstance("line", "child", null, Map.of(), Map.of()),
                        new ModuleInstance("line", "child", null, Map.of(), Map.of())),
                Map.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:duplicates"),
                "Duplicates",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root, module("child")),
                Map.of());

        ValidationReport report = new BlueprintValidator().validateStructure(document);

        assertTrue(report.hasErrors());
        assertEquals(List.of(
                "duplicate_node",
                "duplicate_port",
                "duplicate_module_instance"), report.diagnostics().stream().map(Diagnostic::code).toList());
    }

    @Test
    void reportsMissingNodeDependenciesAndSelfDependencies() {
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(
                        node("support", List.of()),
                        node("machine", List.of("support", "missing")),
                        node("loop", List.of("loop"))),
                List.of(),
                List.of(),
                Map.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:bad_dependencies"),
                "Bad Dependencies",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of());

        ValidationReport report = new BlueprintValidator().validateStructure(document);

        assertTrue(report.hasErrors());
        assertEquals(List.of(
                "missing_node_dependency",
                "cyclic_node_dependency"), report.diagnostics().stream().map(Diagnostic::code).toList());
        assertEquals("module:root/node:machine", report.diagnostics().get(0).location());
        assertEquals("module:root/node:loop", report.diagnostics().get(1).location());
    }

    @Test
    void reportsMultiNodeDependencyCyclesWithinModule() {
        BlueprintModule root = new BlueprintModule(
                "root",
                "Root",
                List.of(
                        node("left", List.of("right")),
                        node("right", List.of("middle")),
                        node("middle", List.of("left")),
                        node("independent", List.of())),
                List.of(),
                List.of(),
                Map.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:cycle"),
                "Cycle",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root),
                Map.of());

        ValidationReport report = new BlueprintValidator().validateStructure(document);

        assertTrue(report.hasErrors());
        assertEquals(1, report.diagnostics().size());
        assertEquals("cyclic_node_dependency", report.diagnostics().getFirst().code());
        assertEquals("module:root/node:left", report.diagnostics().getFirst().location());
    }

    @Test
    void reportsNoErrorsForValidDocument() {
        BlueprintModule child = module("child");
        BlueprintModule root = new BlueprintModule(
                "root",
                "root",
                List.of(),
                List.of(),
                List.of(new ModuleInstance("child-instance", "child", null, Map.of(), Map.of())),
                Map.of());
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:valid"),
                "Valid",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(root, child),
                Map.of());

        ValidationReport report = new BlueprintValidator().validateStructure(document);

        assertFalse(report.hasErrors());
        assertTrue(report.diagnostics().isEmpty());
    }

    @Test
    void diagnosticsListIsImmutable() {
        ValidationReport report = ValidationReport.empty();
        report.add(new Diagnostic(DiagnosticSeverity.error, "test_error", "Test error", "test"));

        assertThrows(UnsupportedOperationException.class, () -> report.diagnostics().add(
                new Diagnostic(DiagnosticSeverity.warning, "test_warning", "Test warning", "test")));
        assertEquals(1, report.diagnostics().size());
    }

    @Test
    void rejectsNullDiagnosticImmediately() {
        ValidationReport report = ValidationReport.empty();

        IllegalArgumentException exception = assertThrows(IllegalArgumentException.class, () -> report.add(null));

        assertTrue(exception.getMessage().contains("Diagnostic"));
        assertTrue(report.diagnostics().isEmpty());
    }

    @Test
    void rejectsNullDocumentWithClearException() {
        BlueprintValidator validator = new BlueprintValidator();

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> validator.validateStructure(null));

        assertTrue(exception.getMessage().contains("Document"));
    }

    @Test
    void normalizesBlankDiagnosticLocationToEmptyString() {
        Diagnostic diagnostic = new Diagnostic(DiagnosticSeverity.error, "test_error", "Test error", "   ");

        assertEquals("", diagnostic.location());
    }

    private static BlueprintModule module(String id) {
        return new BlueprintModule(
                id,
                id,
                List.of(),
                List.of(),
                List.of(),
                Map.of());
    }

    private static BlueprintNode node(String id, List<String> dependsOn) {
        return new BlueprintNode(
                id,
                ResourceKey.parse("blueprint:block"),
                new Vec3i(0, 0, 0),
                Transform.identity,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.requireEmpty,
                dependsOn);
    }

    private static BlueprintPort port(String id) {
        return new BlueprintPort(
                id,
                ResourceKey.parse("blueprint:item"),
                new Vec3i(0, 0, 0),
                Direction.north,
                Set.of(),
                BlueprintData.emptyObject());
    }
}
