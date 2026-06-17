package dev.vfyjxf.skyprint.core.storage;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;
import java.util.Map;
import java.util.function.UnaryOperator;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

final class BlueprintStorageTest {
    @TempDir
    Path tempDir;

    @Test
    void writesManifestModuleAndNodePartitionThenReadsDocument() throws IOException {
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:crusher_line"),
                "Crusher Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1"));
        Path target = tempDir.resolve("crusher_line.fblueprint");

        BlueprintStorage.write(document, target);

        assertTrue(Files.size(target) > 0);
        BlueprintManifest manifest = BlueprintStorage.readManifest(target);
        assertEquals(ResourceKey.parse("blueprint:crusher_line"), manifest.id());
        assertEquals(List.of("root"), manifest.moduleIds());
        assertEquals(Map.of("blueprint:block", "1"), manifest.adapterVersions());

        BlueprintDocument loaded = BlueprintStorage.read(target);
        assertEquals("Crusher Line", loaded.name());
        assertEquals(1, loaded.modules().size());

        try (ZipFile zip = new ZipFile(target.toFile())) {
            assertNotNull(zip.getEntry("manifest.json"));
            assertNotNull(zip.getEntry("modules/root/module.json"));
            assertNotNull(zip.getEntry("modules/root/nodes/0_0_0.bin"));
        }
    }

    @Test
    void documentJsonRoundTripsWithoutZipContainer() {
        BlueprintDocument document = documentWithModule("root");

        BlueprintDocument decoded = BlueprintStorage.fromJson(BlueprintStorage.toJson(document));

        assertEquals(document.id(), decoded.id());
        assertEquals(document.name(), decoded.name());
        assertEquals(document.modules().getFirst().id(), decoded.modules().getFirst().id());
        assertEquals(document.adapterVersions(), decoded.adapterVersions());
    }

    @Test
    void documentJsonRejectsUnsupportedFormat() {
        String json = """
                {
                  "id": "blueprint:future",
                  "name": "Future",
                  "formatVersion": "999",
                  "createdMinecraftVersion": "1.21.1",
                  "createdModVersion": "0.1.0",
                  "modules": [],
                  "adapterVersions": {}
                }
                """;

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> BlueprintStorage.fromJson(json));

        assertEquals("Invalid blueprint document JSON", exception.getMessage());
    }

    @Test
    void readsManifestWithoutModuleEntries() throws IOException {
        BlueprintDocument document = documentWithModule("root");
        Path target = tempDir.resolve("manifest_only.fblueprint");
        Path manifestOnly = tempDir.resolve("manifest_only_no_modules.fblueprint");

        BlueprintStorage.write(document, target);
        try (ZipFile source = new ZipFile(target.toFile());
                ZipOutputStream targetZip = new ZipOutputStream(Files.newOutputStream(manifestOnly))) {
            targetZip.putNextEntry(new ZipEntry("manifest.json"));
            try (var manifestStream = source.getInputStream(source.getEntry("manifest.json"))) {
                manifestStream.transferTo(targetZip);
            }
            targetZip.closeEntry();
        }

        BlueprintManifest manifest = BlueprintStorage.readManifest(manifestOnly);

        assertEquals(ResourceKey.parse("blueprint:crusher_line"), manifest.id());
        assertEquals(List.of("root"), manifest.moduleIds());
    }

    @Test
    void readRejectsUnsupportedFormatVersion() throws IOException {
        Path source = tempDir.resolve("source.fblueprint");
        Path future = tempDir.resolve("future.fblueprint");
        BlueprintStorage.write(documentWithModule("root"), source);
        String manifest = """
                {
                  "id": "blueprint:future",
                  "name": "Future",
                  "formatVersion": "999",
                  "createdMinecraftVersion": "1.21.1",
                  "createdModVersion": "0.1.0",
                  "moduleIds": ["root"],
                  "adapterVersions": {}
                }
                """;
        copyZipReplacingManifest(source, future, manifest);

        IOException exception = assertThrows(IOException.class, () -> BlueprintStorage.read(future));

        assertEquals("Unsupported blueprint format version: 999", exception.getMessage());
    }

    @Test
    void writeRejectsUnsupportedFormatVersionBeforeCreatingArchive() {
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:future"),
                "Future",
                "999",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of())),
                Map.of());
        Path target = tempDir.resolve("future.fblueprint");

        IOException exception = assertThrows(IOException.class, () -> BlueprintStorage.write(document, target));

        assertEquals("Unsupported blueprint format version: 999", exception.getMessage());
        assertTrue(Files.notExists(target));
    }

    @Test
    void readRejectsMissingModuleEntryNamedByManifest() throws IOException {
        Path source = tempDir.resolve("source.fblueprint");
        Path missingModule = tempDir.resolve("missing_module.fblueprint");
        BlueprintStorage.write(documentWithModule("root"), source);
        copyZip(source, missingModule, entry -> entry.equals("modules/root/module.json") ? null : entry);

        IOException exception = assertThrows(IOException.class, () -> BlueprintStorage.read(missingModule));

        assertEquals("Missing blueprint ZIP entry: modules/root/module.json", exception.getMessage());
    }

    @Test
    void readRejectsModuleEntryWhoseModuleIdDoesNotMatchManifest() throws IOException {
        Path source = tempDir.resolve("source.fblueprint");
        Path mismatch = tempDir.resolve("mismatch.fblueprint");
        BlueprintStorage.write(documentWithModule("root"), source);
        String replacementModule = """
                {
                  "id": "other",
                  "name": "Other",
                  "nodes": [],
                  "ports": [],
                  "instances": [],
                  "parameters": {}
                }
                """;
        copyZipReplacingEntry(source, mismatch, "modules/root/module.json", replacementModule);

        IOException exception = assertThrows(IOException.class, () -> BlueprintStorage.read(mismatch));

        assertEquals(
                "Module entry modules/root/module.json contains module id other instead of root",
                exception.getMessage());
    }

    @Test
    void readRejectsInvalidModuleJsonWithClearMessage() throws IOException {
        Path source = tempDir.resolve("source.fblueprint");
        Path invalid = tempDir.resolve("invalid_module.fblueprint");
        BlueprintStorage.write(documentWithModule("root"), source);
        copyZipReplacingEntry(source, invalid, "modules/root/module.json", "{");

        IOException exception = assertThrows(IOException.class, () -> BlueprintStorage.read(invalid));

        assertEquals("Invalid blueprint module entry modules/root/module.json", exception.getMessage());
    }

    @Test
    void readRejectsManifestWithDuplicateModuleIds() throws IOException {
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:duplicate_manifest"),
                "Duplicate Manifest",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(
                        new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of()),
                        new BlueprintModule("other", "Other", List.of(), List.of(), List.of(), Map.of())),
                Map.of());
        Path source = tempDir.resolve("duplicate_manifest_source.fblueprint");
        Path duplicateManifest = tempDir.resolve("duplicate_manifest.fblueprint");
        BlueprintStorage.write(document, source);
        String manifest = """
                {
                  "id": "blueprint:duplicate_manifest",
                  "name": "Duplicate Manifest",
                  "formatVersion": "1",
                  "createdMinecraftVersion": "1.21.1",
                  "createdModVersion": "0.1.0",
                  "moduleIds": ["root", "root"],
                  "adapterVersions": {}
                }
                """;
        copyZipReplacingManifest(source, duplicateManifest, manifest);

        IOException exception = assertThrows(
                IOException.class,
                () -> BlueprintStorage.readManifest(duplicateManifest));

        assertEquals("Invalid blueprint manifest: Duplicate module id: root", exception.getMessage());
    }

    @Test
    void writeRejectsDuplicateModuleIdsBeforeCreatingArchive() {
        BlueprintDocument document = new BlueprintDocument(
                ResourceKey.parse("blueprint:duplicate_modules"),
                "Duplicate Modules",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(
                        new BlueprintModule("root", "Root", List.of(), List.of(), List.of(), Map.of()),
                        new BlueprintModule("root", "Root Copy", List.of(), List.of(), List.of(), Map.of())),
                Map.of());
        Path target = tempDir.resolve("duplicate_modules.fblueprint");

        IllegalArgumentException exception = assertThrows(
                IllegalArgumentException.class,
                () -> BlueprintStorage.write(document, target));

        assertEquals("Duplicate module id: root", exception.getMessage());
        assertTrue(Files.notExists(target));
    }

    @Test
    void encodesModuleIdsInZipPaths() throws IOException {
        BlueprintDocument document = documentWithModule("../line module");
        Path target = tempDir.resolve("encoded_module.fblueprint");

        BlueprintStorage.write(document, target);

        BlueprintDocument loaded = BlueprintStorage.read(target);
        assertEquals("../line module", loaded.modules().getFirst().id());
        try (ZipFile zip = new ZipFile(target.toFile())) {
            assertNotNull(zip.getEntry("modules/%2E%2E%2Fline%20module/module.json"));
            assertNotNull(zip.getEntry("modules/%2E%2E%2Fline%20module/nodes/0_0_0.bin"));
        }
    }

    @Test
    void encodesDotOnlyModuleIdsInZipPaths() throws IOException {
        BlueprintDocument document = documentWithModule("..");
        Path target = tempDir.resolve("dot_module.fblueprint");

        BlueprintStorage.write(document, target);

        BlueprintDocument loaded = BlueprintStorage.read(target);
        assertEquals("..", loaded.modules().getFirst().id());
        try (ZipFile zip = new ZipFile(target.toFile())) {
            assertNotNull(zip.getEntry("modules/%2E%2E/module.json"));
            assertNotNull(zip.getEntry("modules/%2E%2E/nodes/0_0_0.bin"));
            assertNull(zip.getEntry("modules/../module.json"));
        }
    }

    private static BlueprintDocument documentWithModule(String moduleId) {
        return new BlueprintDocument(
                ResourceKey.parse("blueprint:crusher_line"),
                "Crusher Line",
                "1",
                "1.21.1",
                "0.1.0",
                List.of(new BlueprintModule(moduleId, "Root", List.of(), List.of(), List.of(), Map.of())),
                Map.of("blueprint:block", "1"));
    }

    private static void copyZip(Path source, Path target, UnaryOperator<String> entryNameMapper) throws IOException {
        try (ZipFile sourceZip = new ZipFile(source.toFile());
                ZipOutputStream targetZip = new ZipOutputStream(Files.newOutputStream(target))) {
            var entries = sourceZip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry sourceEntry = entries.nextElement();
                String targetName = entryNameMapper.apply(sourceEntry.getName());
                if (targetName == null) {
                    continue;
                }
                targetZip.putNextEntry(new ZipEntry(targetName));
                try (var stream = sourceZip.getInputStream(sourceEntry)) {
                    stream.transferTo(targetZip);
                }
                targetZip.closeEntry();
            }
        }
    }

    private static void copyZipReplacingManifest(Path source, Path target, String manifest) throws IOException {
        copyZipReplacingEntry(source, target, "manifest.json", manifest);
    }

    private static void copyZipReplacingEntry(
            Path source,
            Path target,
            String replacedEntry,
            String replacement) throws IOException {
        copyZip(source, target, name -> name.equals(replacedEntry) ? null : name);
        Path temp = Files.createTempFile(target.getParent(), "manifest-replace-", ".fblueprint");
        Files.move(target, temp, StandardCopyOption.REPLACE_EXISTING);
        try (ZipFile sourceZip = new ZipFile(temp.toFile());
                ZipOutputStream targetZip = new ZipOutputStream(Files.newOutputStream(target))) {
            targetZip.putNextEntry(new ZipEntry(replacedEntry));
            targetZip.write(replacement.getBytes(UTF_8));
            targetZip.closeEntry();
            var entries = sourceZip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry entry = entries.nextElement();
                targetZip.putNextEntry(new ZipEntry(entry.getName()));
                try (var stream = sourceZip.getInputStream(entry)) {
                    stream.transferTo(targetZip);
                }
                targetZip.closeEntry();
            }
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
