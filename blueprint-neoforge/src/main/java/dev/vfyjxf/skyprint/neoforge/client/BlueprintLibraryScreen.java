package dev.vfyjxf.skyprint.neoforge.client;

import dev.vfyjxf.skyprint.core.model.BlueprintDocument;
import dev.vfyjxf.skyprint.core.model.BlueprintNode;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;

public final class BlueprintLibraryScreen extends Screen {
    private final BlueprintClientInteractionBridge bridge;

    public BlueprintLibraryScreen(BlueprintClientInteractionBridge bridge) {
        super(Component.literal("Blueprint Library"));
        this.bridge = bridge;
    }

    @Override
    protected void init() {
        int panelWidth = 260;
        int left = (width - panelWidth) / 2;
        int y = 52;
        if (bridge.selectedBlueprint().isPresent()) {
            addRenderableWidget(Button.builder(
                    Component.literal("Clear selected blueprint"),
                    button -> {
                        bridge.clearSelectedBlueprint();
                        onClose();
                    }).bounds(left, y, panelWidth, 22).build());
            y += 28;
        }
        List<BlueprintDocument> documents = bridge.library().documents();
        for (BlueprintDocument document : documents) {
            addRenderableWidget(Button.builder(
                    Component.literal(document.name() + "  " + summary(document)),
                    button -> {
                        bridge.selectBlueprint(document);
                        onClose();
                    }).bounds(left, y, panelWidth, 22).build());
            y += 28;
        }
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        renderTransparentBackground(graphics);
        int panelWidth = 300;
        int panelHeight = 88 + bridge.library().documents().size() * 28;
        int left = (width - panelWidth) / 2;
        int top = 24;
        graphics.fill(left, top, left + panelWidth, top + panelHeight, 0xD0101418);
        graphics.renderOutline(left, top, panelWidth, panelHeight, 0xFF5CC8FF);
        graphics.drawCenteredString(font, title, width / 2, top + 12, 0xFFFFFFFF);
        graphics.drawCenteredString(
                font,
                Component.literal("Select a blueprint and place it from the factory planning view"),
                width / 2,
                top + 28,
                0xFFB8C7D6);
        graphics.drawCenteredString(
                font,
                Component.literal("WASD camera  Arrows move blueprint  I/O layers  Esc clear"),
                width / 2,
                top + 40,
                0xFF8FA6B8);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private static String summary(BlueprintDocument document) {
        List<BlueprintNode> nodes = document.modules().getFirst().nodes();
        String layers = nodes.stream()
                .map(node -> node.position().y())
                .distinct()
                .sorted(Comparator.naturalOrder())
                .map(String::valueOf)
                .collect(Collectors.joining("/"));
        return nodes.size() + "b L" + layers;
    }
}
