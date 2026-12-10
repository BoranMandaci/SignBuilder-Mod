package com.boran.signbuilder.client.gui;

import com.boran.signbuilder.client.gui.components.Tooltip;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;

public abstract class GuiButton extends AbstractButton {
    private Tooltip tooltip;

    protected GuiButton(int x, int y, int width, int height, Component text) {
        super(x, y, width, height, text);
    }

    public final void setTooltip(Tooltip tooltip) {
        this.tooltip = tooltip;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public boolean isHovered() { return isHovered; }
    public void setX(int x) { this.x = x; }
    public void setY(int y) { this.y = y; }

    @Override
    public final void renderButton(PoseStack pose, int mouseX, int mouseY, float tick) {
        GuiGraphics graphics = new GuiGraphics(pose);
        renderWidget(graphics, mouseX, mouseY, tick);
        if (isHovered && tooltip != null) {
            graphics.renderTooltip(Minecraft.getInstance().font, tooltip.getMessage(), mouseX, mouseY);
        }
    }

    protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        super.renderButton(graphics.pose(), mouseX, mouseY, tick);
    }

    @Override
    public void onPress() {}

    @Override
    public void updateNarration(NarrationElementOutput output) {
        updateWidgetNarration(output);
    }

    protected void updateWidgetNarration(NarrationElementOutput output) {
        defaultButtonNarrationText(output);
    }
}
