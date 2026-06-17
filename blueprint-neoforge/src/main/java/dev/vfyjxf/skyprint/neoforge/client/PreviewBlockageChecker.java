package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.placement.PlacementStep;

@FunctionalInterface
public interface PreviewBlockageChecker {
    PreviewBlockageChecker none = step -> false;

    boolean isBlocked(PlacementStep step);
}
