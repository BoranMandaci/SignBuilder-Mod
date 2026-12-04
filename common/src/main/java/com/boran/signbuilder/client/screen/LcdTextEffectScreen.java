package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.util.LcdTextEffects;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.BiConsumer;

final class LcdTextEffectScreen extends Screen {
    static final String[] KEYS = {
            "gui.signbuilder.lcd.mode.static", "gui.signbuilder.lcd.mode.scroll_left",
            "gui.signbuilder.lcd.mode.scroll_right", "gui.signbuilder.lcd.mode.blink",
            "gui.signbuilder.lcd.mode.typewriter", "gui.signbuilder.lcd.mode.pulse",
            "gui.signbuilder.lcd.mode.wave", "gui.signbuilder.lcd.mode.glitch",
            "gui.signbuilder.lcd.mode.rainbow", "gui.signbuilder.lcd.mode.auto_scroll",
            "gui.signbuilder.lcd.mode.bounce", "gui.signbuilder.lcd.mode.drift",
            "gui.signbuilder.lcd.mode.shimmer", "gui.signbuilder.lcd.mode.sweep"
    };

    private final Screen parent;
    private final BiConsumer<Integer, Integer> apply;
    private int selection;
    private int speed;

    LcdTextEffectScreen(Screen parent, int selection, int speed, BiConsumer<Integer, Integer> apply) {
        super(Component.translatable("gui.signbuilder.lcd.editor.line_effect"));
        this.parent = parent;
        this.selection = selection;
        this.speed = speed;
        this.apply = apply;
    }

    static Component label(int mode) {
        return Component.translatable(mode < KEYS.length ? KEYS[mode] : "gui.signbuilder.lcd.effects.layered");
    }

    static Component groupLabel(LcdTextEffects.Group group) {
        return Component.translatable("gui.signbuilder.lcd.effects.group." + group.name().toLowerCase(java.util.Locale.ROOT));
    }

    private static final int PANEL_WIDTH = 378;
    private static final int PANEL_HEIGHT = 232;
    private SignBuilderUi.Viewport viewport;

    @Override
    protected void init() {
        viewport = SignBuilderUi.Viewport.fit(width, height, PANEL_WIDTH, PANEL_HEIGHT);
        for (var group : LcdTextEffects.Group.values()) {
            int column = 0;
            int current = LcdTextEffects.activeEffect(selection, group);
            for (int i = 1; i < KEYS.length; i++) {
                if (LcdTextEffects.groupOf(i) != group) continue;
                int choice = i;
                Component name = Component.translatable(KEYS[i]);
                if (current == choice) name = Component.literal("\u2713 ").append(name);
                var button = new SignBuilderUi.NativeButton(112 + column++ * 64, 68 + group.ordinal() * 20,
                        61, 16, name, current == i, () -> {
                    selection = LcdTextEffects.toggle(selection, choice);
                    rebuildWidgets();
                });
                var tip = Component.translatable(KEYS[i]).append("\n").append(Component.translatable(KEYS[i] + ".tooltip"));
                if (current != 0 && current != i) tip.append("\n").append(
                        Component.translatable("gui.signbuilder.lcd.effects.replaces", label(current)));
                button.setTooltip(Tooltip.create(tip));
                addRenderableWidget(button);
            }
        }
        for (int rate = 1; rate <= 4; rate++) {
            int choice = rate;
            var button = new SignBuilderUi.NativeButton(153 + (rate - 1) * 53, 179, 49, 16,
                    Component.translatable("gui.signbuilder.lcd.speed." + rate), speed == rate, () -> {
                speed = choice;
                rebuildWidgets();
            });
            addRenderableWidget(button);
        }
        addRenderableWidget(new SignBuilderUi.NativeButton(11, 207, 134, 17,
                Component.translatable("gui.signbuilder.lcd.effects.clear"), selection == 0, () -> {
            selection = 0;
            rebuildWidgets();
        }));
        addRenderableWidget(new SignBuilderUi.NativeButton(205, 207, 80, 17,
                Component.translatable("gui.signbuilder.lcd.cancel"), false, this::onClose));
        addRenderableWidget(new SignBuilderUi.NativeButton(291, 207, 76, 17,
                Component.translatable("gui.signbuilder.color_picker.done"), true, () -> {
            apply.accept(selection, speed);
            onClose();
        }));
    }

    @Override
    public void renderBackground(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        // Screen.render calls this again before drawing widgets. The background is already drawn.
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
        super.renderBackground(graphics, mouseX, mouseY, partialTick);
        viewport.push(graphics);
        try {
            SignBuilderUi.drawPanel(graphics, 0, 0, PANEL_WIDTH, PANEL_HEIGHT);
            var count = Component.translatable("gui.signbuilder.lcd.effects.count", LcdTextEffects.count(selection));
            SignBuilderUi.drawNativeHeader(graphics, font, 1, 1, PANEL_WIDTH - 2, 24, title, count, SignBuilderUi.SCREEN_ACCENT);
            SignBuilderUi.drawNativeParagraph(graphics, font, Component.translatable("gui.signbuilder.lcd.effects.rule"),
                    12, 31, PANEL_WIDTH - 24, 30, SignBuilderUi.MUTED);
            for (var group : LcdTextEffects.Group.values()) {
                int rowY = 67 + group.ordinal() * 20;
                SignBuilderUi.drawInset(graphics, 10, rowY, PANEL_WIDTH - 20, 18, false);
                SignBuilderUi.drawNativeText(graphics, font, groupLabel(group), 15, rowY + 5, 92, SignBuilderUi.TEXT);
            }
            SignBuilderUi.drawNativeText(graphics, font, Component.translatable("gui.signbuilder.lcd.speed"),
                    15, 183, 132, SignBuilderUi.TEXT);
            super.render(graphics, (int) Math.floor(viewport.x(mouseX)), (int) Math.floor(viewport.y(mouseY)), partialTick);
        } finally {
            graphics.pose().popPose();
        }
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        return super.mouseClicked(viewport.x(mouseX), viewport.y(mouseY), button);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        return super.mouseReleased(viewport.x(mouseX), viewport.y(mouseY), button);
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }
}
