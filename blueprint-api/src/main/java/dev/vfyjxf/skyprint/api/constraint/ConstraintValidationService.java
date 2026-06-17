package dev.vfyjxf.skyprint.api.constraint;

import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.List;
import java.util.Objects;

public final class ConstraintValidationService {
    private final List<ConstraintProvider> providers;

    public ConstraintValidationService(List<ConstraintProvider> providers) {
        Objects.requireNonNull(providers, "providers");
        this.providers = List.copyOf(providers);
        this.providers.forEach(provider -> Objects.requireNonNull(provider, "provider"));
    }

    public List<ConstraintProvider> providers() {
        return providers;
    }

    public ValidationReport validate(BlueprintDocument document) {
        Objects.requireNonNull(document, "document");
        ValidationReport diagnostics = ValidationReport.empty();
        for (BlueprintModule module : document.modules()) {
            validateContext(ConstraintContext.module(document, module), diagnostics);
            for (BlueprintNode node : module.nodes()) {
                validateContext(ConstraintContext.node(document, module, node), diagnostics);
            }
        }
        return diagnostics;
    }

    private void validateContext(ConstraintContext context, ValidationReport diagnostics) {
        for (ConstraintProvider provider : providers) {
            boolean supported;
            try {
                supported = provider.supports(context);
            } catch (RuntimeException exception) {
                diagnostics.add(error(
                        "constraint_provider_failed",
                        "Constraint provider " + provider.id() + " support check failed: " + exception.getMessage(),
                        contextLocation(context)));
                continue;
            }
            if (!supported) {
                continue;
            }
            try {
                ValidationReport report = provider.validate(context);
                if (report == null) {
                    diagnostics.add(error(
                            "constraint_provider_failed",
                            "Constraint provider " + provider.id() + " returned null diagnostics",
                            contextLocation(context)));
                } else {
                    report.diagnostics().forEach(diagnostics::add);
                }
            } catch (RuntimeException exception) {
                diagnostics.add(error(
                        "constraint_provider_failed",
                        "Constraint provider " + provider.id() + " failed: " + exception.getMessage(),
                        contextLocation(context)));
            }
        }
    }

    private static String contextLocation(ConstraintContext context) {
        return context.maybeNode()
                .map(node -> "module:" + context.module().id() + "/node:" + node.id())
                .orElse("module:" + context.module().id());
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
