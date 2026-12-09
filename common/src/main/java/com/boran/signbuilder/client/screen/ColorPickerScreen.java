package com.boran.signbuilder.client.screen;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;


public class ColorPickerScreen extends Screen {
    private final ItemStack brushStack;
    private final Screen parentScreen;
    private final java.util.function.Consumer<Integer> onColorSelected;

    private float hue = 0.0f;
    private float saturation = 1.0f;
    private float brightness = 1.0f;
    private int selectedColorHex = 0xFF0000;

    private boolean draggingSatBri = false;
    private boolean draggingHue = false;
    private boolean isUpdatingInputs = false;
    private float layoutScale = 1.0F;

    private EditBox rInput, gInput, bInput, hexInput;
    private int footerButtonY;
    private int footerButtonHeight;

    public ColorPickerScreen(ItemStack brushStack, Screen parentScreen) {
        this(brushStack, parentScreen, null);
    }

    public ColorPickerScreen(int initialColor, Screen parentScreen, java.util.function.Consumer<Integer> onColorSelected) {
        this(ItemStack.EMPTY, parentScreen, onColorSelected);
        this.selectedColorHex = initialColor & 0xFFFFFF;
        float[] hsb = com.boran.signbuilder.util.RainbowColorHelper.rgbToHsb((selectedColorHex >> 16) & 0xFF, (selectedColorHex >> 8) & 0xFF, selectedColorHex & 0xFF, null);
        this.hue = hsb[0];
        this.saturation = hsb[1];
        this.brightness = hsb[2];
    }

    public ColorPickerScreen(ItemStack brushStack, Screen parentScreen, java.util.function.Consumer<Integer> onColorSelected) {
        super(Component.translatable("gui.signbuilder.color_picker.title"));
        this.brushStack = brushStack != null ? brushStack : ItemStack.EMPTY;
        this.parentScreen = parentScreen;
        this.onColorSelected = onColorSelected;

        if (!this.brushStack.isEmpty()) {
            CompoundTag tag = this.brushStack.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();
            if (tag.contains("SelectedColor")) {
                int savedColor = tag.getInt("SelectedColor");
                if (savedColor > 15) {
                    this.selectedColorHex = savedColor & 0xFFFFFF;
                    float[] hsb = com.boran.signbuilder.util.RainbowColorHelper.rgbToHsb((selectedColorHex >> 16) & 0xFF, (selectedColorHex >> 8) & 0xFF, selectedColorHex & 0xFF, null);
                    this.hue = hsb[0];
                    this.saturation = hsb[1];
                    this.brightness = hsb[2];
                }
            }
        }
    }

