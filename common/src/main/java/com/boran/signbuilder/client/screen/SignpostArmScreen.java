package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.client.SignpostSymbols;
import com.boran.signbuilder.block.SignStructure;
import com.boran.signbuilder.block.entity.SignpostArmEntity.Arrow;
import com.boran.signbuilder.block.entity.SignpostArmEntity;
import com.boran.signbuilder.block.entity.SignpostArmEntity.Mark;
import com.boran.signbuilder.network.SignpostEditPacket;
import dev.architectury.networking.NetworkManager;
import com.boran.signbuilder.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractButton;
import com.boran.signbuilder.client.gui.GuiEditBox;
import com.boran.signbuilder.client.gui.components.Tooltip;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.DyeColor;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;

public final class SignpostArmScreen extends com.boran.signbuilder.client.gui.GuiScreen {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 311;
    private static final String KEY = "gui.signbuilder.signpost.";

    private final SignpostArmEntity arm;
    private SignBuilderUi.Viewport viewport;
    private GuiEditBox text;
    private String draft;
    private int textColor;
    private int boardColor;
    private Mark mark;
    private Arrow arrow;
    private SignStructure structure;
    private boolean markAtTip;

    public SignpostArmScreen(SignpostArmEntity arm) {
        super(Component.translatable(KEY + "title"));
        this.arm = arm;
        draft = arm.text();
        textColor = arm.textColor();
        boardColor = arm.boardColor();
        mark = arm.mark();
        arrow = arm.arrow();
        structure = arm.structure();
        markAtTip = arm.markAtTip();
    }

    @Override
    protected void init() {
        viewport = SignBuilderUi.Viewport.fit(width, height, WIDTH, HEIGHT);
        text = new GuiEditBox(font, 12, 47, 153, 19, Component.translatable(KEY + "text"));
        text.setMaxLength(SignpostArmEntity.TEXT_LIMIT);
        text.setValue(draft);
        text.setResponder(value -> draft = value);
        addRenderableWidget(text);
        palette(44, () -> textColor, color -> textColor = color);
        palette(112, () -> boardColor, color -> boardColor = color);
        int symbolSlot = 0;
        for (Mark option : Mark.values()) {
            if (option.isSymbol()) addRenderableWidget(new MarkTile(option, symbolSlot++));
        }
        for (Arrow option : Arrow.values()) {
            Component name = markName(Mark.fromId(option.ordinal()));
            Component icon = SignpostSymbols.icon(option, false);
            choice(73 + option.ordinal() * 23, 261, 22, icon, name, () -> arrow == option, () -> arrow = option);
        }
        for (SignStructure option : SignStructure.values()) {
            Component name = Component.translatable(option.labelKey());
            choice(178, 179 + 21 * option.ordinal(), 127, name, name, () -> structure == option, () -> structure = option);
        }
        sideChoice(12, false, "post");
        sideChoice(90, true, "tip");
        button(12, 283, 146, "gui.cancel", false, this::onClose);
        button(162, 283, 146, "gui.signbuilder.blueprint.save", true, () -> {
            com.boran.signbuilder.network.ModMessages.sendToServer(new SignpostEditPacket(arm.getBlockPos(), draft, mark.ordinal(), textColor, boardColor, markAtTip, arrow.ordinal(), structure.ordinal()));
            onClose();
        });
        setInitialFocus(text);
    }

    private void palette(int y, IntSupplier selected, IntConsumer set) {
        for (DyeColor dye : DyeColor.values()) {
            int index = dye.getId();
            addRenderableWidget(new Swatch(178 + index % 8 * 16, y + index / 8 * 15, dye, selected, set));
        }
        button(199, y + 32, 106, "gui.signbuilder.color_picker.palette", false, () ->
                minecraft.setScreen(new ColorPickerScreen(selected.getAsInt(), this, set::accept)));
    }

    private void button(int x, int y, int w, String key, boolean primary, Runnable action) {
        addRenderableWidget(new SignBuilderUi.NativeButton(x, y, w, 18, Component.translatable(key), primary, action));
    }

    private Component markName(Mark option) {
        return Component.translatable(KEY + "mark." + option.name().toLowerCase(Locale.ROOT));
    }

    private void sideChoice(int x, boolean tip, String name) {
        Component label = Component.translatable(KEY + "side." + name);
        choice(x, 240, 75, label, label, () -> markAtTip == tip, () -> markAtTip = tip);
    }

