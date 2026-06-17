package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.core.data.BlueprintData;

import java.util.Map;
import java.util.Objects;

public record NeoForgeConstructionResult(
        boolean successful,
        boolean applied,
        String failureCode,
        String failureMessage,
        Map<String, BlueprintData> metadata) {
    public NeoForgeConstructionResult {
        metadata = Map.copyOf(metadata == null ? Map.of() : metadata);
        if (successful) {
            failureCode = "";
            failureMessage = "";
        } else {
            Objects.requireNonNull(failureCode, "failureCode");
            Objects.requireNonNull(failureMessage, "failureMessage");
        }
    }

    public static NeoForgeConstructionResult built() {
        return built(Map.of());
    }

    public static NeoForgeConstructionResult built(Map<String, BlueprintData> metadata) {
        return new NeoForgeConstructionResult(true, true, "", "", metadata);
    }

    public static NeoForgeConstructionResult skipped(Map<String, BlueprintData> metadata) {
        return new NeoForgeConstructionResult(true, false, "", "", metadata);
    }

    public static NeoForgeConstructionResult rejected(String code, String message) {
        return new NeoForgeConstructionResult(false, false, code, message, Map.of());
    }

    public static NeoForgeConstructionResult rejected(
            String code,
            String message,
            Map<String, BlueprintData> metadata) {
        return new NeoForgeConstructionResult(false, false, code, message, metadata);
    }
}
