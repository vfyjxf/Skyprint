package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.interaction.PastePreview;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.event.RenderGuiEvent;

import java.util.ArrayList;
import java.util.List;

public final class BlueprintHudRenderer {
    private final BlueprintClientInteractionBridge bridge;

    public BlueprintHudRenderer(BlueprintClientInteractionBridge bridge) {
        this.bridge = bridge;
    }

    public void render(RenderGuiEvent.Post event) {
        Minecraft minecraft = Minecraft.getInstance();
        if (minecraft.player == null || !bridge.isBlueprintModeEnabled()) {
            return;
        }
        GuiGraphics graphics = event.getGuiGraphics();
        List<String> lines = BlueprintHudLines.create(bridge);
        if (lines.isEmpty()) {
            return;
        }
        if (bridge.viewMode() == BlueprintViewMode.planning) {
            renderPlanningOverlay(minecraft, graphics, lines);
            return;
        }
        renderCompactPanel(minecraft, graphics, lines);
    }

    private void renderPlanningOverlay(Minecraft minecraft, GuiGraphics graphics, List<String> lines) {
        int screenWidth = minecraft.getWindow().getGuiScaledWidth();
        int screenHeight = minecraft.getWindow().getGuiScaledHeight();
        String selected = bridge.selectedBlueprint().map(document -> document.name()).orElse("No blueprint selected");

        graphics.fill(0, 0, screenWidth, 30, 0xB0101418);
        graphics.fill(0, 30, screenWidth, 31, 0xE05CC8FF);
        graphics.drawString(minecraft.font, Component.literal("Skyprint Planning"), 10, 10, 0xFF5CC8FF, true);
        graphics.drawString(minecraft.font, Component.literal(fit(selected, minecraft.font, screenWidth / 2)), 132, 10,
                0xFFE9F2FA, true);
        graphics.drawString(
                minecraft.font,
                Component.literal(fit(bridge.statusMessage(), minecraft.font, screenWidth / 3)),
                Math.max(260, screenWidth - screenWidth / 3 - 12),
                10,
                0xFFB8C7D6,
                true);

        renderInfoPanel(minecraft, graphics, lines);
        bridge.currentPreview().ifPresent(preview -> renderLayerPanel(minecraft, graphics, screenWidth, preview));
        renderDirectionAxis(minecraft, graphics, screenWidth, screenHeight);
        renderCommandBar(minecraft, graphics, screenWidth, screenHeight);
        renderCenterGuide(graphics, screenWidth, screenHeight);
    }

    private void renderInfoPanel(Minecraft minecraft, GuiGraphics graphics, List<String> lines) {
        int left = 8;
        int top = 42;
        int panelWidth = 244;
        int panelHeight = Math.min(154, 22 + lines.size() * 11);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xA8101418);
        graphics.renderOutline(left, top, panelWidth, panelHeight, 0xCC5CC8FF);
        graphics.drawString(minecraft.font, Component.literal("Blueprint"), left + 8, top + 7, 0xFF5CC8FF, true);

