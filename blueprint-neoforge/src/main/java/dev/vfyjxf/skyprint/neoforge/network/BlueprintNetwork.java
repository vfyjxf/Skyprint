package dev.vfyjxf.skyprint.neoforge.network;

import dev.vfyjxf.skyprint.core.id.ResourceKey;
import dev.vfyjxf.skyprint.core.interaction.ClipboardMode;
import dev.vfyjxf.skyprint.core.interaction.PlacementIntent;
import dev.vfyjxf.skyprint.core.math.Transform;
import dev.vfyjxf.skyprint.core.math.Vec3i;
import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.storage.BlueprintStorage;
import dev.vfyjxf.skyprint.neoforge.BlueprintDevelopmentLibrary;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementMessages;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementScheduler;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementSummary;
import dev.vfyjxf.skyprint.neoforge.placement.NeoForgePlacementTarget;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import java.util.Optional;

public final class BlueprintNetwork {
    private BlueprintNetwork() {
    }

    @SubscribeEvent
    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        event.registrar("1")
                .playToServer(BlueprintBuildRequestPayload.payloadType, BlueprintBuildRequestPayload.streamCodec,
                        BlueprintNetwork::handleBuildRequest);
    }

    private static void handleBuildRequest(BlueprintBuildRequestPayload payload, IPayloadContext context) {
        if (!(context.player() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        Optional<BlueprintDocument> document = documentFromPayload(payload, player);
        if (document.isEmpty()) {
            player.displayClientMessage(Component.literal("Unknown blueprint: " + payload.blueprintId()), true);
            return;
        }
        PlacementIntent intent = toPlacementIntent(document.get(), payload);
        NeoForgePlacementSummary summary = NeoForgePlacementScheduler.start(
                player,
                new NeoForgePlacementTarget(level, player),
                intent);
        NeoForgePlacementMessages.send(player, summary, "Blueprint build started: ", "Blueprint blocked: ");
    }

    public static PlacementIntent toPlacementIntent(BlueprintDocument document, BlueprintBuildRequestPayload payload) {
        return new PlacementIntent(
                document,
                new Vec3i(payload.anchor().getX(), payload.anchor().getY(), payload.anchor().getZ()),
                new Transform(
                        new Vec3i(0, 0, 0),
                        payload.rotation(),
                        payload.mirror()),
                ClipboardMode.copy,
                payload.layerOffsets());
    }

    private static Optional<BlueprintDocument> documentFromPayload(
            BlueprintBuildRequestPayload payload,
            ServerPlayer player) {
        if (payload.documentJson() != null) {
            try {
                return Optional.of(BlueprintStorage.fromJson(payload.documentJson()));
            } catch (IllegalArgumentException exception) {
                player.displayClientMessage(Component.literal("Invalid blueprint payload. See chat."), true);
                player.displayClientMessage(Component.literal("Invalid blueprint payload: " + exception.getMessage()),
                        false);
                return Optional.empty();
            }
        }
        ResourceKey blueprintId = ResourceKey.parse(payload.blueprintId().toString());
        return BlueprintDevelopmentLibrary.find(blueprintId);
    }
}
