package dev.vfyjxf.skyprint.neoforge.configuration;

import dev.vfyjxf.skyprint.api.placement.PlacementContext;
import dev.vfyjxf.skyprint.core.data.BlueprintData;
import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;
import dev.vfyjxf.skyprint.neoforge.data.BlueprintNbtData;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeBlockConfigurationRequest;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgeConstructionResult;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementDiagnostics;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementTarget;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.block.state.BlockState;

public final class BlockEntityDataConfigurationAction implements BlockConfigurationAction {
    @Override
    public ResourceKey type() {
        return BlockConfigurationParser.blockEntityDataType;
    }

    @Override
    public boolean supports(BlueprintNode node, BlueprintData payload) {
        return true;
    }

    @Override
    public ValidationReport validate(
            PlacementContext<NeoForgePlacementTarget> context,
            PlacementStep step,
            BlueprintNode node,
            BlockPos position,
            BlockState state,
            BlueprintData payload) {
        ValidationReport report = ValidationReport.empty();
        CompoundTag data = BlueprintNbtData.toCompound(payload);
        ValidationReport targetReport = context.target().builder().validateConfiguration(
                context,
                NeoForgeBlockConfigurationRequest.of(step, position, state, type(), data));
        targetReport.diagnostics().forEach(report::add);
        return report;
    }

    @Override
    public ConfigurationResult apply(
            PlacementContext<NeoForgePlacementTarget> context,
            PlacementStep step,
            BlueprintNode node,
            BlockPos position,
            BlockState state,
            BlueprintData payload) {
        CompoundTag data = BlueprintNbtData.toCompound(payload);
        NeoForgeConstructionResult result = context.target().builder().configure(
                context,
                NeoForgeBlockConfigurationRequest.of(step, position, state, type(), data));
        if (!result.successful()) {
            ValidationReport report = ValidationReport.empty();
            report.add(NeoForgePlacementDiagnostics.error(
                    result.failureCode(),
                    result.failureMessage() + "; action=" + type(),
                    step));
            return ConfigurationResult.failed(report);
        }
        return ConfigurationResult.applied(type().toString());
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
