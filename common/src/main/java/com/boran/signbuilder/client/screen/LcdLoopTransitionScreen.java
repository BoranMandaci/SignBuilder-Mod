package com.boran.signbuilder.client.screen;

import com.boran.signbuilder.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.IntConsumer;

final class LcdLoopTransitionScreen extends com.boran.signbuilder.client.gui.GuiScreen {
    private static final int WIDTH = 330;
    private static final int HEIGHT = 154;
    private final Screen parent;
    private final IntConsumer select;
    private final int current;
    private SignBuilderUi.Viewport viewport;

    LcdLoopTransitionScreen(Screen parent, int current, IntConsumer select) {
        super(Component.translatable("gui.signbuilder.lcd.simple_loop.transition"));
        this.parent = parent;
        this.current = current;
        this.select = select;
    }

    @Override protected void init() {
        viewport = SignBuilderUi.Viewport.fit(width, height, WIDTH, HEIGHT);
        for (int effect = 0; effect <= 9; effect++) {
            int chosen = effect;
            addRenderableWidget(new SignBuilderUi.NativeButton(11 + effect % 2 * 157, 33 + effect / 2 * 19, 151, 16,
                    Component.translatable("gui.signbuilder.lcd.loop.trans." + effect), current == effect, () -> {
                select.accept(chosen);
                onClose();
            }));
        }
        addRenderableWidget(new SignBuilderUi.NativeButton(11, 130, WIDTH - 22, 16,
                Component.translatable("gui.signbuilder.lcd.cancel"), false, this::onClose));
    }

    @Override public void renderBackground(GuiGraphics graphics) {
        // Draw the vanilla background before the transition chooser.
    }

    @Override public void render(GuiGraphics graphics, int x, int y, float delta) {
        super.renderBackground(graphics);
        viewport.push(graphics);
        try {
            SignBuilderUi.drawPanel(graphics, 0, 0, WIDTH, HEIGHT);
            SignBuilderUi.drawNativeHeader(graphics, font, 1, 1, WIDTH - 2, 24, title, null, SignBuilderUi.SCREEN_ACCENT);
            super.render(graphics, (int) Math.floor(viewport.x(x)), (int) Math.floor(viewport.y(y)), delta);
        } finally {
            graphics.pose().popPose();
        }
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        return super.mouseClicked(viewport.x(x), viewport.y(y), button);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        return super.mouseReleased(viewport.x(x), viewport.y(y), button);
    }

    @Override public void onClose() {
        minecraft.setScreen(parent);
    }
}
