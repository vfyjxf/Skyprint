package dev.vfyjxf.skyprint.neoforge.client;

import net.minecraft.client.multiplayer.ClientLevel;

import java.util.Objects;
import java.util.Optional;

public record ClientPreviewTarget(Optional<ClientLevel> level) {
    public ClientPreviewTarget {
        level = level == null ? Optional.empty() : level;
    }

    public static ClientPreviewTarget empty() {
        return new ClientPreviewTarget(Optional.empty());
    }

    public static ClientPreviewTarget forLevel(ClientLevel level) {
        return new ClientPreviewTarget(Optional.of(Objects.requireNonNull(level, "level")));
    }
}
