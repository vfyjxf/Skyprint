package dev.vfyjxf.skyprint.api.config;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

public interface ConfigSerializer {
    ResourceKey nodeType();

    int schemaVersion();

    BlueprintData normalize(BlueprintData config);

    BlueprintData transform(BlueprintData config, Transform transform);

    ValidationReport validate(BlueprintData config);
}
