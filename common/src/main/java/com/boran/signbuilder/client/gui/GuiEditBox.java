package com.boran.signbuilder.client.gui;

import com.boran.signbuilder.client.gui.components.Tooltip;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.network.chat.Component;

public class GuiEditBox extends EditBox {
    private final Font font;
    private Component hint;
    private Tooltip tooltip;

    public GuiEditBox(Font font, int x, int y, int width, int height, Component label) {
        super(font, x, y, width, height, label);
        this.font = font;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public void setY(int y) { this.y = y; }

    @Override
    public void setFocused(boolean focused) { super.setFocused(focused); }

    public void setHint(Component hint) { this.hint = hint; }
    public void setTooltip(Tooltip tooltip) { this.tooltip = tooltip; }

    @Override
    public final void renderButton(PoseStack pose, int mouseX, int mouseY, float tick) {
        var graphics = new GuiGraphics(pose);
        renderWidget(graphics, mouseX, mouseY, tick);
        if (hint != null && getValue().isEmpty() && !isFocused()) {
            graphics.drawString(font, font.substrByWidth(hint, Math.max(0, width - 8)).getString(),
                    x + 4, y + (height - font.lineHeight) / 2, 0xFF8499AD, false);
        }
        if (tooltip != null && isHovered) graphics.renderTooltip(font, tooltip.getMessage(), mouseX, mouseY);
    }

    public void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        super.renderButton(graphics.pose(), mouseX, mouseY, tick);
    }
}
