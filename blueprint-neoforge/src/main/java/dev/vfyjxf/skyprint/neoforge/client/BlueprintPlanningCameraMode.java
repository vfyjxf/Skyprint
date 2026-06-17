package dev.vfyjxf.skyprint.neoforge.client;

public enum BlueprintPlanningCameraMode {
    factory("Factory"), freeFlight("Free flight");

    private final String displayName;

    BlueprintPlanningCameraMode(String displayName) {
        this.displayName = displayName;
    }

    public BlueprintPlanningCameraMode next() {
        return switch (this) {
            case factory -> freeFlight;
            case freeFlight -> factory;
        };
    }

    public String displayName() {
        return displayName;
    }
}