    @Override
    protected void init() {
        this.layoutScale = Math.min(1.0F, Math.min((this.width - 24.0F) / 208.0F, (this.height - 30.0F) / 228.0F));
        this.layoutScale = Math.max(0.35F, this.layoutScale);
        int centerX = this.width / 2;
        int centerY = this.height / 2;
        Component addColorText = Component.translatable("gui.signbuilder.color_picker.add_color");
        Component doneText = Component.translatable("gui.signbuilder.color_picker.done");
        Component cancelText = Component.translatable("gui.signbuilder.color_picker.cancel");
        int footerWidth = scaled(180);
        int footerX = centerX - footerWidth / 2;
        int buttonGap = scaled(6);
        int secondaryWidth = (footerWidth - buttonGap) / 2;
        footerButtonHeight = Math.max(12, scaled(18));
        int addButtonY = getHexInputY(centerY) + getRgbInputHeight() + scaled(5);
        footerButtonY = this.brushStack.isEmpty() ? addButtonY : addButtonY + footerButtonHeight + scaled(3);

        if (!this.brushStack.isEmpty()) {
            addRenderableWidget(new SignBuilderUi.ActionButton(footerX, addButtonY, footerWidth, footerButtonHeight,
                    addColorText, false, () -> {
                addCustomColorToBrush();
                com.boran.signbuilder.network.ModMessages.sendToServer(
                        new com.boran.signbuilder.network.BrushColorPacket(this.selectedColorHex, true));
                if (this.minecraft != null) this.minecraft.setScreen(this.parentScreen);
            }));
        }

        addRenderableWidget(new SignBuilderUi.ActionButton(footerX, footerButtonY, secondaryWidth, footerButtonHeight,
                cancelText, false, () -> {
            if (this.minecraft != null) this.minecraft.setScreen(this.parentScreen);
        }));
        addRenderableWidget(new SignBuilderUi.ActionButton(footerX + secondaryWidth + buttonGap, footerButtonY,
                footerWidth - secondaryWidth - buttonGap, footerButtonHeight, doneText, true, () -> {
            if (this.onColorSelected != null) {
                this.onColorSelected.accept(this.selectedColorHex);
                if (this.minecraft != null) this.minecraft.setScreen(this.parentScreen);
            } else {
                com.boran.signbuilder.network.ModMessages.sendToServer(
                        new com.boran.signbuilder.network.BrushColorPacket(this.selectedColorHex, false));
                if (this.minecraft != null) this.minecraft.setScreen(null);
            }
        }));

        int r = (selectedColorHex >> 16) & 0xFF;
        int g = (selectedColorHex >> 8) & 0xFF;
        int b = selectedColorHex & 0xFF;

        int rgbInputHeight = getRgbInputHeight();
        rInput = new ColorField(centerX, getRgbInputY(centerY, 0), rgbInputHeight, "R");
        rInput.setMaxLength(3);
        rInput.setValue(String.valueOf(r));
        rInput.setTextColor(0xFFFFFFFF);
        rInput.setResponder(text -> onRgbInputChanged());
        this.addRenderableWidget(rInput);

        gInput = new ColorField(centerX, getRgbInputY(centerY, 1), rgbInputHeight, "G");
        gInput.setMaxLength(3);
        gInput.setValue(String.valueOf(g));
        gInput.setTextColor(0xFFFFFFFF);
        gInput.setResponder(text -> onRgbInputChanged());
        this.addRenderableWidget(gInput);

        bInput = new ColorField(centerX, getRgbInputY(centerY, 2), rgbInputHeight, "B");
        bInput.setMaxLength(3);
        bInput.setValue(String.valueOf(b));
        bInput.setTextColor(0xFFFFFFFF);
        bInput.setResponder(text -> onRgbInputChanged());
        this.addRenderableWidget(bInput);

        hexInput = new ColorField(centerX, getHexInputY(centerY), rgbInputHeight, "HEX");
        hexInput.setMaxLength(6);
        hexInput.setValue(String.format("%06X", (0xFFFFFF & selectedColorHex)));
        hexInput.setTextColor(0xFFFFFFFF);
        hexInput.setResponder(this::onHexInputChanged);
        this.addRenderableWidget(hexInput);
    }

    private void onRgbInputChanged() {
        if (isUpdatingInputs) return;
        try {
            int r = Integer.parseInt(rInput.getValue());
            int g = Integer.parseInt(gInput.getValue());
            int b = Integer.parseInt(bInput.getValue());

            if (r >= 0 && r <= 255 && g >= 0 && g <= 255 && b >= 0 && b <= 255) {
                this.selectedColorHex = ((r & 0xFF) << 16) | ((g & 0xFF) << 8) | (b & 0xFF);
                float[] hsb = com.boran.signbuilder.util.RainbowColorHelper.rgbToHsb(r, g, b, null);
                this.hue = hsb[0];
                this.saturation = hsb[1];
                this.brightness = hsb[2];

                isUpdatingInputs = true;
                hexInput.setValue(String.format("%06X", (0xFFFFFF & selectedColorHex)));
                isUpdatingInputs = false;
            }
        } catch (NumberFormatException ignored) {}
    }

    private void onHexInputChanged(String text) {
        if (isUpdatingInputs) return;
        try {
            String cleanHex = text.trim();
            if (cleanHex.length() == 6) {
                int hex = Integer.parseInt(cleanHex, 16);
                this.selectedColorHex = hex & 0xFFFFFF;
                int r = (selectedColorHex >> 16) & 0xFF;
                int g = (selectedColorHex >> 8) & 0xFF;
                int b = selectedColorHex & 0xFF;

                float[] hsb = com.boran.signbuilder.util.RainbowColorHelper.rgbToHsb(r, g, b, null);
                this.hue = hsb[0];
                this.saturation = hsb[1];
                this.brightness = hsb[2];

                isUpdatingInputs = true;
                rInput.setValue(String.valueOf(r));
                gInput.setValue(String.valueOf(g));
                bInput.setValue(String.valueOf(b));
                isUpdatingInputs = false;
            }
        } catch (NumberFormatException ignored) {}
    }

