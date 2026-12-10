package com.boran.signbuilder.client.gui;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

public abstract class GuiScreen extends Screen {
    private List<? extends FormattedCharSequence> tooltip;
    protected GuiScreen(Component title) {
        super(title);
    }

    @Override
    public final void render(PoseStack pose, int mouseX, int mouseY, float tick) {
        GuiGraphics.clearTooltip();
        tooltip = null;
        render(new GuiGraphics(pose), mouseX, mouseY, tick);
        GuiGraphics.flushTooltip();
        if (tooltip != null) renderTooltip(new PoseStack(), tooltip, mouseX, mouseY);
    }

    public void render(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
        super.render(graphics.pose(), mouseX, mouseY, tick);
    }

    public void renderBackground(GuiGraphics graphics) {
        super.renderBackground(graphics.pose());
    }

    protected void setTooltipForNextRenderPass(List<? extends FormattedCharSequence> lines) {
        tooltip = lines;
    }
}
