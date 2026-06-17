package dev.vfyjxf.skyprint.core.interaction;

public enum PreviewLayerMode {
    allLayers, activeLayerOnly;

    public PreviewLayerMode next() {
        return switch (this) {
            case allLayers -> activeLayerOnly;
            case activeLayerOnly -> allLayers;
        };
    }
}
