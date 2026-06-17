package dev.vfyjxf.skyprint.core.model;

import dev.vfyjxf.skyprint.core.id.ResourceKey;

import java.util.List;
import java.util.Map;

public record BlueprintDocument(
        ResourceKey id,
        String name,
        String formatVersion,
        String createdMinecraftVersion,
        String createdModVersion,
        List<BlueprintModule> modules,
        Map<String, String> adapterVersions) {
    public BlueprintDocument {
        if (id == null) {
            throw new IllegalArgumentException("Document id must not be null");
        }
        name = name == null || name.isBlank() ? id.toString() : name;
        formatVersion = formatVersion == null || formatVersion.isBlank() ? "1" : formatVersion;
        createdMinecraftVersion = createdMinecraftVersion == null ? "unknown" : createdMinecraftVersion;
        createdModVersion = createdModVersion == null ? "unknown" : createdModVersion;
        modules = List.copyOf(modules == null ? List.of() : modules);
        adapterVersions = Map.copyOf(adapterVersions == null ? Map.of() : adapterVersions);
    }

    public BlueprintModule module(String moduleId) {
        return modules.stream()
                .filter(module -> module.id().equals(moduleId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Unknown module: " + moduleId));
    }
}
