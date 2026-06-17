package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.state.BlockState;

public final class NeoForgePlacementDiagnostics {
    private NeoForgePlacementDiagnostics() {
    }

    public static Diagnostic error(String code, String message, PlacementStep step) {
        return new Diagnostic(DiagnosticSeverity.error, code, message + " [" + context(step) + "]",
                location(step));
    }

    public static Diagnostic warning(String code, String message, PlacementStep step) {
        return new Diagnostic(DiagnosticSeverity.warning, code, message + " [" + context(step) + "]",
                location(step));
    }

    public static Diagnostic withStepContext(Diagnostic diagnostic, PlacementStep step) {
        String message = diagnostic.message().contains("step=")
                ? diagnostic.message()
                : diagnostic.message() + " [" + context(step) + "]";
        String location = diagnostic.location().isBlank()
                ? location(step)
                : diagnostic.location() + " " + location(step);
        return new Diagnostic(diagnostic.severity(), diagnostic.code(), message, location);
    }

    public static String context(PlacementStep step) {
        BlockPos position = position(step);
        return "step=" + step.id()
                + ", node=" + step.nodeId()
                + ", type=" + step.type()
                + ", phase=" + step.phase()
                + ", round=" + step.round()
                + ", layer=" + step.sourceLayer()
                + ", position=" + positionString(position)
                + ", strategy=" + step.strategy();
    }

    public static String location(PlacementStep step) {
        return "step:" + step.id()
                + " node:" + step.nodeId()
                + " pos:" + positionString(position(step))
                + " phase:" + step.phase()
                + " round:" + step.round();
    }

    public static BlockPos position(PlacementStep step) {
        return new BlockPos(step.position().x(), step.position().y(), step.position().z());
    }

    public static String blockKey(BlockState state) {
        ResourceLocation key = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return key == null ? state.toString() : key.toString();
    }

    public static String positionString(BlockPos position) {
        return position.getX() + " " + position.getY() + " " + position.getZ();
    }
}
