package dev.vfyjxf.skyprint.core.interaction;

import dev.vfyjxf.skyprint.core.model.BlueprintDocument;

public interface SelectionCaptureService {
    BlueprintDocument capture(SelectionBox selection, ClipboardMode mode);
}
