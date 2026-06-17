package dev.vfyjxf.skyprint.core.storage;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public record BlueprintManifest(
        ResourceKey id,
        String name,
        String formatVersion,
        String createdMinecraftVersion,
        String createdModVersion,
        List<String> moduleIds,
        Map<String, String> adapterVersions) {
    public BlueprintManifest {
        Objects.requireNonNull(id, "id");
        name = name == null || name.isBlank() ? id.toString() : name;
        formatVersion = formatVersion == null || formatVersion.isBlank() ? "1" : formatVersion;
        createdMinecraftVersion = createdMinecraftVersion == null ? "unknown" : createdMinecraftVersion;
        createdModVersion = createdModVersion == null ? "unknown" : createdModVersion;
        moduleIds = copyModuleIds(moduleIds);
        adapterVersions = Map.copyOf(adapterVersions == null ? Map.of() : adapterVersions);
    }

    private static List<String> copyModuleIds(List<String> moduleIds) {
        List<String> copy = List.copyOf(moduleIds == null ? List.of() : moduleIds);
        Set<String> seen = new HashSet<>();
        for (String moduleId : copy) {
            if (moduleId.isBlank()) {
                throw new IllegalArgumentException("Module id must not be blank");
            }
            if (!seen.add(moduleId)) {
                throw new IllegalArgumentException("Duplicate module id: " + moduleId);
            }
        }
        return copy;
    }
}
