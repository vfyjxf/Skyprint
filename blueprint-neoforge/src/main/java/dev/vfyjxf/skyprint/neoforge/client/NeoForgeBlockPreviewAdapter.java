package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.api.adapter.PreviewAdapter;
import dev.vfyjxf.skyprint.api.preview.PreviewContext;
import dev.vfyjxf.skyprint.api.preview.PreviewElement;
import dev.vfyjxf.skyprint.api.preview.PreviewLayer;
import dev.vfyjxf.skyprint.api.preview.PreviewResult;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeBlockPlacementAdapter;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public final class NeoForgeBlockPreviewAdapter implements PreviewAdapter<ClientPreviewTarget> {
    private static final String stateMetadata = "state";
    private static final String blockMetadata = "block";
    private static final String fluidMetadata = "fluid";
    private static final String sourceMetadata = "source";
    private static final String heightMetadata = "height";

    @Override
    public ResourceKey nodeType() {
        return NeoForgeBlockPlacementAdapter.nodeTypeKey;
    }

    @Override
    public boolean supports(PreviewContext<ClientPreviewTarget> context) {
        return nodeType().equals(context.step().nodeType()) && context.nodeOptional().isPresent();
    }

    @Override
    public PreviewResult preview(PreviewContext<ClientPreviewTarget> context) {
        ValidationReport report = ValidationReport.empty();
        Optional<BlockState> state = blockStateFor(context, report);
        if (state.isEmpty()) {
            return PreviewResult.visible(
                    List.of(fallbackElement(context, 0x55FF3D2E, Map.of(
                            "reason",
                            BlueprintData.string("missing_or_invalid_block_state")))),
                    report,
                    Map.of());
        }
        String stateText = BlockStateParser.serialize(state.get());
        PreviewElement blockElement = new PreviewElement(
                context.step().id() + "#ghost",
                PreviewLayer.ghost,
                NeoForgePreviewRenderTypes.blockState,
                context.step().position(),
                context.step().transform(),
                color(context, 0x99FFFFFF),
                true,
                context.step().id(),
                context.step().nodeId(),
                Map.of(
                        stateMetadata, BlueprintData.string(stateText),
                        blockMetadata, BlueprintData.string(blockKey(state.get()))));
        List<PreviewElement> elements = new ArrayList<>();
        elements.add(blockElement);
        fluidElement(context, state.get(), stateText).ifPresent(elements::add);
        return PreviewResult.visible(elements, report, Map.of(
                "adapter",
                BlueprintData.string("neoforge:block")));
    }

    public static PreviewElement fallbackElement(
            PreviewContext<ClientPreviewTarget> context,
            int colorArgb,
            Map<String, BlueprintData> metadata) {
        return new PreviewElement(
                context.step().id() + "#fallback",
                PreviewLayer.ghost,
                NeoForgePreviewRenderTypes.fallbackBox,
                context.step().position(),
                context.step().transform(),
                color(context, colorArgb),
                true,
                context.step().id(),
                context.step().nodeId(),
                metadata);
    }

    private Optional<BlockState> blockStateFor(
            PreviewContext<ClientPreviewTarget> context,
            ValidationReport report) {
        BlueprintNode node = context.nodeOptional().orElse(null);
        if (node == null) {
            report.add(error("missing_preview_node", "Preview context has no source node for " + context.step().id(),
                    context.step().id()));
            return Optional.empty();
        }
        BlueprintData config = node.config();
        if (config.has(stateMetadata)) {
            return parseState(context, config.required(stateMetadata).asText(), report);
        }
        if (config.has(blockMetadata)) {
            String blockId = config.required(blockMetadata).asText();
            ResourceLocation location = ResourceLocation.tryParse(blockId);
            if (location == null || !BuiltInRegistries.BLOCK.containsKey(location)) {
                report.add(error("unknown_preview_block", "Unknown preview block id: " + blockId, "node:" + node.id()));
                return Optional.empty();
            }
            return Optional.of(BuiltInRegistries.BLOCK.get(location).defaultBlockState());
        }
        report.add(error("missing_preview_block_config", "Block preview node must define block or state",
                "node:" + node.id()));
        return Optional.empty();
    }

    private Optional<BlockState> parseState(
            PreviewContext<ClientPreviewTarget> context,
            String stateText,
            ValidationReport report) {
        try {
            if (context.target().level().isPresent()) {
                return Optional.of(BlockStateParser.parseForBlock(
                        context.target().level().get().registryAccess().lookupOrThrow(Registries.BLOCK),
                        stateText,
                        false).blockState());
            }
            return Optional.of(BlockStateParser.parseForBlock(
                    BuiltInRegistries.BLOCK.asLookup(),
                    stateText,
                    false).blockState());
        } catch (CommandSyntaxException exception) {
            report.add(error("invalid_preview_block_state", "Invalid preview block state: " + stateText,
                    context.step().id()));
            return Optional.empty();
        }
    }

    private static Optional<PreviewElement> fluidElement(
            PreviewContext<ClientPreviewTarget> context,
            BlockState state,
            String stateText) {
        FluidState fluid = state.getFluidState();
        if (fluid.isEmpty()) {
            return Optional.empty();
        }
        ResourceLocation fluidKey = BuiltInRegistries.FLUID.getKey(fluid.getType());
        Map<String, BlueprintData> metadata = Map.of(
                fluidMetadata,
                BlueprintData.string(fluidKey == null ? "minecraft:empty" : fluidKey.toString()),
                sourceMetadata,
                BlueprintData.bool(fluid.isSource()),
                stateMetadata,
                BlueprintData.string(stateText),
                heightMetadata,
                BlueprintData.string(Float.toString(fluid.getOwnHeight())));
        return Optional.of(new PreviewElement(
                context.step().id() + "#fluid",
                PreviewLayer.ghost,
                NeoForgePreviewRenderTypes.fluidVolume,
                context.step().position(),
                context.step().transform(),
                fluidColor(fluid),
                true,
                context.step().id(),
                context.step().nodeId(),
                metadata));
    }

    private static int color(PreviewContext<ClientPreviewTarget> context, int defaultColorArgb) {
        BlueprintData configured = context.options().get("ghost_color_argb");
        if (configured == null) {
            return defaultColorArgb;
        }
        try {
            return configured.asInt();
        } catch (RuntimeException exception) {
            return defaultColorArgb;
        }
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }

    private static int fluidColor(FluidState fluid) {
        if (fluid.is(Fluids.LAVA) || fluid.is(Fluids.FLOWING_LAVA)) {
            return 0x88FF6A18;
        }
        return 0x884DA6FF;
    }

    private static String blockKey(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key == null ? state.toString() : key.toString();
    }
}
