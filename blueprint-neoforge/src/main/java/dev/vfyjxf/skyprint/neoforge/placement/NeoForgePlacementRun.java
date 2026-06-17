package dev.vfyjxf.skyprint.neoforge.placement;

import dev.vfyjxf.skyprint.api.execution.PlacementSession;
import dev.vfyjxf.skyprint.api.execution.PlacementSessionSnapshot;
import dev.vfyjxf.skyprint.api.execution.PlacementStepExecution;
import dev.vfyjxf.skyprint.api.execution.PlacementStepStatus;
import dev.vfyjxf.skyprint.core.placement.PlacementStep;
import dev.vfyjxf.skyprint.core.placement.PlacementStepType;
import dev.vfyjxf.skyprint.core.validation.Diagnostic;
import dev.vfyjxf.skyprint.core.validation.DiagnosticSeverity;
import dev.vfyjxf.skyprint.core.validation.ValidationReport;

import net.minecraft.core.BlockPos;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class NeoForgePlacementRun {
    private final PlacementSession<NeoForgePlacementTarget> session;
    private final Map<String, Long> readyTicks = new HashMap<>();
    private final LinkedHashMap<BlockPos, NeoForgeBlockSnapshot> blockSnapshots = new LinkedHashMap<>();
    private final ValidationReport transactionDiagnostics = ValidationReport.empty();
    private NeoForgeElementSourceSnapshot sourceSnapshot;
    private boolean sourceSnapshotCaptured;
    private boolean aborted;

    public NeoForgePlacementRun(PlacementSession<NeoForgePlacementTarget> session) {
        this.session = Objects.requireNonNull(session, "session");
    }

    public PlacementSessionSnapshot snapshot() {
        return session.snapshot();
    }

    public boolean complete() {
        return aborted || snapshot().complete();
    }

    public NeoForgePlacementSummary summary() {
        return NeoForgePlacementSummary.from(snapshot(), transactionDiagnostics);
    }

    public boolean tick(long gameTime) {
        if (aborted) {
            return false;
        }
        boolean advanced = false;
        while (true) {
            Optional<PlacementStep> readyStep = session.nextReadyStep(step -> eligible(step, gameTime));
            if (readyStep.isEmpty()) {
                session.advance(step -> false);
                return advanced;
            }
            captureSnapshot(readyStep.get());
            Optional<PlacementStepExecution> execution = session
                    .advance(step -> step.id().equals(readyStep.get().id()));
            if (execution.isEmpty()) {
                return advanced;
            }
            advanced = true;
            if (execution.get().status() == PlacementStepStatus.failed) {
                rollback(execution.get());
                return true;
            }
            if (snapshot().successful()) {
                commitTransaction();
                return true;
            }
        }
    }

    private void captureSnapshot(PlacementStep step) {
        if (!mutatesWorld(step)) {
            return;
        }
        if (!sourceSnapshotCaptured) {
            sourceSnapshot = session.context().target().sources().snapshot();
            sourceSnapshotCaptured = true;
        }
        BlockPos position = NeoForgePlacementDiagnostics.position(step);
        if (blockSnapshots.containsKey(position)) {
            return;
        }
        Optional<NeoForgeBlockSnapshot> snapshot = session.context().target().world().snapshot(position);
        if (snapshot.isEmpty()) {
            transactionDiagnostics.add(NeoForgePlacementDiagnostics.warning(
                    "placement_snapshot_unavailable",
                    "No restorable world snapshot was available before mutating "
                            + NeoForgePlacementDiagnostics.positionString(position),
                    step));
            return;
        }
        blockSnapshots.put(position, snapshot.get());
    }

    private void rollback(PlacementStepExecution failedExecution) {
        List<NeoForgeBlockSnapshot> snapshots = new ArrayList<>(blockSnapshots.values());
        Collections.reverse(snapshots);
        for (NeoForgeBlockSnapshot snapshot : snapshots) {
            if (!session.context().target().world().restore(snapshot)) {
                transactionDiagnostics.add(error(
                        "placement_rollback_failed",
                        "Failed to restore " + NeoForgePlacementDiagnostics.positionString(snapshot.position())
                                + " after " + failedExecution.step().id() + " failed",
                        NeoForgePlacementDiagnostics.location(failedExecution.step())));
            }
        }
        if (sourceSnapshotCaptured
                && !session.context().target().sources().restore(sourceSnapshot)) {
            transactionDiagnostics.add(error(
                    "element_rollback_failed",
                    "Failed to restore element sources after " + failedExecution.step().id() + " failed",
                    NeoForgePlacementDiagnostics.location(failedExecution.step())));
        }
        transactionDiagnostics.add(NeoForgePlacementDiagnostics.error(
                "placement_transaction_rolled_back",
                "Rolled back " + blockSnapshots.size() + " world positions after placement failure",
                failedExecution.step()));
        aborted = true;
    }

    private void commitTransaction() {
        blockSnapshots.clear();
        sourceSnapshot = null;
        sourceSnapshotCaptured = false;
    }

    private static boolean mutatesWorld(PlacementStep step) {
        return step.type() == PlacementStepType.placeNode
                || step.type() == PlacementStepType.configureNode;
    }

    private boolean eligible(PlacementStep step, long gameTime) {
        long readyTick = readyTicks.computeIfAbsent(step.id(), ignored -> readyTick(gameTime, step.minDelayTicks()));
        int lowestRound = session.readySteps().stream()
                .mapToInt(PlacementStep::round)
                .min()
                .orElse(step.round());
        return step.round() == lowestRound && gameTime >= readyTick;
    }

    private static long readyTick(long gameTime, int delayTicks) {
        return gameTime >= Long.MAX_VALUE - delayTicks ? Long.MAX_VALUE : gameTime + delayTicks;
    }

    private static Diagnostic error(String code, String message, String location) {
        return new Diagnostic(DiagnosticSeverity.error, code, message, location);
    }
}
