package dev.vfyjxf.skyprint.api.constraint;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

public interface ConstraintProvider {
    ResourceKey id();

    boolean supports(ConstraintContext context);

    ValidationReport validate(ConstraintContext context);
}
