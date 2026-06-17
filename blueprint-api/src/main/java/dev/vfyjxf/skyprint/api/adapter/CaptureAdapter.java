package dev.vfyjxf.skyprint.api.adapter;

import dev.vfyjxf.skyprint.api.capture.CaptureContext;
import dev.vfyjxf.skyprint.api.capture.CaptureResult;
import dev.vfyjxf.skyprint.core.id.ResourceKey;

public interface CaptureAdapter<C> {
    ResourceKey captureType();

    boolean supports(CaptureContext<C> context);

    CaptureResult capture(CaptureContext<C> context);
}
