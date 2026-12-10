package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.client.gui.GuiGraphics;
import com.boran.signbuilder.client.gui.GuiEditBox;
import com.boran.signbuilder.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

abstract class SignDisplayEditor extends com.boran.signbuilder.client.gui.GuiScreen {
    protected static final int PANEL_WIDTH = 370;
    private final int panelHeight;
    private SignBuilderUi.Viewport viewport;

    protected SignDisplayEditor(Component title, int panelHeight) {
        super(title);
        this.panelHeight = panelHeight;
    }

    @Override
    protected final void init() {
        viewport = SignBuilderUi.Viewport.fit(width, height, PANEL_WIDTH, panelHeight);
        controls();
    }

    protected abstract void controls();
    protected abstract void drawContent(GuiGraphics graphics);

    protected GuiEditBox input(int x, int y, int width, String key, String value, int limit, Consumer<String> onChange) {
        var box = new GuiEditBox(font, x, y, width, 18, Component.translatable(key));
        box.setMaxLength(limit * 2);
        box.setValue(value);
        box.setResponder(onChange);
        return addRenderableWidget(box);
    }

    protected void button(int x, int y, int width, String key, boolean primary, Runnable action) {
        var label = Component.translatable(key);
        var button = new SignBuilderUi.NativeButton(x, y, width, 18, label, primary, action);
        button.setTooltip(Tooltip.create(label));
        addRenderableWidget(button);
    }

    protected void choice(int x, int y, int width, Component label, Component name, BooleanSupplier selected, Runnable action) {
        var button = new SignBuilderUi.ActionButton(x, y, width, 18, name, false, action) {
            @Override
            protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float tick) {
                boolean chosen = selected.getAsBoolean();
                SignBuilderUi.drawControl(graphics, getX(), getY(), width, height,
                        chosen ? SignBuilderUi.ACCENT : SignBuilderUi.BORDER, chosen, isHoveredOrFocused(), true);
                SignBuilderUi.drawNativeControlLabel(graphics, font, label, getX(), getY(), width, height, SignBuilderUi.TEXT);
            }
        };
        button.setTooltip(Tooltip.create(name));
        addRenderableWidget(button);
    }

    protected void colors(int x, int y, IntSupplier color, IntConsumer apply) {
        for (DyeColor dye : DyeColor.values()) {
            int index = dye.getId();
            int rgb = com.boran.signbuilder.util.SignDisplayColors.dyeRgb(dye) & 0xFFFFFF;
            Component name = Component.translatable("item.minecraft." + dye.getName() + "_dye");
            var swatch = new SignBuilderUi.ActionButton(x + index * 9, y, 9, 14, name, false, () -> apply.accept(rgb)) {
                @Override
                protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
                    SignBuilderUi.drawControl(g, getX(), getY(), width, height, SignBuilderUi.ACCENT,
                            color.getAsInt() == rgb, isHoveredOrFocused(), true);
                    g.fill(getX() + 2, getY() + 3, (getX() + getWidth()) - 2, (getY() + getHeight()) - 3, 0xFF000000 | rgb);
                }
            };
            swatch.setTooltip(Tooltip.create(name));
            addRenderableWidget(swatch);
        }
        var custom = Component.translatable("gui.signbuilder.color_picker.palette");
        choice(x + 148, y - 2, 22, Component.literal("+"), custom, () -> false,
                () -> minecraft.setScreen(new ColorPickerScreen(color.getAsInt(), this, apply::accept)));
    }

    protected void label(GuiGraphics g, String key, int x, int y, int width) {
        SignBuilderUi.drawNativeText(g, font, Component.translatable(key), x, y, width, SignBuilderUi.TEXT);
    }

    protected double panelX(double screenX) { return viewport.x(screenX); }

    protected double panelY(double screenY) { return viewport.y(screenY); }

    protected void rebuild() { rebuildWidgets(); }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void renderBackground(GuiGraphics graphics) {}
    @Override public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(viewport.x(x), viewport.y(y), button);
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        return super.mouseReleased(viewport.x(x), viewport.y(y), button);
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return super.mouseDragged(viewport.x(x), viewport.y(y), button, dx / viewport.scale(), dy / viewport.scale());
    }

    @Override
    public final void render(GuiGraphics graphics, int x, int y, float tick) {
        super.renderBackground(graphics);
        viewport.push(graphics);
        try {
            SignBuilderUi.drawPanel(graphics, 0, 0, PANEL_WIDTH, panelHeight);
            SignBuilderUi.drawNativeHeader(graphics, font, 1, 1, PANEL_WIDTH - 2, 24, title, null, SignBuilderUi.ACCENT);
            drawContent(graphics);
            super.render(graphics, (int) viewport.x(x), (int) viewport.y(y), tick);
        } finally {
            graphics.pose().popPose();
        }
    }
}
