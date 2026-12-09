package com.boran.signbuilder.client.screen;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class PaintBrushScreen extends Screen {

    private int startX;
    private int startY;
    private int gridWidth;
    private int gridHeight;
    private int customLabelY;
    private int panelWidth;
    private boolean isSmartFillEnabled;

    public PaintBrushScreen() {
        super(Component.translatable("gui.signbuilder.title"));
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        super.init();

        if (this.minecraft != null && this.minecraft.player != null) {
            ItemStack mainItem = this.minecraft.player.getMainHandItem();
            ItemStack offItem = this.minecraft.player.getOffhandItem();
            this.isSmartFillEnabled = (!mainItem.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).isEmpty() && mainItem.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getBoolean("IsSmartFill")) ||
                    (!offItem.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).isEmpty() && offItem.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getBoolean("IsSmartFill"));
        }

        String[] colorNames = {
                "color.signbuilder.white", "color.signbuilder.orange", "color.signbuilder.magenta", "color.signbuilder.light_blue",
                "color.signbuilder.yellow", "color.signbuilder.lime", "color.signbuilder.pink", "color.signbuilder.gray",
                "color.signbuilder.light_gray", "color.signbuilder.cyan", "color.signbuilder.purple", "color.signbuilder.blue",
                "color.signbuilder.brown", "color.signbuilder.green", "color.signbuilder.red", "color.signbuilder.black"
        };
        int[] colorCodes = {
                0xFFFFFF, 0xD87F33, 0xB24CD8, 0x6699D8, 0xE5E533, 0x7FCC19, 0xF27FA5, 0x4C4C4C,
                0x999999, 0x4C7F99, 0x7F3FB2, 0x334CB2, 0x664C33, 0x667F33, 0xCF2323, 0x191919
        };

        ItemStack brush = this.minecraft.player.getMainHandItem();
        int[] customColors = new int[0];
        if (!brush.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).isEmpty() && brush.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().contains("CustomColors")) {
            customColors = brush.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getIntArray("CustomColors");
        }

        int columns = this.width >= 240 ? 8 : 4;
        int standardRows = 16 / columns;
        int customRows = (customColors.length + 2 + columns - 1) / columns;
        int buttonSize = 24;
        int spacing = 4;
        while (buttonSize > 8 && ((standardRows + customRows) * (buttonSize + spacing) + 94 > height
                || columns * (buttonSize + spacing) + 24 > width)) {
            buttonSize--;
            spacing = Math.max(2, buttonSize / 6);
        }

        int step = buttonSize + spacing;
        gridWidth = columns * step - spacing;
        gridHeight = (standardRows + customRows) * step - 2 * spacing + 20;
        panelWidth = Math.min(width - 8, Math.max(212, gridWidth + 24));
        startX = (width - gridWidth) / 2;
        startY = (height - gridHeight + 6) / 2;
        customLabelY = startY + standardRows * step - spacing + 3;

        for (int i = 0; i < colorCodes.length; i++) {
            int x = startX + i % columns * step;
            int y = startY + i / columns * step;
            addRenderableWidget(new ColorButton(x, y, buttonSize, buttonSize, colorNames[i], colorCodes[i], i));
        }

        int customY = customLabelY + 17;
        addRenderableWidget(new RainbowButton(startX, customY, buttonSize, buttonSize));
        for (int i = 0; i < customColors.length; i++) {
            int index = i + 1;
            addRenderableWidget(new CustomColorButton(startX + index % columns * step, customY + index / columns * step,
                    buttonSize, buttonSize, customColors[i], this));
        }
        int addIndex = customColors.length + 1;
        addRenderableWidget(new AddColorButton(startX + addIndex % columns * step, customY + addIndex / columns * step,
                buttonSize, buttonSize, this));

        addRenderableWidget(new SignBuilderUi.ActionButton(startX, startY + gridHeight + 8, gridWidth, 20,
                Component.translatable("gui.signbuilder.select_material"), true,
                () -> Minecraft.getInstance().setScreen(new MaterialPickerScreen(this))));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        int panelX = (width - panelWidth) / 2;
        int panelY = startY - 44;
        Component smartFill = Component.translatable("gui.signbuilder.smart_fill").copy().append(" · ")
                .append(Component.translatable(isSmartFillEnabled ? "gui.signbuilder.on" : "gui.signbuilder.off"));
        SignBuilderUi.drawPanel(graphics, panelX, panelY, panelWidth, gridHeight + 80);
        SignBuilderUi.drawHeader(graphics, font, panelX + 1, panelY + 1, panelWidth - 2, title, smartFill);
        SignBuilderUi.drawSectionLabel(graphics, font, Component.translatable("gui.signbuilder.palette.standard"),
                startX, startY - 16, gridWidth);
        SignBuilderUi.drawSectionLabel(graphics, font, Component.translatable("gui.signbuilder.palette.custom"),
                startX, customLabelY, gridWidth);
        super.render(graphics, mouseX, mouseY, partialTick);
    }

    private static class ColorButton extends AbstractButton {
        private final int colorHex; private final int colorIndex;
        public ColorButton(int x, int y, int width, int height, String colorName, int colorHex, int colorIndex) {
            super(x, y, width, height, Component.translatable(colorName));
            this.colorHex = colorHex; this.colorIndex = colorIndex;
            this.setTooltip(Tooltip.create(Component.translatable(colorName).withStyle(Style.EMPTY.withColor(colorHex))));
        }
        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) { renderColorButton(graphics, this.getX(), this.getY(), this.width, this.height, this.colorHex, this.isHoveredOrFocused()); }
        @Override
        public void onPress() {
            com.boran.signbuilder.network.ModMessages.sendToServer(new com.boran.signbuilder.network.BrushColorPacket(this.colorIndex, false));
            net.minecraft.client.Minecraft.getInstance().setScreen(null);
        }
        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) { this.defaultButtonNarrationText(output); }
    }

    private static class RainbowButton extends AbstractButton {
        public RainbowButton(int x, int y, int width, int height) {
            super(x, y, width, height, Component.translatable("color.signbuilder.rainbow"));
            this.setTooltip(Tooltip.create(Component.translatable("color.signbuilder.rainbow").withStyle(Style.EMPTY.withColor(0xFF55FF))));
        }
        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            float hue = (Minecraft.getInstance().level.getGameTime() % 120) / 120f;
            renderColorButton(graphics, this.getX(), this.getY(), this.width, this.height, java.awt.Color.HSBtoRGB(hue, 1.0f, 1.0f) & 0xFFFFFF, this.isHoveredOrFocused());
            SignBuilderUi.drawCenteredStringNoShadow(graphics, Minecraft.getInstance().font, "R", this.getX() + this.width / 2, this.getY() + (this.height - 8) / 2, 0xFFFFFF);
        }
        @Override
        public void onPress() {
            com.boran.signbuilder.network.ModMessages.sendToServer(new com.boran.signbuilder.network.BrushColorPacket(-1, false));
            net.minecraft.client.Minecraft.getInstance().setScreen(null);
        }
        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) { this.defaultButtonNarrationText(output); }
    }

    private static class CustomColorButton extends AbstractButton {
        private final int colorHex; private final PaintBrushScreen parentScreen;
        public CustomColorButton(int x, int y, int width, int height, int colorHex, PaintBrushScreen parentScreen) {
            super(x, y, width, height, Component.literal(""));
            this.colorHex = colorHex; this.parentScreen = parentScreen;
            this.setTooltip(Tooltip.create(Component.empty().append(Component.literal("#" + String.format("%06X", colorHex).toUpperCase()).withStyle(Style.EMPTY.withColor(colorHex))).append("\n").append(Component.translatable("gui.signbuilder.right_click_to_delete").withStyle(Style.EMPTY.withColor(0xAAAAAA)))));
        }
        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) { renderColorButton(graphics, this.getX(), this.getY(), this.width, this.height, this.colorHex, this.isHoveredOrFocused()); }
        @Override
        public void onPress() {
            com.boran.signbuilder.network.ModMessages.sendToServer(new com.boran.signbuilder.network.BrushColorPacket(this.colorHex, false));
            net.minecraft.client.Minecraft.getInstance().setScreen(null);
        }
        @Override
        public boolean mouseClicked(double mouseX, double mouseY, int button) {
            if (this.active && this.visible && this.isHovered && button == 1) { removeThisColor(); return true; }
            return super.mouseClicked(mouseX, mouseY, button);
        }
        private void removeThisColor() {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null) return;
            ItemStack brush = mc.player.getMainHandItem();
            if (!brush.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).isEmpty() && brush.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().contains("CustomColors")) {
                List<Integer> newColors = new ArrayList<>();
                boolean removed = false;
                for (int c : brush.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getIntArray("CustomColors")) {
                    if (!removed && c == this.colorHex) { removed = true; continue; }
                    newColors.add(c);
                }
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, brush, t -> t.putIntArray("CustomColors", newColors.stream().mapToInt(i -> i).toArray()));
                com.boran.signbuilder.network.ModMessages.sendToServer(new com.boran.signbuilder.network.BrushColorPacket(this.colorHex, false, true));
                parentScreen.rebuildWidgets();
            }
        }
        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) { this.defaultButtonNarrationText(output); }
    }

    private static class AddColorButton extends AbstractButton {
        private final PaintBrushScreen parentScreen;
        public AddColorButton(int x, int y, int width, int height, PaintBrushScreen parentScreen) {
            super(x, y, width, height, Component.literal("+"));
            this.parentScreen = parentScreen;
            this.setTooltip(Tooltip.create(Component.translatable("gui.signbuilder.color_picker.add_color")));
        }
        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            graphics.fill(this.getX() - 1, this.getY() - 1, this.getX() + this.width + 1, this.getY() + 1, 0xFF373737);
            graphics.fill(this.getX() - 1, this.getY() - 1, this.getX() + 1, this.getY() + this.height + 1, 0xFF373737);
            graphics.fill(this.getX() - 1, this.getY() + this.height, this.getX() + this.width + 1, this.getY() + this.height + 1, 0xFFFFFFFF);
            graphics.fill(this.getX() + this.width, this.getY() - 1, this.getX() + this.width + 1, this.getY() + this.height + 1, 0xFFFFFFFF);
            graphics.fill(this.getX(), this.getY(), this.getX() + this.width, this.getY() + this.height, 0xFF000000);
            graphics.fill(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1, 0xFF555555);
            if (this.isHoveredOrFocused()) {
                graphics.fillGradient(this.getX() + 1, this.getY() + 1, this.getX() + this.width - 1, this.getY() + this.height - 1, 0x60FFFFFF, 0x10FFFFFF);
                graphics.renderOutline(this.getX() - 2, this.getY() - 2, this.width + 4, this.height + 4, 0xCCFFFFFF);
            }
            SignBuilderUi.drawCenteredStringNoShadow(graphics, Minecraft.getInstance().font, "+", this.getX() + this.width / 2, this.getY() + (this.height - 8) / 2, 0xFFFFFF);
        }
        @Override
        public void onPress() { Minecraft.getInstance().setScreen(new ColorPickerScreen(Minecraft.getInstance().player.getMainHandItem(), parentScreen)); }
        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) { this.defaultButtonNarrationText(output); }
    }

    private static void renderColorButton(GuiGraphics graphics, int x, int y, int width, int height, int colorHex, boolean isHovered) {
        graphics.fill(x - 1, y - 1, x + width + 1, y + height + 1, 0xFF0C1015);
        graphics.fill(x, y, x + width, y + height, 0xFF788493);
        graphics.fill(x + 1, y + 1, x + width - 1, y + height - 1, 0xFF000000 | colorHex);
        if (isHovered) {
            graphics.fillGradient(x + 1, y + 1, x + width - 1, y + height - 1, 0x42FFFFFF, 0x08FFFFFF);
            graphics.renderOutline(x - 2, y - 2, width + 4, height + 4, SignBuilderUi.ACCENT);
        }
    }
}
