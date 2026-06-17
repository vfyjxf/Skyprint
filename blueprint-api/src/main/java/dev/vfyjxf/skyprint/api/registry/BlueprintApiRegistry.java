package dev.vfyjxf.skyprint.api.registry;

import dev.vfyjxf.skyprint.api.adapter.CaptureAdapter;
import dev.vfyjxf.skyprint.api.adapter.PlacementAdapter;
import dev.vfyjxf.skyprint.api.adapter.PreviewAdapter;
import dev.vfyjxf.skyprint.api.config.ConfigSerializationService;
import dev.vfyjxf.skyprint.api.config.ConfigSerializer;
import dev.vfyjxf.skyprint.api.constraint.ConstraintProvider;
import dev.vfyjxf.skyprint.api.constraint.ConstraintValidationService;
import dev.vfyjxf.skyprint.api.material.MaterialResolver;
import dev.vfyjxf.skyprint.api.node.BlueprintNodeType;
import dev.vfyjxf.skyprint.api.policy.PlacementPolicy;
import dev.vfyjxf.skyprint.api.schema.NodeSchema;
import dev.vfyjxf.skyprint.api.schema.NodeSchemaValidationResult;
import dev.vfyjxf.skyprint.api.schema.NodeSchemaValidator;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintModule;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class BlueprintApiRegistry<C> {
    private final Map<ResourceKey, CaptureAdapter<C>> captureAdapters;
    private final Map<ResourceKey, PlacementAdapter<C>> placementAdapters;
    private final Map<ResourceKey, PreviewAdapter<C>> previewAdapters;
    private final Map<ResourceKey, MaterialResolver> materialResolvers;
    private final List<PlacementPolicy<C>> placementPolicies;
    private final Map<ResourceKey, BlueprintNodeType> nodeTypes;
    private final Map<SchemaKey, ConfigSerializer> configSerializers;
    private final Map<ResourceKey, ConstraintProvider> constraintProviders;
    private final Map<ResourceKey, Map<Integer, NodeSchema>> nodeSchemas;
    private final NodeSchemaValidator schemaValidator;

    private BlueprintApiRegistry(Builder<C> builder) {
        captureAdapters = immutableMap(builder.captureAdapters);
        placementAdapters = immutableMap(builder.placementAdapters);
        previewAdapters = immutableMap(builder.previewAdapters);
        materialResolvers = immutableMap(builder.materialResolvers);
        placementPolicies = List.copyOf(builder.placementPolicies);
        nodeTypes = immutableMap(builder.nodeTypes);
        configSerializers = Collections.unmodifiableMap(new LinkedHashMap<>(builder.configSerializers));
        constraintProviders = immutableMap(builder.constraintProviders);
        nodeSchemas = immutableSchemaMap(builder.nodeSchemas);
        schemaValidator = builder.schemaValidator;
    }

    public static <C> Builder<C> builder() {
        return new Builder<>();
    }

    public static <C> BlueprintApiRegistry<C> empty() {
        return BlueprintApiRegistry.<C>builder().build();
    }

    public List<CaptureAdapter<C>> captureAdapters() {
        return List.copyOf(captureAdapters.values());
    }

    public Optional<CaptureAdapter<C>> captureAdapter(ResourceKey captureType) {
        return Optional.ofNullable(captureAdapters.get(Objects.requireNonNull(captureType, "captureType")));
    }

    public List<PlacementAdapter<C>> placementAdapters() {
        return List.copyOf(placementAdapters.values());
    }

    public Optional<PlacementAdapter<C>> placementAdapter(ResourceKey nodeType) {
        return Optional.ofNullable(placementAdapters.get(Objects.requireNonNull(nodeType, "nodeType")));
    }

    public List<PreviewAdapter<C>> previewAdapters() {
        return List.copyOf(previewAdapters.values());
    }

    public Optional<PreviewAdapter<C>> previewAdapter(ResourceKey nodeType) {
        return Optional.ofNullable(previewAdapters.get(Objects.requireNonNull(nodeType, "nodeType")));
    }

    public List<MaterialResolver> materialResolvers() {
        return List.copyOf(materialResolvers.values());
    }

    public Optional<MaterialResolver> materialResolver(ResourceKey nodeType) {
        return Optional.ofNullable(materialResolvers.get(Objects.requireNonNull(nodeType, "nodeType")));
    }

    public List<PlacementPolicy<C>> placementPolicies() {
        return placementPolicies;
    }

    public List<BlueprintNodeType> nodeTypes() {
        return List.copyOf(nodeTypes.values());
    }

    public Optional<BlueprintNodeType> nodeType(ResourceKey nodeType) {
        return Optional.ofNullable(nodeTypes.get(Objects.requireNonNull(nodeType, "nodeType")));
    }

    public List<ConfigSerializer> configSerializers() {
        return List.copyOf(configSerializers.values());
    }

    public Optional<ConfigSerializer> configSerializer(ResourceKey nodeType, int schemaVersion) {
        return Optional.ofNullable(configSerializers.get(new SchemaKey(nodeType, schemaVersion)));
    }

    public ConfigSerializationService configSerializationService() {
        return new ConfigSerializationService(configSerializers());
    }

    public List<ConstraintProvider> constraintProviders() {
        return List.copyOf(constraintProviders.values());
    }

    public Optional<ConstraintProvider> constraintProvider(ResourceKey id) {
        return Optional.ofNullable(constraintProviders.get(Objects.requireNonNull(id, "id")));
    }

    public ConstraintValidationService constraintValidationService() {
        return new ConstraintValidationService(constraintProviders());
    }

    public List<NodeSchema> nodeSchemas() {
        List<NodeSchema> schemas = new ArrayList<>();
        nodeSchemas.values().forEach(versionedSchemas -> schemas.addAll(versionedSchemas.values()));
        return List.copyOf(schemas);
    }

    public List<NodeSchema> nodeSchemas(ResourceKey nodeType) {
        Map<Integer, NodeSchema> schemas = nodeSchemas.get(Objects.requireNonNull(nodeType, "nodeType"));
        if (schemas == null) {
            return List.of();
        }
        return List.copyOf(schemas.values());
    }

    public Optional<NodeSchema> nodeSchema(ResourceKey nodeType, int schemaVersion) {
        if (schemaVersion < 1) {
            throw new IllegalArgumentException("Schema version must be positive");
        }
        Map<Integer, NodeSchema> schemas = nodeSchemas.get(Objects.requireNonNull(nodeType, "nodeType"));
        if (schemas == null) {
            return Optional.empty();
        }
        return Optional.ofNullable(schemas.get(schemaVersion));
    }

    public BlueprintApiCompatibilityResult checkCompatibility(BlueprintDocument document) {
        Objects.requireNonNull(document, "document");
        ValidationReport diagnostics = ValidationReport.empty();
        Map<ResourceKey, Integer> declaredSchemaVersions = declaredSchemaVersions(document, diagnostics);
        for (BlueprintModule module : document.modules()) {
            for (BlueprintNode node : module.nodes()) {
                checkNodeCompatibility(module, node, declaredSchemaVersions, diagnostics);
            }
        }
        return new BlueprintApiCompatibilityResult(diagnostics, declaredSchemaVersions);
    }

    private void checkNodeCompatibility(
            BlueprintModule module,
            BlueprintNode node,
            Map<ResourceKey, Integer> declaredSchemaVersions,
            ValidationReport diagnostics) {
        String nodeLocation = nodeLocation(module, node);
        Integer schemaVersion = declaredSchemaVersions.get(node.nodeType());
        if (schemaVersion == null) {
            diagnostics.add(error(
                    "missing_schema_version",
                    "No schema version declared for node type " + node.nodeType(),
                    nodeLocation));
        } else {
            Optional<NodeSchema> schema = nodeSchema(node.nodeType(), schemaVersion);
            if (schema.isEmpty()) {
                diagnostics.add(error(
                        "missing_node_schema",
                        "No node schema registered for " + node.nodeType() + " version " + schemaVersion,
                        nodeLocation));
            } else {
                NodeSchemaValidationResult schemaResult = schemaValidator.validate(schema.get(), node.config());
                copyNodeDiagnostics(schemaResult.report(), diagnostics, nodeLocation);
            }
        }

        if (!placementAdapters.containsKey(node.nodeType())) {
            diagnostics.add(error(
                    "missing_placement_adapter",
                    "No placement adapter registered for node type " + node.nodeType(),
                    nodeLocation));
        }
        if (!materialResolvers.containsKey(node.nodeType())) {
            diagnostics.add(error(
                    "missing_material_resolver",
                    "No material resolver registered for node type " + node.nodeType(),
                    nodeLocation));
        }
        if (!previewAdapters.containsKey(node.nodeType())) {
            diagnostics.add(warning(
                    "missing_preview_adapter",
                    "No preview adapter registered for node type " + node.nodeType(),
                    nodeLocation));
        }
    }

    private static Map<ResourceKey, Integer> declaredSchemaVersions(
            BlueprintDocument document,
            ValidationReport diagnostics) {
        Map<ResourceKey, Integer> declared = new LinkedHashMap<>();
        for (Map.Entry<String, String> entry : document.adapterVersions().entrySet().stream()
                .sorted(Map.Entry.comparingByKey())
                .toList()) {
            ResourceKey nodeType;
            try {
                nodeType = ResourceKey.parse(entry.getKey());
            } catch (IllegalArgumentException exception) {
                diagnostics.add(error(
                        "invalid_schema_version_key",
                        "Invalid schema version key " + entry.getKey(),
                        "adapterVersions:" + entry.getKey()));
                continue;
            }
            Integer schemaVersion = parseSchemaVersion(entry, diagnostics);
            if (schemaVersion != null) {
                declared.put(nodeType, schemaVersion);
            }
        }
        return Collections.unmodifiableMap(declared);
    }

    private static Integer parseSchemaVersion(Map.Entry<String, String> entry, ValidationReport diagnostics) {
        try {
            int version = Integer.parseInt(entry.getValue());
            if (version < 1) {
                diagnostics.add(error(
                        "invalid_schema_version",
                        "Schema version for " + entry.getKey() + " must be positive",
                        "adapterVersions:" + entry.getKey()));
                return null;
            }
            return version;
        } catch (NumberFormatException exception) {
            diagnostics.add(error(
                    "invalid_schema_version",
                    "Schema version for " + entry.getKey() + " must be an integer",
                    "adapterVersions:" + entry.getKey()));
            return null;
        }
    }

    private static void copyNodeDiagnostics(
            ValidationReport source,
            ValidationReport target,
            String nodeLocation) {
        source.diagnostics().forEach(diagnostic -> target.add(new Diagnostic(
                diagnostic.severity(),
                diagnostic.code(),
                diagnostic.message(),
                appendLocation(nodeLocation, diagnostic.location()))));
    }

    private static String appendLocation(String nodeLocation, String diagnosticLocation) {
        if (diagnosticLocation == null || diagnosticLocation.isBlank()) {
            return nodeLocation;
        }
        return nodeLocation + "/" + diagnosticLocation;
    }

    private static String nodeLocation(BlueprintModule module, BlueprintNode node) {
        return "module:" + module.id() + "/node:" + node.id();
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }

    private static Diagnostic warning(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.warning, code, message, location);
    }

    private static <T> Map<ResourceKey, T> immutableMap(Map<ResourceKey, T> source) {
        return Collections.unmodifiableMap(new LinkedHashMap<>(source));
    }

    private static Map<ResourceKey, Map<Integer, NodeSchema>> immutableSchemaMap(
            Map<ResourceKey, Map<Integer, NodeSchema>> source) {
        Map<ResourceKey, Map<Integer, NodeSchema>> copy = new LinkedHashMap<>();
        source.forEach(
                (nodeType, schemas) -> copy.put(nodeType, Collections.unmodifiableMap(new LinkedHashMap<>(schemas))));
        return Collections.unmodifiableMap(copy);
    }

    public static final class Builder<C> {
        private final Map<ResourceKey, CaptureAdapter<C>> captureAdapters = new LinkedHashMap<>();
        private final Map<ResourceKey, PlacementAdapter<C>> placementAdapters = new LinkedHashMap<>();
        private final Map<ResourceKey, PreviewAdapter<C>> previewAdapters = new LinkedHashMap<>();
        private final Map<ResourceKey, MaterialResolver> materialResolvers = new LinkedHashMap<>();
        private final List<PlacementPolicy<C>> placementPolicies = new ArrayList<>();
        private final Map<ResourceKey, BlueprintNodeType> nodeTypes = new LinkedHashMap<>();
        private final Map<SchemaKey, ConfigSerializer> configSerializers = new LinkedHashMap<>();
        private final Map<ResourceKey, ConstraintProvider> constraintProviders = new LinkedHashMap<>();
        private final Map<ResourceKey, Map<Integer, NodeSchema>> nodeSchemas = new LinkedHashMap<>();
        private NodeSchemaValidator schemaValidator = new NodeSchemaValidator();

        public Builder<C> registerCaptureAdapter(CaptureAdapter<C> adapter) {
            Objects.requireNonNull(adapter, "adapter");
            putUnique(captureAdapters, requiredKey(adapter.captureType(), "captureType"), adapter, "capture adapter");
            return this;
        }

        public Builder<C> registerPlacementAdapter(PlacementAdapter<C> adapter) {
            Objects.requireNonNull(adapter, "adapter");
            putUnique(placementAdapters, requiredKey(adapter.nodeType(), "nodeType"), adapter, "placement adapter");
            return this;
        }

        public Builder<C> registerPreviewAdapter(PreviewAdapter<C> adapter) {
            Objects.requireNonNull(adapter, "adapter");
            putUnique(previewAdapters, requiredKey(adapter.nodeType(), "nodeType"), adapter, "preview adapter");
            return this;
        }

        public Builder<C> registerMaterialResolver(MaterialResolver resolver) {
            Objects.requireNonNull(resolver, "resolver");
            putUnique(materialResolvers, requiredKey(resolver.nodeType(), "nodeType"), resolver, "material resolver");
            return this;
        }

        public Builder<C> registerPlacementPolicy(PlacementPolicy<C> policy) {
            placementPolicies.add(Objects.requireNonNull(policy, "policy"));
            return this;
        }

        public Builder<C> registerNodeType(BlueprintNodeType nodeType) {
            Objects.requireNonNull(nodeType, "nodeType");
            putUnique(nodeTypes, nodeType.id(), nodeType, "node type");
            return this;
        }

        public Builder<C> registerConfigSerializer(ConfigSerializer serializer) {
            Objects.requireNonNull(serializer, "serializer");
            SchemaKey key = new SchemaKey(serializer.nodeType(), serializer.schemaVersion());
            ConfigSerializer previous = configSerializers.putIfAbsent(key, serializer);
            if (previous != null) {
                throw new IllegalArgumentException(
                        "Duplicate config serializer for " + serializer.nodeType() + " version "
                                + serializer.schemaVersion());
            }
            return this;
        }

        public Builder<C> registerConstraintProvider(ConstraintProvider provider) {
            Objects.requireNonNull(provider, "provider");
            putUnique(constraintProviders, requiredKey(provider.id(), "id"), provider, "constraint provider");
            return this;
        }

        public Builder<C> registerNodeSchema(NodeSchema schema) {
            Objects.requireNonNull(schema, "schema");
            Map<Integer, NodeSchema> versionedSchemas = nodeSchemas.computeIfAbsent(
                    schema.nodeType(),
                    ignored -> new LinkedHashMap<>());
            NodeSchema previous = versionedSchemas.putIfAbsent(schema.schemaVersion(), schema);
            if (previous != null) {
                throw new IllegalArgumentException(
                        "Duplicate node schema for " + schema.nodeType() + " version " + schema.schemaVersion());
            }
            return this;
        }

        public Builder<C> schemaValidator(NodeSchemaValidator schemaValidator) {
            this.schemaValidator = Objects.requireNonNull(schemaValidator, "schemaValidator");
            return this;
        }

        public BlueprintApiRegistry<C> build() {
            return new BlueprintApiRegistry<>(this);
        }

        private static ResourceKey requiredKey(ResourceKey key, String name) {
            return Objects.requireNonNull(key, name);
        }

        private static <T> void putUnique(
                Map<ResourceKey, T> target,
                ResourceKey key,
                T value,
                String kind) {
            T previous = target.putIfAbsent(key, value);
            if (previous != null) {
                throw new IllegalArgumentException("Duplicate " + kind + " for " + key);
            }
        }
    }

    private record SchemaKey(ResourceKey nodeType, int schemaVersion) {
        private SchemaKey {
            Objects.requireNonNull(nodeType, "nodeType");
            if (schemaVersion < 1) {
                throw new IllegalArgumentException("Schema version must be positive");
            }
        }
    }
}
