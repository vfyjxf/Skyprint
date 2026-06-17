package dev.vfyjxf.skyprint.neoforge.client;

public enum BlueprintControlMode {
    blueprintCursor("Planning camera"), player("Player");

    private final String displayName;

    BlueprintControlMode(String displayName) {
        this.displayName = displayName;
    }

    public BlueprintControlMode next() {
        return switch (this) {
            case blueprintCursor -> player;
            case player -> blueprintCursor;
        };
    }

    public String displayName() {
        return displayName;
    }
}