        int y = top + 22;
        for (String line : visibleInfoLines(lines)) {
            graphics.drawString(minecraft.font, Component.literal(fit(line, minecraft.font, panelWidth - 16)), left + 8,
                    y, 0xFFE9F2FA, true);
            y += 11;
        }
    }

    private void renderLayerPanel(
            Minecraft minecraft,
            GuiGraphics graphics,
            int screenWidth,
            ClientBlueprintPreview preview) {
        PastePreview pastePreview = preview.preview();
        int panelWidth = 138;
        int left = screenWidth - panelWidth - 8;
        int top = 42;
        int rowHeight = 14;
        int panelHeight = Math.min(180, 28 + pastePreview.layers().size() * rowHeight);
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xA8101418);
        graphics.renderOutline(left, top, panelWidth, panelHeight, 0xCC5CC8FF);
        graphics.drawString(minecraft.font, Component.literal("Layers"), left + 8, top + 7, 0xFF5CC8FF, true);

        int y = top + 23;
        for (int layer : pastePreview.layers()) {
            boolean active = layer == pastePreview.activeLayer();
            int offset = pastePreview.layerOffsetFor(layer);
            String label = "L" + layer + (offset == 0 ? "" : offset > 0 ? " +" + offset : " " + offset);
            if (active) {
                graphics.fill(left + 6, y - 2, left + panelWidth - 6, y + rowHeight - 2, 0x6642BFEA);
            }
            graphics.drawString(minecraft.font, Component.literal(label), left + 10, y,
                    active ? 0xFFFFFFFF : 0xFFB8C7D6, true);
            y += rowHeight;
            if (y > top + panelHeight - rowHeight) {
                break;
            }
        }
    }

    private void renderDirectionAxis(Minecraft minecraft, GuiGraphics graphics, int screenWidth, int screenHeight) {
        BlueprintPlanningDirectionAxis axis = BlueprintPlanningDirectionAxis.fromYaw(bridge.planningViewYaw());
        int size = 88;
        int left = screenWidth - size - 10;
        int top = screenHeight - 150;
        int centerX = left + size / 2;
        int centerY = top + size / 2;
        graphics.fill(left, top, left + size, top + size, 0xA8101418);
        graphics.renderOutline(left, top, size, size, 0xCC5CC8FF);
        graphics.drawString(minecraft.font, Component.literal(bridge.planningCameraMode().displayName()), left + 8,
                top + 7, 0xFFE9F2FA, true);

        drawAxisLine(graphics, centerX, centerY, centerX, top + 22, 0xFF5CC8FF);
        drawAxisLine(graphics, centerX, centerY, left + 18, centerY, 0xFFFFD166);
        drawAxisLine(graphics, centerX, centerY, left + size - 18, centerY, 0xFF9BE564);
        drawAxisLine(graphics, centerX, centerY, centerX, top + size - 14, 0xFFB8C7D6);
        graphics.fill(centerX - 2, centerY - 2, centerX + 3, centerY + 3, 0xFFFFFFFF);

        graphics.drawString(minecraft.font, Component.literal("UP " + axis.forwardLabel()), centerX - 18, top + 24,
                0xFF5CC8FF, true);
        graphics.drawString(minecraft.font, Component.literal("L " + axis.leftLabel()), left + 8, centerY + 7,
                0xFFFFD166, true);
        graphics.drawString(minecraft.font, Component.literal("R " + axis.rightLabel()), centerX + 8, centerY + 7,
                0xFF9BE564, true);
        graphics.drawString(minecraft.font, Component.literal("DN " + axis.backwardLabel()), centerX - 18,
                top + size - 24, 0xFFB8C7D6, true);
    }

    private static void drawAxisLine(GuiGraphics graphics, int fromX, int fromY, int toX, int toY, int color) {
        int minX = Math.min(fromX, toX);
        int minY = Math.min(fromY, toY);
        int maxX = Math.max(fromX, toX);
        int maxY = Math.max(fromY, toY);
        if (fromX == toX) {
            graphics.fill(fromX, minY, fromX + 1, maxY + 1, color);
        } else if (fromY == toY) {
            graphics.fill(minX, fromY, maxX + 1, fromY + 1, color);
        }
    }

    private void renderCommandBar(Minecraft minecraft, GuiGraphics graphics, int screenWidth, int screenHeight) {
        int barHeight = 48;
        int top = screenHeight - barHeight;
        graphics.fill(0, top, screenWidth, screenHeight, 0xB0101418);
        graphics.fill(0, top - 1, screenWidth, top, 0xE05CC8FF);
        List<String> commands = List.of(
                "WASD camera",
                "F camera mode",
                "Arrows move blueprint",
                "Wheel zoom",
                "Right drag rotate",
                "I/O layer",
                "U/J height",
                "Ctrl/Cmd+Enter build",
                "Esc clear");
        int x = 10;
        int y = top + 9;
        for (String command : commands) {
            int width = minecraft.font.width(command) + 14;
            if (x + width > screenWidth - 10) {
                x = 10;
                y += 18;
            }
            graphics.fill(x, y - 3, x + width, y + 12, 0x663B4652);
            graphics.drawString(minecraft.font, Component.literal(command), x + 7, y, 0xFFE9F2FA, true);
            x += width + 6;
        }
    }

    private static void renderCenterGuide(GuiGraphics graphics, int screenWidth, int screenHeight) {
        int centerX = screenWidth / 2;
        int centerY = screenHeight / 2;
        graphics.fill(centerX - 7, centerY, centerX - 2, centerY + 1, 0xAA5CC8FF);
        graphics.fill(centerX + 3, centerY, centerX + 8, centerY + 1, 0xAA5CC8FF);
        graphics.fill(centerX, centerY - 7, centerX + 1, centerY - 2, 0xAA5CC8FF);
        graphics.fill(centerX, centerY + 3, centerX + 1, centerY + 8, 0xAA5CC8FF);
    }

    private static List<String> visibleInfoLines(List<String> lines) {
        List<String> visible = new ArrayList<>();
        for (String line : lines) {
            if (line.equals("Blueprint")
                    || line.startsWith("WASD ")
                    || line.startsWith("Wheel ")
                    || line.startsWith("I/O ")
                    || line.startsWith("U/J ")
                    || line.startsWith("Factory:")
                    || line.startsWith("V view")) {
                continue;
            }
            visible.add(line);
            if (visible.size() == 11) {
                break;
            }
        }
        return visible;
    }

    private static void renderCompactPanel(Minecraft minecraft, GuiGraphics graphics, List<String> lines) {
        int width = 0;
        for (String line : lines) {
            width = Math.max(width, minecraft.font.width(line));
        }
        int left = 8;
        int top = 8;
        int boxWidth = width + 12;
        int boxHeight = lines.size() * 11 + 8;
        graphics.fill(left, top, left + boxWidth, top + boxHeight, 0xA0101418);
        graphics.renderOutline(left, top, boxWidth, boxHeight, 0xFF5CC8FF);
        int y = top + 5;
        for (int index = 0; index < lines.size(); index++) {
            int color = index == 0 ? 0xFF5CC8FF : 0xFFE9F2FA;
            graphics.drawString(minecraft.font, Component.literal(lines.get(index)), left + 6, y, color, true);
            y += 11;
        }
    }

    private static String fit(String text, Font font, int maxWidth) {
        if (font.width(text) <= maxWidth) {
            return text;
        }
        String suffix = "...";
        int suffixWidth = font.width(suffix);
        StringBuilder builder = new StringBuilder(text);
        while (!builder.isEmpty() && font.width(builder.toString()) + suffixWidth > maxWidth) {
            builder.deleteCharAt(builder.length() - 1);
        }
        return builder + suffix;
    }
}
