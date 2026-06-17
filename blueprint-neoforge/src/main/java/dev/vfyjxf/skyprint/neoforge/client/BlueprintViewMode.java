package dev.vfyjxf.skyprint.neoforge.client;

public enum BlueprintViewMode {
    planning("Planning"), followPlayer("Follow player"), vanilla("Vanilla");

    private final String displayName;

    BlueprintViewMode(String displayName) {
        this.displayName = displayName;
    }

    public BlueprintViewMode next() {
        return switch (this) {
            case planning -> followPlayer;
            case followPlayer -> vanilla;
            case vanilla -> planning;
        };
    }

    public boolean usesCameraOverride() {
        return this != vanilla;
    }

    public String displayName() {
        return displayName;
    }
}
