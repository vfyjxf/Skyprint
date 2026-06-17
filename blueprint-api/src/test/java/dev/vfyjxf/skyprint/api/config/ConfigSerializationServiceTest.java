package dev.vfyjxf.skyprint.api.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.math.Mirror;
import dev.vfyjxf.skyprint.core.math.Rotation;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

final class ConfigSerializationServiceTest {
    private static final ResourceKey blockKey = ResourceKey.parse("blueprint:block");

    @Test
    void normalizesTransformsAndValidatesConfigThroughSerializer() {
        ConfigSerializationService service = new ConfigSerializationService(List.of(new BlockConfigSerializer()));
        BlueprintData raw = BlueprintData.object(Map.of("block", BlueprintData.string("minecraft:stone")));

        ConfigSerializationResult normalized = service.normalize(blockKey, 1, raw);
        ConfigSerializationResult transformed = service.transform(
                blockKey,
                1,
                normalized.config(),
                new Transform(new Vec3i(1, 2, 3), Rotation.none, Mirror.none));
        ConfigSerializationResult validated = service.validate(blockKey, 1, transformed.config());

        assertFalse(normalized.hasErrors());
        assertEquals("minecraft:stone", normalized.config().required("block").asText());
        assertEquals(1, transformed.config().required("offsetX").asInt());
        assertFalse(validated.hasErrors());
    }

    @Test
    void reportsMissingSerializerAndSerializerFailures() {
        ConfigSerializationService missing = new ConfigSerializationService(List.of());
        ConfigSerializationService failing = new ConfigSerializationService(List.of(new ThrowingSerializer()));
        ConfigSerializationService nulling = new ConfigSerializationService(List.of(new NullingSerializer()));

        assertEquals("missing_config_serializer", missing.normalize(blockKey, 1, BlueprintData.emptyObject())
                .diagnostics().diagnostics().getFirst().code());
        assertEquals("config_serializer_failed", failing.normalize(blockKey, 1, BlueprintData.emptyObject())
                .diagnostics().diagnostics().getFirst().code());
        assertEquals("config_serializer_failed", nulling.normalize(blockKey, 1, BlueprintData.emptyObject())
                .diagnostics().diagnostics().getFirst().code());
        assertEquals("config_serializer_failed", nulling.validate(blockKey, 1, BlueprintData.emptyObject())
                .diagnostics().diagnostics().getFirst().code());
    }

    @Test
    void validationErrorsAreReturnedWithoutThrowing() {
        ConfigSerializationService service = new ConfigSerializationService(List.of(new BlockConfigSerializer()));

        ConfigSerializationResult result = service.validate(blockKey, 1, BlueprintData.emptyObject());

        assertTrue(result.hasErrors());
        assertEquals("missing_block", result.diagnostics().diagnostics().getFirst().code());
    }

    @Test
    void exposesImmutableSerializersAndResultDiagnostics() {
        ConfigSerializationService service = new ConfigSerializationService(List.of(new BlockConfigSerializer()));
        ValidationReport diagnostics = ValidationReport.empty();
        diagnostics.add(new Diagnostic(DiagnosticSeverity.warning, "first", "First", "config"));
        ConfigSerializationResult result = new ConfigSerializationResult(BlueprintData.emptyObject(), diagnostics);
        diagnostics.add(new Diagnostic(DiagnosticSeverity.error, "later", "Later", "config"));

        assertThrows(UnsupportedOperationException.class, () -> service.serializers().add(new BlockConfigSerializer()));
        assertEquals(List.of("first"), result.diagnostics().diagnostics().stream().map(Diagnostic::code).toList());
        assertThrows(UnsupportedOperationException.class, () -> result.diagnostics().diagnostics().add(
                new Diagnostic(DiagnosticSeverity.info, "x", "x", "x")));
    }

    @Test
    void rejectsInvalidInputs() {
        ConfigSerializer serializer = new BlockConfigSerializer();
        ConfigSerializationService service = new ConfigSerializationService(List.of(serializer));

        assertThrows(NullPointerException.class, () -> new ConfigSerializationService(null));
        assertThrows(NullPointerException.class,
                () -> new ConfigSerializationService(Arrays.asList(serializer, null)));
        assertThrows(NullPointerException.class, () -> service.serializer(null, 1));
        assertThrows(IllegalArgumentException.class, () -> service.serializer(blockKey, 0));
        assertThrows(NullPointerException.class, () -> service.normalize(blockKey, 1, null));
        assertThrows(NullPointerException.class,
                () -> service.transform(blockKey, 1, BlueprintData.emptyObject(), null));
        assertThrows(NullPointerException.class, () -> new ConfigSerializationResult(null, ValidationReport.empty()));
        assertThrows(NullPointerException.class,
                () -> new ConfigSerializationResult(BlueprintData.emptyObject(), null));
    }

    private static class BlockConfigSerializer implements ConfigSerializer {
        @Override
        public ResourceKey nodeType() {
            return blockKey;
        }

        @Override
        public int schemaVersion() {
            return 1;
        }

        @Override
        public BlueprintData normalize(BlueprintData config) {
            return BlueprintData.object(Map.of(
                    "block", config.required("block"),
                    "offsetX", BlueprintData.integer(0)));
        }

        @Override
        public BlueprintData transform(BlueprintData config, Transform transform) {
            return BlueprintData.object(Map.of(
                    "block", config.required("block"),
                    "offsetX", BlueprintData.integer(transform.translation().x())));
        }

        @Override
        public ValidationReport validate(BlueprintData config) {
            ValidationReport report = ValidationReport.empty();
            try {
                config.required("block");
            } catch (IllegalArgumentException exception) {
                report.add(new Diagnostic(DiagnosticSeverity.error, "missing_block", "Missing block", "field:block"));
            }
            return report;
        }
    }

    private static final class ThrowingSerializer extends BlockConfigSerializer {
        @Override
        public BlueprintData normalize(BlueprintData config) {
            throw new IllegalStateException("normalize failed");
        }
    }

    private static final class NullingSerializer extends BlockConfigSerializer {
        @Override
        public BlueprintData normalize(BlueprintData config) {
            return null;
        }

        @Override
        public ValidationReport validate(BlueprintData config) {
            return null;
        }
    }
}
