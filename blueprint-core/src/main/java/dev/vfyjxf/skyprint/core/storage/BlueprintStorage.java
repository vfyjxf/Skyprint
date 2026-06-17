package dev.vfyjxf.skyprint.core.storage;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import com.google.gson.TypeAdapter;
import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonWriter;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.OutputStreamWriter;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

public final class BlueprintStorage {
    private static final String manifestEntry = "manifest.json";
    private static final String supportedFormatVersion = "1";
    private static final String modulesDirectory = "modules/";
    private static final String moduleEntryName = "/module.json";
    private static final String initialNodePartitionName = "/nodes/0_0_0.bin";
    private static final byte[] emptyNodePartition = new byte[0];
    private static final Gson gson = createGson();

    private BlueprintStorage() {
    }

    public static void write(BlueprintDocument document, Path target) throws IOException {
        Objects.requireNonNull(document, "document");
        Objects.requireNonNull(target, "target");
        validateSupportedFormatVersion(document.formatVersion());
        validateUniqueModuleIds(document.modules().stream().map(BlueprintModule::id).toList());
        Path absoluteTarget = target.toAbsolutePath();
        Path parent = absoluteTarget.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }
        Path tempFile = createTempFile(absoluteTarget);
        boolean completed = false;
        try {
            try (OutputStream fileStream = new BufferedOutputStream(Files.newOutputStream(tempFile));
                    ZipOutputStream zip = new ZipOutputStream(fileStream, StandardCharsets.UTF_8)) {
                writeJsonEntry(zip, manifestEntry, manifestFor(document));
                Set<String> entryNames = new HashSet<>();
                entryNames.add(manifestEntry);
                for (BlueprintModule module : document.modules()) {
                    String moduleDirectory = moduleDirectory(module.id());
                    writeUniqueJsonEntry(zip, entryNames, moduleDirectory + moduleEntryName, module);
                    writeUniqueBinaryEntry(zip, entryNames, moduleDirectory + initialNodePartitionName,
                            emptyNodePartition);
                }
            }
            moveIntoPlace(tempFile, absoluteTarget);
            completed = true;
        } finally {
            if (!completed) {
                Files.deleteIfExists(tempFile);
            }
        }
    }

    public static BlueprintManifest readManifest(Path source) throws IOException {
        Objects.requireNonNull(source, "source");
        byte[] manifest = readRequiredEntry(source, manifestEntry);
        BlueprintManifest blueprintManifest;
        try {
            blueprintManifest = readJson(manifest, BlueprintManifest.class);
        } catch (RuntimeException exception) {
            Throwable cause = rootCause(exception);
            String message = cause == null ? exception.getMessage() : cause.getMessage();
            throw new IOException("Invalid blueprint manifest: " + message, exception);
        }
        validateSupportedFormatVersion(blueprintManifest.formatVersion());
        return blueprintManifest;
    }

    public static BlueprintDocument read(Path source) throws IOException {
        Objects.requireNonNull(source, "source");
        BlueprintManifest manifest = readManifest(source);
        List<BlueprintModule> modules = new ArrayList<>();
        for (String moduleId : manifest.moduleIds()) {
            String moduleEntry = moduleDirectory(moduleId) + moduleEntryName;
            BlueprintModule module;
            try {
                module = readJson(readRequiredEntry(source, moduleEntry), BlueprintModule.class);
            } catch (RuntimeException exception) {
                throw new IOException("Invalid blueprint module entry " + moduleEntry, exception);
            }
            if (!module.id().equals(moduleId)) {
                throw new IOException(
                        "Module entry " + moduleEntry + " contains module id " + module.id() + " instead of "
                                + moduleId);
            }
            modules.add(module);
        }
        return new BlueprintDocument(
                manifest.id(),
                manifest.name(),
                manifest.formatVersion(),
                manifest.createdMinecraftVersion(),
                manifest.createdModVersion(),
                modules,
                manifest.adapterVersions());
    }

    public static String toJson(BlueprintDocument document) {
        Objects.requireNonNull(document, "document");
        validateUniqueModuleIds(document.modules().stream().map(BlueprintModule::id).toList());
        try {
            ByteArrayOutputStream output = new ByteArrayOutputStream();
            writeJson(output, document);
            return output.toString(StandardCharsets.UTF_8);
        } catch (IOException exception) {
            throw new IllegalStateException("Unable to write blueprint document JSON", exception);
        }
    }

    public static BlueprintDocument fromJson(String json) {
        Objects.requireNonNull(json, "json");
        BlueprintDocument document;
        try {
            document = readJson(json.getBytes(StandardCharsets.UTF_8), BlueprintDocument.class);
            validateSupportedFormatVersion(document.formatVersion());
            validateUniqueModuleIds(document.modules().stream().map(BlueprintModule::id).toList());
        } catch (IOException | RuntimeException exception) {
            throw new IllegalArgumentException("Invalid blueprint document JSON", exception);
        }
        return document;
    }

    private static BlueprintManifest manifestFor(BlueprintDocument document) {
        return new BlueprintManifest(
                document.id(),
                document.name(),
                document.formatVersion(),
                document.createdMinecraftVersion(),
                document.createdModVersion(),
                document.modules().stream().map(BlueprintModule::id).toList(),
                document.adapterVersions());
    }

    private static void validateSupportedFormatVersion(String formatVersion) throws IOException {
        if (!supportedFormatVersion.equals(formatVersion)) {
            throw new IOException("Unsupported blueprint format version: " + formatVersion);
        }
    }

    private static void validateUniqueModuleIds(List<String> moduleIds) {
        Set<String> seen = new HashSet<>();
        for (String moduleId : moduleIds) {
            if (!seen.add(moduleId)) {
                throw new IllegalArgumentException("Duplicate module id: " + moduleId);
            }
        }
    }

    private static Path createTempFile(Path target) throws IOException {
        Path parent = target.getParent();
        if (parent == null) {
            return Files.createTempFile("blueprint-", ".fblueprint.tmp");
        }
        return Files.createTempFile(parent, target.getFileName() + "-", ".tmp");
    }

    private static void writeUniqueJsonEntry(
            ZipOutputStream zip,
            Set<String> entryNames,
            String entryName,
            Object value) throws IOException {
        if (!entryNames.add(entryName)) {
            throw new IllegalArgumentException("Duplicate ZIP entry: " + entryName);
        }
        writeJsonEntry(zip, entryName, value);
    }

    private static void writeJsonEntry(ZipOutputStream zip, String entryName, Object value) throws IOException {
        ZipEntry entry = new ZipEntry(entryName);
        zip.putNextEntry(entry);
        writeJson(zip, value);
        zip.closeEntry();
    }

    private static void writeUniqueBinaryEntry(
            ZipOutputStream zip,
            Set<String> entryNames,
            String entryName,
            byte[] bytes) throws IOException {
        if (!entryNames.add(entryName)) {
            throw new IllegalArgumentException("Duplicate ZIP entry: " + entryName);
        }
        zip.putNextEntry(new ZipEntry(entryName));
        zip.write(bytes);
        zip.closeEntry();
    }

    private static byte[] readRequiredEntry(Path source, String entryName) throws IOException {
        try (InputStream fileStream = new BufferedInputStream(Files.newInputStream(source));
                ZipInputStream zip = new ZipInputStream(fileStream, StandardCharsets.UTF_8)) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                if (!entry.isDirectory() && entryName.equals(entry.getName())) {
                    return readAll(zip);
                }
            }
        }
        throw new IOException("Missing blueprint ZIP entry: " + entryName);
    }

    private static byte[] readAll(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        input.transferTo(output);
        return output.toByteArray();
    }

    private static void moveIntoPlace(Path tempFile, Path target) throws IOException {
        try {
            Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(tempFile, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String moduleDirectory(String moduleId) {
        if (moduleId == null || moduleId.isBlank()) {
            throw new IllegalArgumentException("Module id must not be blank");
        }
        return modulesDirectory + encodePathSegment(moduleId);
    }

    private static String encodePathSegment(String value) {
        StringBuilder encoded = new StringBuilder();
        for (byte valueByte : value.getBytes(StandardCharsets.UTF_8)) {
            int unsigned = Byte.toUnsignedInt(valueByte);
            if (isSafePathSegmentByte(unsigned)) {
                encoded.append((char) unsigned);
            } else {
                encoded.append('%');
                encoded.append(Character.toUpperCase(Character.forDigit(unsigned >>> 4, 16)));
                encoded.append(Character.toUpperCase(Character.forDigit(unsigned & 0xF, 16)));
            }
        }
        return encoded.toString();
    }

    private static boolean isSafePathSegmentByte(int value) {
        return value >= 'a' && value <= 'z'
                || value >= 'A' && value <= 'Z'
                || value >= '0' && value <= '9'
                || value == '_'
                || value == '-';
    }

    private static Gson createGson() {
        return new GsonBuilder()
                .disableHtmlEscaping()
                .registerTypeAdapter(ResourceKey.class, new ResourceKeyAdapter())
                .registerTypeAdapter(BlueprintData.class, new BlueprintDataAdapter())
                .create();
    }

    private static <T> T readJson(byte[] bytes, Class<T> type) {
        try (Reader reader = new InputStreamReader(new ByteArrayInputStream(bytes), StandardCharsets.UTF_8)) {
            T value = gson.fromJson(reader, type);
            if (value == null) {
                throw new JsonParseException("JSON value is null");
            }
            return value;
        } catch (IOException exception) {
            throw new JsonParseException("Unable to read JSON", exception);
        }
    }

    private static void writeJson(OutputStream output, Object value) throws IOException {
        Writer writer = new OutputStreamWriter(output, StandardCharsets.UTF_8);
        gson.toJson(value, value.getClass(), writer);
        writer.flush();
    }

    private static Throwable rootCause(Throwable throwable) {
        Throwable current = throwable;
        while (current.getCause() != null) {
            current = current.getCause();
        }
        return current;
    }

    private static final class ResourceKeyAdapter extends TypeAdapter<ResourceKey> {
        @Override
        public void write(JsonWriter writer, ResourceKey value) throws IOException {
            writer.value(value.toString());
        }

        @Override
        public ResourceKey read(JsonReader reader) throws IOException {
            return ResourceKey.parse(reader.nextString());
        }
    }

    private static final class BlueprintDataAdapter extends TypeAdapter<BlueprintData> {
        private static final Gson jsonElementGson = new GsonBuilder().disableHtmlEscaping().create();

        @Override
        public void write(JsonWriter writer, BlueprintData value) throws IOException {
            jsonElementGson.toJson(value.node(), writer);
        }

        @Override
        public BlueprintData read(JsonReader reader) {
            JsonElement element = JsonParser.parseReader(reader);
            return new BlueprintData(element);
        }
    }
}
