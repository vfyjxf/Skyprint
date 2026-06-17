package dev.vfyjxf.skyprint.api.adapter;

import dev.vfyjxf.skyprint.api.preview.PreviewContext;
import dev.vfyjxf.skyprint.api.preview.PreviewResult;
import dev.vfyjxf.skyprint.core.id.ResourceKey;

public interface PreviewAdapter<C> {
    ResourceKey nodeType();

    boolean supports(PreviewContext<C> context);

    PreviewResult preview(PreviewContext<C> context);
}
