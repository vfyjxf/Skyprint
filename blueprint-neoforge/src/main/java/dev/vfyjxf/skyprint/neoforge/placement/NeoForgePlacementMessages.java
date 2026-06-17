package dev.vfyjxf.skyprint.neoforge.placement;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

public final class NeoForgePlacementMessages {
    private NeoForgePlacementMessages() {
    }

    public static String prefix(NeoForgePlacementSummary summary, String successPrefix, String failurePrefix) {
        return summary.successful() ? successPrefix : failurePrefix;
    }

    public static String fullMessage(NeoForgePlacementSummary summary, String successPrefix, String failurePrefix) {
        return prefix(summary, successPrefix, failurePrefix) + summary.message();
    }

    public static String shortMessage(NeoForgePlacementSummary summary, String successPrefix, String failurePrefix) {
        if (summary.successful()) {
            return successPrefix + summary.applied() + " applied, " + summary.verified() + " verified";
        }
        return failurePrefix + summary.failed() + " failed, " + summary.blocked() + " blocked. See chat.";
    }

    public static void send(ServerPlayer player, NeoForgePlacementSummary summary, String successPrefix,
            String failurePrefix) {
        player.displayClientMessage(Component.literal(shortMessage(summary, successPrefix, failurePrefix)), true);
        if (!summary.successful() || fullMessage(summary, successPrefix, failurePrefix).length() > 120) {
            player.displayClientMessage(Component.literal(fullMessage(summary, successPrefix, failurePrefix)), false);
        }
    }
}
