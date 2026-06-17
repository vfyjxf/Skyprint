package dev.vfyjxf.skyprint.neoforge.placement;

import java.util.Optional;

public interface NeoForgeConstructionSourceResolver {
    Optional<NeoForgeConstructionSource> resolveConstructionSource(NeoForgeConstructionRequest request);

    Optional<NeoForgeConstructionSource> resolveConfigurationSource(NeoForgeConfigurationRequest request);
}
