package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.api.preview.PreviewElement;
import dev.vfyjxf.skyprint.core.math.Vec3i;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.ItemBlockRenderTypes;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.ColorResolver;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;

public final class BlueprintPreviewRenderer {
    private final BlueprintClientInteractionBridge bridge;

    public BlueprintPreviewRenderer(BlueprintClientInteractionBridge bridge) {
        this.bridge = bridge;
    }

    public void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) {
            return;
        }
        bridge.currentPreview().ifPresent(preview -> renderPreview(event, preview));
    }

    private static void renderPreview(RenderLevelStageEvent event, ClientBlueprintPreview preview) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.level == null) {
            return;
        }
        PoseStack poseStack = event.getPoseStack();
        Vec3 camera = event.getCamera().getPosition();
        poseStack.pushPose();
        poseStack.translate(-camera.x, -camera.y, -camera.z);
        MultiBufferSource.BufferSource buffers = minecraft.renderBuffers().bufferSource();
        PreviewBlockAndTintGetter previewWorld = previewWorld(minecraft.level, preview);
        for (ClientPreviewStep previewStep : preview.visiblePreviewSteps()) {
            renderPreviewElements(minecraft, previewWorld, poseStack, buffers, previewStep);
        }
        buffers.endBatch();
        VertexConsumer quads = buffers.getBuffer(RenderType.debugFilledBox());
        renderActiveLayerPlane(poseStack, quads, preview);
        for (ClientPreviewStep previewStep : preview.visiblePreviewSteps()) {
            renderStepFill(poseStack, quads, previewStep, hasVisiblePreviewElement(previewStep));
        }
        buffers.endBatch(RenderType.debugFilledBox());
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (ClientPreviewStep previewStep : preview.visiblePreviewSteps()) {
            renderStepBox(poseStack, lines, previewStep);
        }
        buffers.endBatch(RenderType.lines());
        poseStack.popPose();
    }

    private static void renderPreviewElements(
            Minecraft minecraft,
            BlockAndTintGetter previewWorld,
            PoseStack poseStack,
            MultiBufferSource buffers,
            ClientPreviewStep previewStep) {
        for (PreviewElement element : previewStep.elements()) {
            if (element.renderType().equals(NeoForgePreviewRenderTypes.blockState)) {
                Optional<BlockState> state = blockState(element);
                if (state.isEmpty()) {
                    continue;
                }
                renderBlock(minecraft, previewWorld, poseStack, buffers, element, state.get());
            }
            if (element.renderType().equals(NeoForgePreviewRenderTypes.fluidVolume)) {
                renderFluid(minecraft, previewWorld, poseStack, buffers, element);
            }
        }
    }

    private static void renderBlock(
            Minecraft minecraft,
            BlockAndTintGetter previewWorld,
            PoseStack poseStack,
            MultiBufferSource buffers,
            PreviewElement element,
            BlockState state) {
        if (state.getRenderShape() != RenderShape.MODEL) {
            return;
        }
        BlockPos position = blockPos(element.position());
        BakedModel model = minecraft.getBlockRenderer().getBlockModel(state);
        ModelData modelData = model.getModelData(previewWorld, position, state, ModelData.EMPTY);
        RandomSource random = RandomSource.create();
        random.setSeed(state.getSeed(position));
        for (RenderType renderType : model.getRenderTypes(state, random, modelData)) {
            poseStack.pushPose();
            poseStack.translate(position.getX(), position.getY(), position.getZ());
            minecraft.getBlockRenderer()
                    .renderBatched(state, position, previewWorld, poseStack, buffers.getBuffer(renderType), true,
                            random, modelData, renderType);
            poseStack.popPose();
        }
    }

    private static void renderFluid(
            Minecraft minecraft,
            BlockAndTintGetter previewWorld,
            PoseStack poseStack,
            MultiBufferSource buffers,
            PreviewElement element) {
        Optional<BlockState> state = blockState(element);
        if (state.isEmpty() || state.get().getFluidState().isEmpty()) {
            return;
        }
        FluidState fluid = state.get().getFluidState();
        BlockPos position = blockPos(element.position());
        RenderType renderType = ItemBlockRenderTypes.getRenderLayer(fluid);
        VertexConsumer vertices = new SectionTranslatedVertexConsumer(buffers.getBuffer(renderType), poseStack.last(),
                position);
        minecraft.getBlockRenderer().renderLiquid(position, previewWorld, vertices, state.get(), fluid);
    }

    private static void renderActiveLayerPlane(
            PoseStack poseStack,
            VertexConsumer quads,
            ClientBlueprintPreview preview) {
        Vec3i min = preview.boundsMin();
        Vec3i max = preview.boundsMax();
        int layerY = preview.plan().request().anchor().y()
                + preview.preview().activeLayer()
                + preview.preview().activeLayerOffset();
        double y = layerY + 0.01;
        LevelRenderer.addChainedFilledBoxVertices(
                poseStack,
                quads,
                min.x() - 0.08,
                y,
                min.z() - 0.08,
                max.x() + 1.08,
                y + 0.04,
                max.z() + 1.08,
                0.15F,
                0.85F,
                1.00F,
                0.09F);
    }

    private static void renderStepFill(
            PoseStack poseStack,
            VertexConsumer quads,
            ClientPreviewStep previewStep,
            boolean fallback) {
        Vec3i position = previewStep.step().position();
        AABB box = new AABB(
                position.x() + 0.03,
                position.y() + 0.03,
                position.z() + 0.03,
                position.x() + 0.97,
                position.y() + 0.97,
                position.z() + 0.97);
        boolean activeLayer = previewStep.activeLayer();
        boolean blocked = previewStep.blocked();
        float alpha = fallback ? activeLayer ? 0.25F : 0.11F : blocked ? 0.18F : 0.06F;
        LevelRenderer.addChainedFilledBoxVertices(
                poseStack,
                quads,
                box.minX,
                box.minY,
                box.minZ,
                box.maxX,
                box.maxY,
                box.maxZ,
                blocked ? 1.00F : activeLayer ? 0.10F : 0.28F,
                blocked ? 0.24F : activeLayer ? 0.75F : 0.35F,
                blocked ? 0.18F : activeLayer ? 1.00F : 0.45F,
                blocked ? 0.28F : alpha);
    }

    private static void renderStepBox(PoseStack poseStack, VertexConsumer lines, ClientPreviewStep previewStep) {
        Vec3i position = previewStep.step().position();
        AABB box = new AABB(
                position.x(),
                position.y(),
                position.z(),
                position.x() + 1.0,
                position.y() + 1.0,
                position.z() + 1.0);
        if (previewStep.blocked()) {
            LevelRenderer.renderLineBox(poseStack, lines, box, 1.0F, 0.25F, 0.18F, 1.0F);
            return;
        }
        boolean activeLayer = previewStep.activeLayer();
        if (activeLayer) {
            LevelRenderer.renderLineBox(poseStack, lines, box, 0.25F, 0.95F, 1.0F, 1.0F);
        } else {
            LevelRenderer.renderLineBox(poseStack, lines, box, 0.45F, 0.55F, 0.60F, 0.55F);
        }
    }

    private static boolean hasVisiblePreviewElement(ClientPreviewStep previewStep) {
        return previewStep.elements().stream()
                .anyMatch(element -> element.renderType().equals(NeoForgePreviewRenderTypes.blockState)
                        || element.renderType().equals(NeoForgePreviewRenderTypes.fluidVolume)
                        || element.renderType().equals(NeoForgePreviewRenderTypes.fallbackBox));
    }

    private static Optional<BlockState> blockState(PreviewElement element) {
        if (!element.metadata().containsKey("state")) {
            return Optional.empty();
        }
        String stateText = element.metadata().get("state").asText();
        try {
            return Optional.of(BlockStateParser.parseForBlock(
                    BuiltInRegistries.BLOCK.asLookup(),
                    stateText,
                    false).blockState());
        } catch (CommandSyntaxException exception) {
            return Optional.empty();
        }
    }

    private static PreviewBlockAndTintGetter previewWorld(ClientLevel level, ClientBlueprintPreview preview) {
        Map<BlockPos, BlockState> states = new LinkedHashMap<>();
        for (ClientPreviewStep previewStep : preview.visiblePreviewSteps()) {
            for (PreviewElement element : previewStep.elements()) {
                if (element.renderType().equals(NeoForgePreviewRenderTypes.blockState)
                        || element.renderType().equals(NeoForgePreviewRenderTypes.fluidVolume)) {
                    blockState(element).ifPresent(state -> states.put(blockPos(element.position()), state));
                }
            }
        }
        return new PreviewBlockAndTintGetter(level, states);
    }

    private static BlockPos blockPos(Vec3i position) {
        return new BlockPos(position.x(), position.y(), position.z());
    }

    private static final class PreviewBlockAndTintGetter implements BlockAndTintGetter {
        private final ClientLevel level;
        private final Map<BlockPos, BlockState> previewStates;

        private PreviewBlockAndTintGetter(ClientLevel level, Map<BlockPos, BlockState> previewStates) {
            this.level = level;
            this.previewStates = Map.copyOf(previewStates);
        }

        @Override
        public float getShade(Direction direction, boolean shade) {
            return level.getShade(direction, shade);
        }

        @Override
        public LevelLightEngine getLightEngine() {
            return level.getLightEngine();
        }

        @Override
        public int getBlockTint(BlockPos position, ColorResolver colorResolver) {
            return level.getBlockTint(position, colorResolver);
        }

        @Override
        public BlockEntity getBlockEntity(BlockPos position) {
            return level.getBlockEntity(position);
        }

        @Override
        public BlockState getBlockState(BlockPos position) {
            return previewStates.getOrDefault(position, level.getBlockState(position));
        }

        @Override
        public FluidState getFluidState(BlockPos position) {
            return getBlockState(position).getFluidState();
        }

        @Override
        public int getHeight() {
            return level.getHeight();
        }

        @Override
        public int getMinBuildHeight() {
            return level.getMinBuildHeight();
        }

        @Override
        public ModelData getModelData(BlockPos position) {
            if (previewStates.containsKey(position)) {
                return ModelData.EMPTY;
            }
            return BlockAndTintGetter.super.getModelData(position);
        }
    }

    private static final class SectionTranslatedVertexConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private final PoseStack.Pose pose;
        private final int chunkOriginX;
        private final int chunkOriginY;
        private final int chunkOriginZ;

        private SectionTranslatedVertexConsumer(VertexConsumer delegate, PoseStack.Pose pose, BlockPos position) {
            this.delegate = delegate;
            this.pose = pose;
            this.chunkOriginX = position.getX() - (position.getX() & 15);
            this.chunkOriginY = position.getY() - (position.getY() & 15);
            this.chunkOriginZ = position.getZ() - (position.getZ() & 15);
        }

        @Override
        public VertexConsumer addVertex(float x, float y, float z) {
            delegate.addVertex(pose, x + chunkOriginX, y + chunkOriginY, z + chunkOriginZ);
            return this;
        }

        @Override
        public VertexConsumer setColor(int red, int green, int blue, int alpha) {
            delegate.setColor(red, green, blue, alpha);
            return this;
        }

        @Override
        public VertexConsumer setUv(float u, float v) {
            delegate.setUv(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv1(int u, int v) {
            delegate.setUv1(u, v);
            return this;
        }

        @Override
        public VertexConsumer setUv2(int u, int v) {
            delegate.setUv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer setNormal(float x, float y, float z) {
            delegate.setNormal(x, y, z);
            return this;
        }
    }
}