    private void updateInputFieldsFromPicker() {
        if (rInput == null || gInput == null || bInput == null || hexInput == null) return;
        isUpdatingInputs = true;
        int r = (selectedColorHex >> 16) & 0xFF;
        int g = (selectedColorHex >> 8) & 0xFF;
        int b = selectedColorHex & 0xFF;

        rInput.setValue(String.valueOf(r));
        gInput.setValue(String.valueOf(g));
        bInput.setValue(String.valueOf(b));
        hexInput.setValue(String.format("%06X", (0xFFFFFF & selectedColorHex)));
        isUpdatingInputs = false;
    }

    private void addCustomColorToBrush() {
        if (this.minecraft == null || this.minecraft.player == null) return;

        ItemStack currentBrush = this.minecraft.player.getMainHandItem();
        net.minecraft.nbt.CompoundTag tag = currentBrush.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag();

        int[] oldColors = tag.contains("CustomColors") ? tag.getIntArray("CustomColors") : new int[0];
        java.util.List<Integer> colorList = new java.util.ArrayList<>();

        for (int c : oldColors) {
            if (c != this.selectedColorHex) {
                colorList.add(c);
            }
        }

        colorList.add(0, this.selectedColorHex);

        while (colorList.size() > 14) {
            colorList.remove(colorList.size() - 1);
        }

        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, currentBrush, t -> t.putIntArray("CustomColors", colorList.stream().mapToInt(i -> i).toArray()));
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA, currentBrush, t -> t.putInt("SelectedColor", this.selectedColorHex));
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        if (mouseX >= centerX - scaled(90) && mouseX <= centerX + scaled(10) && mouseY >= centerY - scaled(30) && mouseY <= centerY + scaled(50)) {
            draggingSatBri = true;
            updateSatBri(mouseX, mouseY, centerX, centerY);
            return true;
        } else if (mouseX >= centerX + scaled(20) && mouseX <= centerX + scaled(35) && mouseY >= centerY - scaled(30) && mouseY <= centerY + scaled(50)) {
            draggingHue = true;
            updateHue(mouseY, centerY);
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double dragX, double dragY) {
        int centerX = this.width / 2;
        int centerY = this.height / 2;

        if (draggingSatBri) {
            updateSatBri(mouseX, mouseY, centerX, centerY);
            return true;
        } else if (draggingHue) {
            updateHue(mouseY, centerY);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        draggingSatBri = false;
        draggingHue = false;
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private void updateSatBri(double mouseX, double mouseY, int centerX, int centerY) {
        float s = (float) (mouseX - (centerX - scaled(90))) / scaled(100);
        float b = 1.0f - ((float) (mouseY - (centerY - scaled(30))) / scaled(80));
        this.saturation = Mth.clamp(s, 0.0f, 1.0f);
        this.brightness = Mth.clamp(b, 0.0f, 1.0f);
        this.selectedColorHex = com.boran.signbuilder.util.RainbowColorHelper.hsbToRgb(hue, saturation, brightness) & 0xFFFFFF;
        updateInputFieldsFromPicker();
    }

    private void updateHue(double mouseY, int centerY) {
        float h = 1.0f - ((float) (mouseY - (centerY - scaled(30))) / scaled(80));
        this.hue = Mth.clamp(h, 0.0f, 1.0f);
        this.selectedColorHex = com.boran.signbuilder.util.RainbowColorHelper.hsbToRgb(hue, saturation, brightness) & 0xFFFFFF;
        updateInputFieldsFromPicker();
    }


    @Override
    public void renderBackground(net.minecraft.client.gui.GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
    }

    @Override
    public void render(GuiGraphics guiGraphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(guiGraphics, mouseX, mouseY, partialTick);
        com.mojang.blaze3d.systems.RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);

        int centerX = this.width / 2;
        int centerY = this.height / 2;

        int panelWidth = scaled(208);
        int panelHeight = footerButtonY + footerButtonHeight + scaled(8) - (centerY - scaled(88));
        SignBuilderUi.drawPanel(guiGraphics, centerX - scaled(104), centerY - scaled(88), panelWidth, panelHeight);
        SignBuilderUi.drawHeader(guiGraphics, this.font, centerX - scaled(103), centerY - scaled(87), scaled(206), Math.max(13, scaled(24)), this.title,
                Component.literal(String.format("#%06X", 0xFFFFFF & selectedColorHex)), SignBuilderUi.ACCENT);

        guiGraphics.fill(centerX - scaled(90), centerY - scaled(59), centerX + scaled(90), centerY - scaled(47), 0xFF000000 | selectedColorHex);
        guiGraphics.renderOutline(centerX - scaled(91), centerY - scaled(60), scaled(182), scaled(14), 0xFF9AA7B5);

        Component paletteText = Component.translatable("gui.signbuilder.color_picker.palette");
        SignBuilderUi.drawSectionLabel(guiGraphics, this.font, paletteText, centerX - scaled(90), centerY - scaled(42), scaled(110));

        int boxX = centerX - scaled(90);
        int boxY = centerY - scaled(30);
        int boxWidth = scaled(100);
        int boxHeight = scaled(80);
        int halfBoxHeight = scaled(40);
        int gradientStep = Math.max(1, scaled(2));
        for (int x = 0; x < boxWidth; x += gradientStep) {
            float s = x / (float) boxWidth;
            int topColor = 0xFF000000 | com.boran.signbuilder.util.RainbowColorHelper.hsbToRgb(hue, s, 1.0f);
            int middleColor = 0xFF000000 | com.boran.signbuilder.util.RainbowColorHelper.hsbToRgb(hue, s, 0.5f);
            int columnEnd = Math.min(boxWidth, x + gradientStep);
            guiGraphics.fillGradient(boxX + x, boxY, boxX + columnEnd, boxY + halfBoxHeight, topColor, middleColor);
            guiGraphics.fillGradient(boxX + x, boxY + halfBoxHeight, boxX + columnEnd, boxY + boxHeight, middleColor, 0xFF000000);
        }
        guiGraphics.renderOutline(boxX - 1, boxY - 1, boxWidth + 2, boxHeight + 2, 0xFF9AA7B5);

        int cursorSize = Math.max(2, scaled(3));
        int cursorX = boxX + (int) (saturation * boxWidth);
        int cursorY = boxY + (int) ((1.0f - brightness) * boxHeight);
        guiGraphics.fill(cursorX - cursorSize, cursorY - cursorSize, cursorX + cursorSize, cursorY + cursorSize, 0xFFFFFFFF);
        guiGraphics.fill(cursorX - cursorSize + 1, cursorY - cursorSize + 1, cursorX + cursorSize - 1, cursorY + cursorSize - 1, 0xFF000000 | selectedColorHex);

        int hueX = centerX + scaled(20);
        int hueWidth = scaled(15);
        for (int y = 0; y < boxHeight; y += gradientStep) {
            float h = 1.0f - (y / (float) boxHeight);
            int color = 0xFF000000 | com.boran.signbuilder.util.RainbowColorHelper.hsbToRgb(h, 1.0f, 1.0f);
            guiGraphics.fill(hueX, boxY + y, hueX + hueWidth, boxY + Math.min(boxHeight, y + gradientStep), color);
        }
        guiGraphics.renderOutline(hueX - 1, boxY - 1, hueWidth + 2, boxHeight + 2, 0xFF9AA7B5);

        int hueCursorY = boxY + (int) ((1.0f - hue) * boxHeight);
        guiGraphics.fill(hueX - 2, hueCursorY - 1, hueX + hueWidth + 2, hueCursorY + 1, 0xFFFFFFFF);

        super.render(guiGraphics, mouseX, mouseY, partialTick);
    }

    private final class ColorField extends EditBox {
        ColorField(int centerX, int y, int height, String name) {
            super(ColorPickerScreen.this.font, centerX + scaled(61), y, scaled(39), height, Component.literal(name));
            setBordered(false);
        }

        @Override
        public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            int padding = scaled(3);
            int textOffset = (getHeight() - font.lineHeight) / 2;
            SignBuilderUi.drawInset(graphics, getX() - padding, getY(), getWidth() + padding * 2, getHeight(), isFocused());
            SignBuilderUi.drawText(graphics, font, getMessage(), getX() - scaled(22), getY() + textOffset,
                    scaled(18), SignBuilderUi.MUTED);
            graphics.pose().pushPose();
            graphics.pose().translate(0, textOffset, 0);
            super.renderWidget(graphics, mouseX, mouseY, partialTick);
            graphics.pose().popPose();
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    private int scaled(int value) {
        return Math.round(value * layoutScale);
    }

    private int getRgbInputHeight() {
        return Math.max(12, scaled(16));
    }

    private int getRgbRowSpacing() {
        return Math.max(getRgbInputHeight() + scaled(6), scaled(26));
    }

    private int getRgbInputY(int centerY, int row) {
        return centerY - getRgbRowSpacing() + row * getRgbRowSpacing();
    }

    private int getHexInputY(int centerY) {
        return getRgbInputY(centerY, 2) + getRgbInputHeight() + scaled(6);
    }
}
