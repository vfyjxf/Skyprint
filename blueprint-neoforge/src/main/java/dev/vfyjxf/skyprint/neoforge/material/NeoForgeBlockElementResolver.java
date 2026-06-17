package dev.vfyjxf.skyprint.neoforge.material;

import dev.vfyjxf.skyprint.api.material.MaterialResolver;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.material.ElementKey;
import dev.vfyjxf.skyprint.core.material.ElementRequirement;
import dev.vfyjxf.skyprint.core.material.MaterialRequirement;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.placement.PlacementRequest;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationContext;
import dev.vfyjxf.skyprint.neoforge.configuration.BlockConfigurationParser;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeBlockPlacementAdapter;

import com.mojang.brigadier.exceptions.CommandSyntaxException;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

public final class NeoForgeBlockElementResolver implements MaterialResolver {
    private final Map<String, BlueprintNode> nodesById;

    public NeoForgeBlockElementResolver(Iterable<BlueprintNode> nodes) {
        Objects.requireNonNull(nodes, "nodes");
        this.nodesById = StreamSupport.stream(nodes.spliterator(), false)
                .collect(Collectors.toUnmodifiableMap(BlueprintNode::id, Function.identity(), (left, right) -> left));
    }

    @Override
    public ResourceKey nodeType() {
        return NeoForgeBlockPlacementAdapter.nodeTypeKey;
    }

    @Override
    public boolean supports(PlacementRequest request, PlacementStep step) {
        return step.nodeType().equals(nodeType())
                && (step.type() == PlacementStepType.placeNode || step.type() == PlacementStepType.configureNode);
    }

    @Override
    public List<MaterialRequirement> resolve(PlacementRequest request, PlacementStep step) {
        BlueprintNode node = nodesById.get(step.nodeId());
        if (node == null) {
            return List.of();
        }
        if (step.type() == PlacementStepType.configureNode) {
            List<MaterialRequirement> requirements = new ArrayList<>();
            for (BlockConfigurationContext configuration : BlockConfigurationParser.parse(node.config())) {
                requirements.add(MaterialRequirement.element(ElementRequirement.nonConsumed(
                        ElementKey.capability(ResourceKey.parse(configuration.type().toString())),
                        1)));
            }
            return requirements;
        }
        if (step.type() != PlacementStepType.placeNode) {
            return List.of();
        }
        Optional<BlockState> state = blockState(node);
        if (state.isPresent()) {
            ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.get().getBlock());
            ResourceKey blockKey = ResourceKey.parse(key.toString());
            return List.of(MaterialRequirement.element(new ElementRequirement(
                    ElementKey.block(blockKey),
                    1,
                    false,
                    "player_placement",
                    Map.of("state", node.config().has("state")
                            ? node.config().required("state")
                            : BlueprintData.string(state.get().toString())))));
        }
        if (node.config().has("block")) {
            return List.of(MaterialRequirement.element(ElementRequirement.consumed(
                    ElementKey.block(ResourceKey.parse(node.config().required("block").asText())),
                    1)));
        }
        if (node.config().has("state")) {
            String stateText = node.config().required("state").asText();
            int propertiesStart = stateText.indexOf('[');
            String blockId = propertiesStart < 0 ? stateText : stateText.substring(0, propertiesStart);
            return List.of(MaterialRequirement.element(ElementRequirement.consumed(
                    ElementKey.block(ResourceKey.parse(blockId)),
                    1)));
        }
        return List.of();
    }

    private static Optional<BlockState> blockState(BlueprintNode node) {
        if (node.config().has("state")) {
            try {
                return Optional.of(BlockStateParser.parseForBlock(
                        BuiltInRegistries.BLOCK.asLookup(),
                        node.config().required("state").asText(),
                        false).blockState());
            } catch (CommandSyntaxException exception) {
                return Optional.empty();
            }
        }
        if (node.config().has("block")) {
            ResourceLocation location = ResourceLocation.tryParse(node.config().required("block").asText());
            if (location == null || !BuiltInRegistries.BLOCK.containsKey(location)) {
                return Optional.empty();
            }
            return Optional.of(BuiltInRegistries.BLOCK.get(location).defaultBlockState());
        }
        return Optional.empty();
    }
}
