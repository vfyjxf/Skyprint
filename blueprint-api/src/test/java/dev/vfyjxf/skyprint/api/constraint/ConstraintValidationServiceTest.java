package dev.vfyjxf.skyprint.api.constraint;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.model.PlacementStrategy;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

final class ConstraintValidationServiceTest {
    @Test
    void validatesModuleAndNodeContextsAcrossDocument() {
        ConstraintProvider provider = new ConstraintProvider() {
            @Override
            public ResourceKey id() {
                return ResourceKey.parse("blueprint:test_constraint");
            }

            @Override
            public boolean supports(ConstraintContext context) {
                return true;
            }

            @Override
            public ValidationReport validate(ConstraintContext context) {
                ValidationReport report = ValidationReport.empty();
                context.maybeNode().ifPresent(node -> {
                    if (node.position().y() < 0) {
                        report.add(new Diagnostic(DiagnosticSeverity.error, "below_anchor", "Below anchor",
                                "node:" + node.id()));
                    }
                });
                return report;
            }
        };
        ConstraintValidationService service = new ConstraintValidationService(List.of(provider));

        ValidationReport report = service.validate(document(node("machine", new Vec3i(0, -1, 0))));

        assertEquals(List.of("below_anchor"), report.diagnostics().stream().map(Diagnostic::code).toList());
    }

    @Test
    void providerFailuresBecomeDiagnosticsAndLaterProvidersStillRun() {
        ConstraintProvider throwing = new ConstraintProvider() {
            @Override
            public ResourceKey id() {
                return ResourceKey.parse("blueprint:throwing");
            }

            @Override
            public boolean supports(ConstraintContext context) {
                throw new IllegalStateException("support failed");
            }

            @Override
            public ValidationReport validate(ConstraintContext context) {
                return ValidationReport.empty();
            }
        };
        ConstraintProvider warning = new ConstraintProvider() {
            @Override
            public ResourceKey id() {
                return ResourceKey.parse("blueprint:warning");
            }

            @Override
            public boolean supports(ConstraintContext context) {
                return context.maybeNode().isPresent();
            }

            @Override
            public ValidationReport validate(ConstraintContext context) {
                ValidationReport report = ValidationReport.empty();
                report.add(new Diagnostic(DiagnosticSeverity.warning, "checked", "Checked", "node"));
                return report;
            }
        };
        ConstraintValidationService service = new ConstraintValidationService(List.of(throwing, warning));

        ValidationReport report = service.validate(document(node("machine", new Vec3i(0, 0, 0))));

        assertEquals(List.of(
                "constraint_provider_failed",
                "constraint_provider_failed",
                "checked"), report.diagnostics().stream().map(Diagnostic::code).toList());
    }

    @Test
    void nullProviderReportBecomesDiagnostic() {
        ConstraintProvider provider = new ConstraintProvider() {
            @Override
            public ResourceKey id() {
                return ResourceKey.parse("blueprint:nulling");
            }

            @Override
            public boolean supports(ConstraintContext context) {
                return true;
            }

            @Override
            public ValidationReport validate(ConstraintContext context) {
                return null;
            }
        };

        ValidationReport report = new ConstraintValidationService(List.of(provider)).validate(document());

        assertEquals("constraint_provider_failed", report.diagnostics().getFirst().code());
    }

    @Test
    void exposesImmutableProvidersAndRejectsInvalidInputs() {
        ConstraintProvider provider = new NoopConstraintProvider();
        ConstraintValidationService service = new ConstraintValidationService(List.of(provider));
        BlueprintDocument document = document();
        BlueprintModule module = document.modules().getFirst();
        BlueprintNode node = node("machine", new Vec3i(0, 0, 0));

        assertThrows(UnsupportedOperationException.class, () -> service.providers().add(provider));
        assertThrows(NullPointerException.class, () -> new ConstraintValidationService(null));
        assertThrows(NullPointerException.class,
                () -> new ConstraintValidationService(Arrays.asList(provider, null)));
        assertThrows(NullPointerException.class, () -> service.validate(null));
        assertThrows(NullPointerException.class, () -> new ConstraintContext(null, module, null));
        assertThrows(NullPointerException.class, () -> new ConstraintContext(document, null, null));
        assertThrows(NullPointerException.class, () -> ConstraintContext.node(document, module, null));
        assertTrue(ConstraintContext.module(document, module).maybeNode().isEmpty());
        assertEquals(node, ConstraintContext.node(document, module, node).maybeNode().orElseThrow());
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

    private static BlueprintNode node(String id, Vec3i position) {
        return new BlueprintNode(
                id,
                ResourceKey.parse("blueprint:block"),
                position,
                Transform.identity,
                BlueprintData.emptyObject(),
                Set.of(),
                PlacementStrategy.requireEmpty,
                List.of());
    }

    private static final class NoopConstraintProvider implements ConstraintProvider {
        @Override
        public ResourceKey id() {
            return ResourceKey.parse("blueprint:noop");
        }

        @Override
        public boolean supports(ConstraintContext context) {
            return false;
        }

        @Override
        public ValidationReport validate(ConstraintContext context) {
            return ValidationReport.empty();
        }
    }
}
