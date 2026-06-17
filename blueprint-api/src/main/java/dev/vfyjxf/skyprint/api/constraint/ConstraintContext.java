package dev.vfyjxf.skyprint.api.constraint;

import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;

import java.util.Objects;
import java.util.Optional;

public record ConstraintContext(
        BlueprintDocument document,
        BlueprintModule module,
        BlueprintNode node) {
    public ConstraintContext {
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(module, "module");
    }

    public static ConstraintContext module(BlueprintDocument document, BlueprintModule module) {
        return new ConstraintContext(document, module, null);
    }

    public static ConstraintContext node(BlueprintDocument document, BlueprintModule module, BlueprintNode node) {
        return new ConstraintContext(document, module, Objects.requireNonNull(node, "node"));
    }

    public Optional<BlueprintNode> maybeNode() {
        return Optional.ofNullable(node);
    }
}
