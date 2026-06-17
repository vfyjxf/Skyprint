package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.material.ElementAvailability;
import dev.vfyjxf.skyprint.api.material.MaterialReservation;
import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.ElementCategory;
import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.MaterialReport;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.placement.PlacementExecutionMode;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationParser;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.pattern.BlockInWorld;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class NeoForgePlacementTarget {
    private static final ResourceKey mayBuildPermission = ResourceKey.parse("minecraft:may_build");

    private final NeoForgeSceneAccess world;
    private final NeoForgeElementSourceAccess sources;
    private final NeoForgeConstructionExecutor builder;
    private final PlacementExecutionMode executionMode;

    public NeoForgePlacementTarget(ServerLevel level, ServerPlayer player) {
        this(level, player, new DefaultConstructionSourceResolver());
    }

    public NeoForgePlacementTarget(
            ServerLevel level,
            ServerPlayer player,
            NeoForgeConstructionSourceResolver sourceResolver) {
        this(
                serverScene(level),
                serverSources(player, sourceResolver),
                serverBuilder(level, player, sourceResolver),
                executionModeFor(player));
    }

    public NeoForgePlacementTarget(
            NeoForgeSceneAccess world,
            NeoForgeElementSourceAccess sources,
            NeoForgeConstructionExecutor builder) {
        this(world, sources, builder, executionModeFor(sources));
    }

    public NeoForgePlacementTarget(
            NeoForgeSceneAccess world,
            NeoForgeElementSourceAccess sources,
            NeoForgeConstructionExecutor builder,
            PlacementExecutionMode executionMode) {
        this.world = Objects.requireNonNull(world, "world");
        this.sources = Objects.requireNonNull(sources, "sources");
        this.builder = Objects.requireNonNull(builder, "builder");
        this.executionMode = Objects.requireNonNull(executionMode, "executionMode");
    }

    public NeoForgeSceneAccess world() {
        return world;
    }

    public NeoForgeElementSourceAccess sources() {
        return sources;
    }

    public NeoForgeConstructionExecutor builder() {
        return builder;
    }

    public PlacementExecutionMode executionMode() {
        return executionMode;
    }

    private static PlacementExecutionMode executionModeFor(ServerPlayer player) {
        Objects.requireNonNull(player, "player");
        return player.hasInfiniteMaterials()
                ? PlacementExecutionMode.creative
                : PlacementExecutionMode.batchSurvival;
    }

    private static PlacementExecutionMode executionModeFor(NeoForgeElementSourceAccess sources) {
        Objects.requireNonNull(sources, "sources");
        return sources.hasInfiniteElements()
                ? PlacementExecutionMode.creative
                : PlacementExecutionMode.batchSurvival;
    }

    private static ServerSceneAccess serverScene(ServerLevel level) {
        return new ServerSceneAccess(Objects.requireNonNull(level, "level"));
    }

    private static ServerPlayerElementSourceAccess serverSources(
            ServerPlayer player,
            NeoForgeConstructionSourceResolver sourceResolver) {
        return new ServerPlayerElementSourceAccess(
                Objects.requireNonNull(player, "player"),
                Objects.requireNonNull(sourceResolver, "sourceResolver"));
    }

    private static ServerPlayerConstructionExecutor serverBuilder(
            ServerLevel level,
            ServerPlayer player,
            NeoForgeConstructionSourceResolver sourceResolver) {
        return new ServerPlayerConstructionExecutor(
                Objects.requireNonNull(level, "level"),
                Objects.requireNonNull(player, "player"),
                Objects.requireNonNull(sourceResolver, "sourceResolver"));
    }

    private record ServerSceneAccess(ServerLevel level) implements NeoForgeSceneAccess {
        private ServerSceneAccess {
            Objects.requireNonNull(level, "level");
        }

        @Override
        public boolean isLoaded(BlockPos position) {
            return level.isLoaded(position);
        }

        @Override
        public BlockState blockState(BlockPos position) {
            return level.getBlockState(position);
        }

        @Override
        public float destroySpeed(BlockPos position, BlockState state) {
            return state.getDestroySpeed(level, position);
        }

        @Override
        public boolean canSurvive(BlockState state, BlockPos position) {
            return state.canSurvive(level, position);
        }

        @Override
        public HolderLookup<Block> blockLookup() {
            return level.registryAccess().lookupOrThrow(Registries.BLOCK);
        }

        @Override
        public RegistryAccess registryAccess() {
            return level.registryAccess();
        }

        @Override
        public Optional<CompoundTag> blockEntityData(BlockPos position) {
            BlockEntity blockEntity = level.getBlockEntity(position);
            if (blockEntity == null) {
                return Optional.empty();
            }
            return Optional.of(blockEntity.saveWithoutMetadata(level.registryAccess()));
        }

        @Override
        public boolean restore(NeoForgeBlockSnapshot snapshot) {
            Objects.requireNonNull(snapshot, "snapshot");
            if (!level.isLoaded(snapshot.position())) {
                return false;
            }
            if (!level.setBlock(snapshot.position(), snapshot.state(), Block.UPDATE_ALL)) {
                return false;
            }
            Optional<CompoundTag> data = snapshot.blockEntityData();
            if (data.isEmpty()) {
                return true;
            }
            BlockEntity blockEntity = level.getBlockEntity(snapshot.position());
            if (blockEntity == null) {
                return false;
            }
            blockEntity.loadWithComponents(data.get(), level.registryAccess());
            blockEntity.setChanged();
            return true;
        }
    }

    private record ServerPlayerElementSourceAccess(
            ServerPlayer player,
            NeoForgeConstructionSourceResolver sourceResolver) implements NeoForgeElementSourceAccess {
        private ServerPlayerElementSourceAccess {
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(sourceResolver, "sourceResolver");
        }

        @Override
        public boolean hasInfiniteElements() {
            return player.hasInfiniteMaterials();
        }

        @Override
        public ElementAvailability availability(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request) {
            return availabilityFor(request);
        }

        @Override
        public ElementAvailability availability(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request) {
            return availabilityFor(request);
        }

        @Override
        public MaterialReservation reserve(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request) {
            return reserve(request);
        }

        @Override
        public MaterialReservation reserve(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request) {
            return reserve(request);
        }

        private ElementAvailability availabilityFor(NeoForgeConstructionRequest request) {
            MaterialReport required = MaterialReport.of(request.requirements());
            ValidationReport diagnostics = ValidationReport.empty();
            Map<ElementKey, Long> available = new LinkedHashMap<>();
            for (MaterialRequirement requirement : request.requirements()) {
                ElementKey element = requirement.element();
                long quantity = availableFor(request, element, requirement.quantity());
                available.merge(element, quantity, Math::max);
                if (quantity < requirement.quantity()) {
                    diagnostics.add(error(
                            "missing_element",
                            "Missing " + requirement.quantity() + " of " + element + " for " + request.stepId(),
                            "step:" + request.stepId()));
                }
            }
            return new ElementAvailability(required, available, diagnostics);
        }

        private ElementAvailability availabilityFor(NeoForgeConfigurationRequest request) {
            MaterialReport required = MaterialReport.of(request.requirements());
            ValidationReport diagnostics = ValidationReport.empty();
            Map<ElementKey, Long> available = new LinkedHashMap<>();
            for (MaterialRequirement requirement : request.requirements()) {
                ElementKey element = requirement.element();
                long quantity = availableFor(request, element, requirement.quantity());
                available.merge(element, quantity, Math::max);
                if (quantity < requirement.quantity()) {
                    diagnostics.add(error(
                            "missing_element",
                            "Missing " + requirement.quantity() + " of " + element + " for " + request.stepId(),
                            "step:" + request.stepId()));
                }
            }
            return new ElementAvailability(required, available, diagnostics);
        }

        private MaterialReservation reserve(NeoForgeConstructionRequest request) {
            ElementAvailability availability = availabilityFor(request);
            if (!availability.sufficient()) {
                return MaterialReservation.rejected(request.requirements(), availability.diagnostics());
            }
            return MaterialReservation.reserved(request.requirements(), Map.of());
        }

        private MaterialReservation reserve(NeoForgeConfigurationRequest request) {
            ElementAvailability availability = availabilityFor(request);
            if (!availability.sufficient()) {
                return MaterialReservation.rejected(request.requirements(), availability.diagnostics());
            }
            return MaterialReservation.reserved(request.requirements(), Map.of());
        }

        private long availableFor(NeoForgeConstructionRequest request, ElementKey element, long requested) {
            Optional<NeoForgeConstructionSource> source = sourceResolver.resolveConstructionSource(request);
            if (source.isPresent() && source.get().element().equals(element)) {
                return availableForElement(source.get().element(), source.get().payload(), requested);
            }
            return availableForElement(element, null, requested);
        }

        private long availableFor(NeoForgeConfigurationRequest request, ElementKey element, long requested) {
            if (element.category() == ElementCategory.capability && request.configurationType().equals(element.id())) {
                return player.mayBuild() ? requested : 0;
            }
            Optional<NeoForgeConstructionSource> source = sourceResolver.resolveConfigurationSource(request);
            if (source.isPresent() && source.get().element().equals(element)) {
                return availableForElement(source.get().element(), source.get().payload(), requested);
            }
            return availableForElement(element, null, requested);
        }

        private long availableForElement(ElementKey element, Object payload, long requested) {
            if (element.category() == ElementCategory.permission && element.id().equals(mayBuildPermission)) {
                return player.mayBuild() ? requested : 0;
            }
            if (payload instanceof Item item) {
                return player.hasInfiniteMaterials() ? requested : player.getInventory().countItem(item);
            }
            if (element.category() == ElementCategory.item || element.category() == ElementCategory.tool) {
                Optional<Item> item = itemFor(element.id());
                if (item.isEmpty()) {
                    return 0;
                }
                return player.hasInfiniteMaterials() ? requested : player.getInventory().countItem(item.get());
            }
            if (player.hasInfiniteMaterials()
                    && (element.category() == ElementCategory.block
                            || element.category() == ElementCategory.fluid
                            || element.category() == ElementCategory.energy
                            || element.category() == ElementCategory.virtual)) {
                return requested;
            }
            return 0;
        }
    }

    private record ServerPlayerConstructionExecutor(
            ServerLevel level,
            ServerPlayer player,
            NeoForgeConstructionSourceResolver sourceResolver)
            implements
                NeoForgeConstructionExecutor {
        private ServerPlayerConstructionExecutor {
            Objects.requireNonNull(level, "level");
            Objects.requireNonNull(player, "player");
            Objects.requireNonNull(sourceResolver, "sourceResolver");
        }

        @Override
        public ValidationReport validateConstruction(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request) {
            ValidationReport report = ValidationReport.empty();
            if (!(request instanceof NeoForgeBlockConstructionRequest block)) {
                report.add(error(
                        "unsupported_construction_request",
                        "Unsupported construction request " + request.operationType(),
                        "step:" + request.stepId()));
                return report;
            }
            if (!level.isLoaded(block.position())) {
                report.add(error(
                        "unloaded_placement_position",
                        "Placement target is not loaded: " + positionString(block.position()),
                        "step:" + block.stepId()));
                return report;
            }
            validateBlockPlacementPermission(block, report);
            ElementAvailability availability = context.target().sources().availability(context, block);
            availability.diagnostics().diagnostics().forEach(report::add);
            return report;
        }

        @Override
        public NeoForgeConstructionResult build(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConstructionRequest request) {
            if (!(request instanceof NeoForgeBlockConstructionRequest block)) {
                return NeoForgeConstructionResult.rejected(
                        "unsupported_construction_request",
                        "Unsupported construction request " + request.operationType());
            }
            ValidationReport validation = validateConstruction(context, block);
            if (validation.hasErrors()) {
                Diagnostic diagnostic = validation.diagnostics().getFirst();
                return NeoForgeConstructionResult.rejected(diagnostic.code(), diagnostic.message());
            }
            MaterialReservation reservation = context.target().sources().reserve(context, block);
            if (!reservation.reserved()) {
                Diagnostic diagnostic = firstDiagnostic(reservation.diagnostics(), block.stepId());
                return NeoForgeConstructionResult.rejected(diagnostic.code(), diagnostic.message());
            }
            NeoForgeConstructionResult result = placeBlock(block);
            if (result.successful()) {
                context.target().sources().commit(context, block, reservation);
            } else {
                context.target().sources().release(context, block, reservation);
            }
            return result;
        }

        @Override
        public ValidationReport validateConfiguration(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request) {
            ValidationReport report = ValidationReport.empty();
            if (!(request instanceof NeoForgeBlockConfigurationRequest block)) {
                report.add(error(
                        "unsupported_configuration_request",
                        "Unsupported configuration request " + request.operationType(),
                        "step:" + request.stepId()));
                return report;
            }
            if (!level.isLoaded(block.position())) {
                report.add(error(
                        "unloaded_configuration_position",
                        "Configuration target is not loaded: " + positionString(block.position()),
                        "step:" + block.stepId()));
                return report;
            }
            if (!player.mayBuild() || !level.mayInteract(player, block.position())) {
                report.add(error(
                        "missing_block_configuration_permission",
                        "Player is not allowed to configure " + block.configurationType() + " for " + block.state(),
                        "step:" + block.stepId()));
            }
            if (!context.target().world().supportsConfiguration(block.configurationType(), block.payload())) {
                report.add(error(
                        "unsupported_block_configuration_action",
                        "Configuration target does not support " + block.configurationType(),
                        "step:" + block.stepId()));
            }
            ElementAvailability availability = context.target().sources().availability(context, block);
            availability.diagnostics().diagnostics().forEach(report::add);
            return report;
        }

        @Override
        public NeoForgeConstructionResult configure(
                PlacementContext<NeoForgePlacementTarget> context,
                NeoForgeConfigurationRequest request) {
            if (!(request instanceof NeoForgeBlockConfigurationRequest block)) {
                return NeoForgeConstructionResult.rejected(
                        "unsupported_configuration_request",
                        "Unsupported configuration request " + request.operationType());
            }
            ValidationReport validation = validateConfiguration(context, block);
            if (validation.hasErrors()) {
                Diagnostic diagnostic = validation.diagnostics().getFirst();
                return NeoForgeConstructionResult.rejected(diagnostic.code(), diagnostic.message());
            }
            MaterialReservation reservation = context.target().sources().reserve(context, block);
            if (!reservation.reserved()) {
                Diagnostic diagnostic = firstDiagnostic(reservation.diagnostics(), block.stepId());
                return NeoForgeConstructionResult.rejected(diagnostic.code(), diagnostic.message());
            }
            NeoForgeConstructionResult result = configureBlock(block);
            if (result.successful()) {
                context.target().sources().commit(context, block, reservation);
            } else {
                context.target().sources().release(context, block, reservation);
            }
            return result;
        }

        private NeoForgeConstructionResult placeBlock(NeoForgeBlockConstructionRequest request) {
            BlockPos position = request.position();
            BlockState state = request.state();
            BlockState existing = level.getBlockState(position);
            if (!existing.isAir() && !existing.canBeReplaced()) {
                return NeoForgeConstructionResult.rejected(
                        "blocked_placement_position",
                        "Cannot place " + NeoForgeBlockConstructionRequest.blockKey(state) + " at "
                                + positionString(position) + " because "
                                + NeoForgeBlockConstructionRequest.blockKey(existing) + " is already there");
            }

            if (!state.canSurvive(level, position)) {
                return NeoForgeConstructionResult.rejected(
                        "block_cannot_survive",
                        "Cannot place " + NeoForgeBlockConstructionRequest.blockKey(state)
                                + " at " + positionString(position)
                                + " because the target state cannot survive there",
                        placementFailureMetadata(position, state, "pre_use"));
            }
            Optional<NeoForgeConstructionSource> source = sourceResolver.resolveConstructionSource(request);
            Optional<Item> item = source.flatMap(value -> value.payloadAs(Item.class));
            if (item.isEmpty() || item.get() == Items.AIR) {
                return placeAuthorizedState(position, state, "state_authorized");
            }
            if (item.get() instanceof BucketItem bucket && state.getBlock() instanceof LiquidBlock) {
                return placeWithPlayerBucket(position, state, bucket);
            }
            return placeWithPlayerItem(position, state, item.get());
        }

        private NeoForgeConstructionResult placeAuthorizedState(
                BlockPos position,
                BlockState state,
                String mode) {
            if (!level.setBlock(position, state, Block.UPDATE_ALL)) {
                return NeoForgeConstructionResult.rejected(
                        "block_place_failed",
                        "Minecraft rejected " + mode + " state placement at " + positionString(position),
                        placementFailureMetadata(position, state, mode));
            }
            return resultFromPlacedState(position, state, mode);
        }

        private NeoForgeConstructionResult placeWithPlayerItem(
                BlockPos position,
                BlockState state,
                Item item) {
            BlockHitResult hit = NeoForgeBlockPlacementContext.hitFor(level, position, state);
            BlockPos placementPosition = NeoForgeBlockPlacementContext.placementPosition(level, hit);
            Map<String, BlueprintData> placementMetadata = NeoForgeBlockPlacementContext.metadata(hit,
                    placementPosition);
            if (!placementPosition.equals(position)) {
                return NeoForgeConstructionResult.rejected(
                        "placement_context_mismatch",
                        "Placement context for " + itemKey(item) + " targets "
                                + positionString(placementPosition)
                                + " instead of " + positionString(position),
                        placementMetadata);
            }
            if (!level.mayInteract(player, hit.getBlockPos())) {
                return NeoForgeConstructionResult.rejected(
                        "missing_player_interaction_permission",
                        "Player cannot interact with support at " + positionString(hit.getBlockPos())
                                + " while placing " + itemKey(item),
                        placementMetadata);
            }

            ItemStack stack = NeoForgeBlockPlacementContext.stackFor(item, state);
            UseOnContext useContext = new UseOnContext(level, player, InteractionHand.MAIN_HAND, stack, hit);
            int initialCount = stack.getCount();
            ItemStack originalHand = player.getItemInHand(InteractionHand.MAIN_HAND).copy();
            InteractionResult interaction = stack.useOn(useContext);
            player.setItemInHand(InteractionHand.MAIN_HAND, originalHand);
            if (player.hasInfiniteMaterials()) {
                stack.setCount(initialCount);
            }
            Map<String, BlueprintData> metadata = NeoForgeBlockPlacementContext.metadataWith(
                    placementMetadata,
                    Map.of(
                            "placementMode",
                            BlueprintData.string(player.hasInfiniteMaterials()
                                    ? "creative_player_item"
                                    : "survival_player_item"),
                            "sourceItem",
                            BlueprintData.string(itemKey(item)),
                            "interaction",
                            BlueprintData.string(interaction.name())));
            if (!interaction.consumesAction()) {
                return NeoForgeConstructionResult.rejected(
                        "player_item_place_failed",
                        "Minecraft item placement returned " + interaction + " for "
                                + itemKey(item) + " at " + positionString(position),
                        NeoForgeBlockPlacementContext.metadataWith(
                                metadata,
                                placementFailureMetadata(position, state, "item_use_failed")));
            }
            return resultFromPlacedStateAfterPlayerItem(position, state, metadata);
        }

        private NeoForgeConstructionResult placeWithPlayerBucket(
                BlockPos position,
                BlockState state,
                BucketItem bucket) {
            BlockHitResult hit = NeoForgeBlockPlacementContext.hitFor(level, position, state);
            BlockPos placementPosition = NeoForgeBlockPlacementContext.placementPosition(level, hit);
            Map<String, BlueprintData> metadata = NeoForgeBlockPlacementContext.metadataWith(
                    NeoForgeBlockPlacementContext.metadata(hit, placementPosition),
                    Map.of(
                            "placementMode",
                            BlueprintData.string(player.hasInfiniteMaterials()
                                    ? "creative_player_bucket"
                                    : "survival_player_bucket"),
                            "sourceItem",
                            BlueprintData.string(itemKey(bucket))));
            if (!placementPosition.equals(position)) {
                return NeoForgeConstructionResult.rejected(
                        "placement_context_mismatch",
                        "Bucket placement targets " + positionString(placementPosition)
                                + " instead of " + positionString(position),
                        metadata);
            }
            if (!level.mayInteract(player, hit.getBlockPos())) {
                return NeoForgeConstructionResult.rejected(
                        "missing_player_interaction_permission",
                        "Player cannot interact with support at " + positionString(hit.getBlockPos())
                                + " while emptying " + itemKey(bucket),
                        metadata);
            }
            ItemStack stack = new ItemStack(bucket, 1);
            if (!bucket.emptyContents(player, level, position, hit, stack)) {
                return NeoForgeConstructionResult.rejected(
                        "player_bucket_place_failed",
                        "Minecraft bucket placement rejected "
                                + NeoForgeBlockConstructionRequest.blockKey(state)
                                + " at " + positionString(position),
                        NeoForgeBlockPlacementContext.metadataWith(
                                metadata,
                                placementFailureMetadata(position, state, "bucket_empty_failed")));
            }
            bucket.checkExtraContent(player, level, stack, position);
            return resultFromPlacedStateAfterPlayerItem(position, state, metadata);
        }

        private NeoForgeConstructionResult configureBlock(NeoForgeBlockConfigurationRequest request) {
            if (!request.configurationType().equals(BlockConfigurationParser.blockEntityDataType)
                    || !(request.payload() instanceof CompoundTag data)) {
                return NeoForgeConstructionResult.rejected(
                        "unsupported_block_configuration_action",
                        "No default configuration executor for " + request.configurationType());
            }
            BlockEntity blockEntity = level.getBlockEntity(request.position());
            if (blockEntity == null) {
                return NeoForgeConstructionResult.rejected(
                        "block_configuration_failed",
                        "No block entity exists at " + positionString(request.position()));
            }
            blockEntity.loadWithComponents(data.copy(), level.registryAccess());
            blockEntity.setChanged();
            return NeoForgeConstructionResult.built(Map.of(
                    "configuredAction",
                    BlueprintData.string(request.configurationType().toString())));
        }

        private void validateBlockPlacementPermission(
                NeoForgeBlockConstructionRequest request,
                ValidationReport report) {
            BlockPos position = request.position();
            BlockState state = request.state();
            if (position.getY() < level.getMinBuildHeight() || position.getY() >= level.getMaxBuildHeight()) {
                report.add(error(
                        "placement_outside_build_height",
                        "Cannot place " + NeoForgeBlockConstructionRequest.blockKey(state)
                                + " at " + positionString(position)
                                + " because Y is outside build height "
                                + level.getMinBuildHeight() + ".." + (level.getMaxBuildHeight() - 1),
                        "step:" + request.stepId()));
                return;
            }
            if (!level.mayInteract(player, position)) {
                report.add(error(
                        "missing_player_interaction_permission",
                        "Player cannot interact at " + positionString(position)
                                + " for " + NeoForgeBlockConstructionRequest.blockKey(state),
                        "step:" + request.stepId()));
                return;
            }
            BlockHitResult hit = NeoForgeBlockPlacementContext.hitFor(level, position, state);
            BlockPos clicked = hit.getBlockPos();
            if (!clicked.equals(position) && !level.mayInteract(player, clicked)) {
                report.add(error(
                        "missing_player_interaction_permission",
                        "Player cannot interact with support at " + positionString(clicked)
                                + " while placing " + NeoForgeBlockConstructionRequest.blockKey(state)
                                + " at " + positionString(position),
                        "step:" + request.stepId()));
                return;
            }
            BlockState existing = level.getBlockState(position);
            if (!existing.equals(state) && !existing.isAir() && !existing.canBeReplaced()) {
                report.add(error(
                        "blocked_placement_position",
                        "Cannot place " + NeoForgeBlockConstructionRequest.blockKey(state)
                                + " at " + positionString(position)
                                + " because " + NeoForgeBlockConstructionRequest.blockKey(existing)
                                + " is already there",
                        "step:" + request.stepId()));
                return;
            }
            if (player.mayBuild()) {
                return;
            }
            Optional<NeoForgeConstructionSource> source = sourceResolver.resolveConstructionSource(request);
            Item item = source.flatMap(value -> value.payloadAs(Item.class)).orElse(Items.AIR);
            if (item == Items.AIR) {
                report.add(error(
                        "missing_player_build_permission",
                        "Player cannot place " + NeoForgeBlockConstructionRequest.blockKey(state)
                                + " at " + positionString(position)
                                + " without a usable placement source",
                        "step:" + request.stepId()));
                return;
            }
            int slot = firstInventorySlot(item);
            if (slot < 0) {
                report.add(error(
                        "missing_element",
                        "Missing source item " + itemKey(item)
                                + " for " + NeoForgeBlockConstructionRequest.blockKey(state)
                                + " in survival inventory",
                        "step:" + request.stepId()));
                return;
            }
            if (!player.getInventory().getItem(slot).canPlaceOnBlockInAdventureMode(
                    new BlockInWorld(level, clicked, false))) {
                report.add(error(
                        "missing_adventure_place_permission",
                        "Adventure mode item " + itemKey(item)
                                + " cannot place " + NeoForgeBlockConstructionRequest.blockKey(state)
                                + " by clicking " + positionString(clicked),
                        "step:" + request.stepId()));
            }
        }

        private NeoForgeConstructionResult resultFromPlacedState(
                BlockPos position,
                BlockState expected,
                String mode) {
            BlockState actual = level.getBlockState(position);
            if (actual.equals(expected)) {
                return NeoForgeConstructionResult.built(Map.of(
                        "placementMode",
                        BlueprintData.string(mode)));
            }
            return NeoForgeConstructionResult.rejected(
                    "block_state_mismatch",
                    "Placed " + NeoForgeBlockConstructionRequest.blockKey(actual) + " at "
                            + positionString(position) + " but expected "
                            + NeoForgeBlockConstructionRequest.blockKey(expected),
                    placementFailureMetadata(position, expected, mode));
        }

        private NeoForgeConstructionResult resultFromPlacedStateAfterPlayerItem(
                BlockPos position,
                BlockState expected,
                Map<String, BlueprintData> metadata) {
            BlockState actual = level.getBlockState(position);
            if (actual.equals(expected)) {
                return NeoForgeConstructionResult.built(metadata);
            }
            if (actual.is(expected.getBlock()) && expected.canSurvive(level, position)) {
                if (level.setBlock(position, expected, Block.UPDATE_ALL)) {
                    BlockState calibrated = level.getBlockState(position);
                    if (calibrated.equals(expected)) {
                        return NeoForgeConstructionResult.built(NeoForgeBlockPlacementContext.metadataWith(
                                metadata,
                                Map.of("stateCalibrated", BlueprintData.bool(true))));
                    }
                }
            }
            return NeoForgeConstructionResult.rejected(
                    "block_state_mismatch",
                    "Placed " + NeoForgeBlockConstructionRequest.blockKey(level.getBlockState(position)) + " at "
                            + positionString(position) + " but expected "
                            + NeoForgeBlockConstructionRequest.blockKey(expected),
                    NeoForgeBlockPlacementContext.metadataWith(
                            metadata,
                            placementFailureMetadata(position, expected, "player_item")));
        }

        private Map<String, BlueprintData> placementFailureMetadata(
                BlockPos position,
                BlockState expected,
                String mode) {
            BlockPos below = position.below();
            BlockState actual = level.getBlockState(position);
            BlockHitResult hit = NeoForgeBlockPlacementContext.hitFor(level, position, expected);
            return Map.of(
                    "placementMode",
                    BlueprintData.string(mode),
                    "actual",
                    BlueprintData.string(NeoForgeBlockConstructionRequest.blockKey(actual)),
                    "actualState",
                    BlueprintData.string(actual.toString()),
                    "expectedState",
                    BlueprintData.string(expected.toString()),
                    "canSurvive",
                    BlueprintData.bool(expected.canSurvive(level, position)),
                    "below",
                    BlueprintData.string(NeoForgeBlockConstructionRequest.blockKey(level.getBlockState(below))),
                    "belowPosition",
                    BlueprintData.string(positionString(below)),
                    "clickedPosition",
                    BlueprintData.string(positionString(hit.getBlockPos())),
                    "clickedFace",
                    BlueprintData.string(hit.getDirection().getName()));
        }

        private int firstInventorySlot(Item item) {
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                ItemStack stack = player.getInventory().getItem(slot);
                if (!stack.isEmpty() && stack.is(item)) {
                    return slot;
                }
            }
            return -1;
        }
    }

    private static final class DefaultConstructionSourceResolver implements NeoForgeConstructionSourceResolver {
        private static final ResourceKey playerHeldItemSource = ResourceKey.parse("neoforge:player_held_item");

        @Override
        public Optional<NeoForgeConstructionSource> resolveConstructionSource(NeoForgeConstructionRequest request) {
            if (!(request instanceof NeoForgeBlockConstructionRequest block)) {
                return Optional.empty();
            }
            Item item = placementItemFor(block.state());
            if (item == Items.AIR) {
                return Optional.empty();
            }
            return Optional.of(new NeoForgeConstructionSource(
                    playerHeldItemSource,
                    block.requirements().isEmpty()
                            ? ElementKey.block(ResourceKey.parse(
                                    NeoForgeBlockConstructionRequest.blockKey(block.state())))
                            : block.requirements().getFirst().element(),
                    1,
                    item,
                    Map.of("item", BlueprintData.string(NeoForgePlacementTarget.itemKey(item)))));
        }

        @Override
        public Optional<NeoForgeConstructionSource> resolveConfigurationSource(NeoForgeConfigurationRequest request) {
            return Optional.empty();
        }

        private static Item placementItemFor(BlockState state) {
            Item blockItem = state.getBlock().asItem();
            if (blockItem != Items.AIR) {
                return blockItem;
            }
            FluidState fluidState = state.getFluidState();
            if (!fluidState.isEmpty()
                    && (fluidState.isSource()
                            || state.getBlock() instanceof LiquidBlock)) {
                return fluidState.getType().getBucket();
            }
            return Items.AIR;
        }

    }

    private static Optional<Item> itemFor(ResourceKey key) {
        ResourceLocation location = ResourceLocation.tryParse(key.toString());
        if (location == null || !BuiltInRegistries.ITEM.containsKey(location)) {
            return Optional.empty();
        }
        return Optional.of(BuiltInRegistries.ITEM.get(location));
    }

    private static String itemKey(Item item) {
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(item);
        return key == null ? item.toString() : key.toString();
    }

    private static Diagnostic firstDiagnostic(ValidationReport report, String stepId) {
        return report.diagnostics().isEmpty()
                ? error("element_reservation_failed", "Unable to reserve elements for " + stepId, "step:" + stepId)
                : report.diagnostics().getFirst();
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }

    private static String positionString(BlockPos position) {
        return position.getX() + " " + position.getY() + " " + position.getZ();
    }
}