    private void choice(int x, int y, int width, Component label, Component narration,
                        BooleanSupplier selected, Runnable action) {
        var control = new SignBuilderUi.ActionButton(x, y, width, 17, narration, false, action) {
            @Override
            protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
                SignBuilderUi.drawControl(g, getX(), getY(), width, height, SignBuilderUi.ACCENT,
                        selected.getAsBoolean(), isHoveredOrFocused(), active);
                SignBuilderUi.drawNativeControlLabel(g, font, label, getX(), getY(), width, height, SignBuilderUi.TEXT);
            }
        };
        control.setTooltip(Tooltip.create(narration));
        addRenderableWidget(control);
    }

    @Override
    public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(viewport.x(x), viewport.y(y), button);
    }

    @Override
    public boolean mouseReleased(double x, double y, int button) {
        return super.mouseReleased(viewport.x(x), viewport.y(y), button);
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return super.mouseDragged(viewport.x(x), viewport.y(y), button, dx / viewport.scale(), dy / viewport.scale());
    }

    @Override
    public void renderBackground(GuiGraphics graphics) {}

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float tick) {
        super.renderBackground(g);
        viewport.push(g);
        try {
            SignBuilderUi.drawPanel(g, 0, 0, WIDTH, HEIGHT);
            SignBuilderUi.drawNativeHeader(g, font, 1, 1, WIDTH - 2, 24, title, null, SignBuilderUi.ACCENT);
            SignBuilderUi.drawNativeText(g, font, Component.translatable(KEY + "text"), 12, 34, 153, SignBuilderUi.TEXT);
            SignBuilderUi.drawNativeText(g, font, Component.translatable("gui.signbuilder.lcd.preview"), 12, 74, 153, SignBuilderUi.MUTED);
            SignBuilderUi.drawInset(g, 12, 86, 153, 43, false);
            preview(g);
            SignBuilderUi.drawNativeText(g, font, Component.translatable(KEY + "mark", markName(mark)),
                    12, 137, 153, SignBuilderUi.TEXT);
            label(g, "text_color", 32, textColor);
            label(g, "board_color", 100, boardColor);
            SignBuilderUi.drawNativeText(g, font, Component.translatable(KEY + "arrow"), 12, 265, 58, SignBuilderUi.TEXT);
            SignBuilderUi.drawNativeText(g, font, Component.translatable("gui.signbuilder.structure.title"),
                    178, 167, 127, SignBuilderUi.TEXT);
            super.render(g, (int) viewport.x(mouseX), (int) viewport.y(mouseY), tick);
        } finally {
            g.pose().popPose();
        }
    }

    private void label(GuiGraphics g, String suffix, int y, int color) {
        SignBuilderUi.drawNativeText(g, font, Component.translatable(KEY + suffix), 178, y, 127, SignBuilderUi.TEXT);
        g.renderOutline(178, y + 44, 17, 16, SignBuilderUi.MUTED);
        g.fill(180, y + 46, 193, y + 58, 0xFF000000 | color);
    }

    private void preview(GuiGraphics g) {
        int fill = 0xFF000000 | boardColor;
        g.fill(24, 96, 142, 119, 0xFF4E443D);
        g.fill(26, 98, 142, 117, fill);
        for (int i = 0; i < 11; i++) {
            g.fill(142 + i, 96 + i, 143 + i, 119 - i, 0xFF4E443D);
            if (i < 9) g.fill(142 + i, 98 + i, 143 + i, 117 - i, fill);
        }
        SignBuilderUi.drawNativeControlLabel(g, font, SignpostSymbols.label(draft, mark, arrow, markAtTip, false), 29, 96, 110, 23,
                0xFF000000 | textColor);
    }

    private final class Swatch extends com.boran.signbuilder.client.gui.GuiButton {
        private final int color;
        private final IntSupplier selected;
        private final IntConsumer apply;

        Swatch(int x, int y, DyeColor dye, IntSupplier selected, IntConsumer apply) {
            super(x, y, 14, 13, Component.translatable("item.minecraft." + dye.getName() + "_dye"));
            this.color = com.boran.signbuilder.util.SignDisplayColors.dyeRgb(dye) & 0xFFFFFF;
            this.selected = selected;
            this.apply = apply;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
            SignBuilderUi.drawControl(g, getX(), getY(), width, height, SignBuilderUi.ACCENT,
                    selected.getAsInt() == color, isHoveredOrFocused(), active);
            g.fill(getX() + 2, getY() + 2, (getX() + getWidth()) - 2, (getY() + getHeight()) - 2, 0xFF000000 | color);
        }

        @Override public void onPress() { apply.accept(color); }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    private final class MarkTile extends com.boran.signbuilder.client.gui.GuiButton {
        private final Mark option;

        MarkTile(Mark option, int slot) {
            super(12 + 22 * (slot % 7), 150 + 22 * (slot / 7), 20, 20, markName(option));
            this.option = option;
            setTooltip(Tooltip.create(getMessage()));
        }

        @Override
        protected void renderWidget(GuiGraphics g, int mouseX, int mouseY, float tick) {
            SignBuilderUi.drawControl(g, getX(), getY(), width, height, SignBuilderUi.ACCENT,
                    mark == option, isHoveredOrFocused(), active);
            SignBuilderUi.drawNativeControlLabel(g, font, SignpostSymbols.icon(option),
                    getX(), getY(), width, height, SignBuilderUi.TEXT);
        }

        @Override public void onPress() { mark = option; }
        @Override protected void updateWidgetNarration(NarrationElementOutput out) { defaultButtonNarrationText(out); }
    }

    @Override
    public boolean isPauseScreen() { return false; }
}

