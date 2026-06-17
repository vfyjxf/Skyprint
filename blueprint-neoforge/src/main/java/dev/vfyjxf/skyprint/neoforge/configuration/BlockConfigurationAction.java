package dev.vfyjxf.skyprint.neoforge.configuration;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementTarget;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

public interface BlockConfigurationAction {
    ResourceKey type();

    boolean supports(BlueprintNode node, BlueprintData payload);

    ValidationReport validate(
            PlacementContext<NeoForgePlacementTarget> context,
            PlacementStep step,
            BlueprintNode node,
            BlockPos position,
            BlockState state,
            BlueprintData payload);

    ConfigurationResult apply(
            PlacementContext<NeoForgePlacementTarget> context,
            PlacementStep step,
            BlueprintNode node,
            BlockPos position,
            BlockState state,
            BlueprintData payload);
}
