package com.boran.signbuilder.client.screen;


import net.minecraft.client.gui.Font;
import com.boran.signbuilder.client.gui.GuiGraphics;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractButton;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.locale.Language;
import com.mojang.blaze3d.systems.RenderSystem;

import java.text.Normalizer;
import java.util.Locale;
import java.util.regex.Pattern;

public final class SignBuilderUi {
    public static final int ACCENT = 0xFFFFC857;
    public static final int SCREEN_ACCENT = 0xFF6DE2E8;
    public static final int TEXT = 0xFFF1F4F8;
    public static final int MUTED = 0xFFA9B7C7;
    private static final int SURFACE = 0xFF19222D;
    private static final int HEADER = 0xFF242F3D;
    private static final int RECESSED = 0xFF101720;
    static final int BORDER = 0xFF405164;
    private static final Pattern SEARCH_ACCENTS = Pattern.compile("\\p{M}+");

    private SignBuilderUi() {
    }

    record Viewport(float scale, float left, float top) {
        static Viewport fit(int windowWidth, int windowHeight, int contentWidth, int contentHeight) {
            float scale = Math.max(0.1F, Math.min(1.0F, Math.min(
                    (windowWidth - 12.0F) / contentWidth, (windowHeight - 12.0F) / contentHeight)));
            float pixelsPerGuiUnit = (float) Minecraft.getInstance().getWindow().getGuiScale();
            // Keep font texels aligned to whole framebuffer pixels even when the panel must shrink.
            if (scale < 1.0F && scale * pixelsPerGuiUnit >= 1.0F) {
                scale = (int) (scale * pixelsPerGuiUnit) / pixelsPerGuiUnit;
            }
            float left = (windowWidth - contentWidth * scale) / 2.0F;
            float top = (windowHeight - contentHeight * scale) / 2.0F;
            return new Viewport(scale, (int) (left * pixelsPerGuiUnit) / pixelsPerGuiUnit,
                    (int) (top * pixelsPerGuiUnit) / pixelsPerGuiUnit);
        }

        double x(double mouseX) {
            return (mouseX - left) / scale;
        }

        double y(double mouseY) {
            return (mouseY - top) / scale;
        }

        void push(GuiGraphics graphics) {
            graphics.pose().pushPose();
            graphics.pose().translate(left, top, 0.0F);
            graphics.pose().scale(scale, scale, 1.0F);
        }
    }

    static void enableLocalScissor(GuiGraphics graphics, int left, int top, int right, int bottom) {
        var pose = graphics.pose().last().pose();
        var start = new com.mojang.math.Vector4f(left, top, 0, 1);
        var end = new com.mojang.math.Vector4f(right, bottom, 0, 1);
        start.transform(pose);
        end.transform(pose);
        graphics.pushScissor(
                (int) Math.floor(start.x()), (int) Math.floor(start.y()),
                (int) Math.ceil(end.x()), (int) Math.ceil(end.y()));
    }

    public static void drawPanel(GuiGraphics graphics, int x, int y, int width, int height) {
        RenderSystem.disableDepthTest();
        RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
        graphics.fill(x - 2, y + 3, x + width + 2, y + height + 4, 0x66000000);
        graphics.fill(x, y, x + width, y + height, SURFACE);
        graphics.renderOutline(x, y, width, height, BORDER);
    }

    public static void drawHeader(GuiGraphics graphics, Font font, int x, int y, int width, Component title, Component detail) {
        drawHeader(graphics, font, x, y, width, 24, title, detail, ACCENT);
    }

    static void drawHeader(GuiGraphics graphics, Font font, int x, int y, int width, int height,
                           Component title, Component detail, int accent) {
        drawHeaderBackground(graphics, x, y, width, height, accent);
        int textY = y + (height - font.lineHeight) / 2;
        int detailWidth = detail == null ? 0 : Math.min(font.width(detail), width / 2 - 8);
        drawText(graphics, font, title, x + 9, textY, width - 18 - (detailWidth > 0 ? detailWidth + 8 : 0), TEXT);
        if (detail != null) {
            drawText(graphics, font, detail, x + width - detailWidth - 9, textY, detailWidth, MUTED);
        }
    }

    private static void drawHeaderBackground(GuiGraphics graphics, int x, int y, int width, int height, int accent) {
        graphics.fill(x, y, x + width, y + height, HEADER);
        graphics.fill(x, y, x + width, y + 1, accent);
        graphics.fill(x, y + height - 1, x + width, y + height, BORDER);
    }

    public static void drawSectionLabel(GuiGraphics graphics, Font font, Component label, int x, int y, int width) {
        drawText(graphics, font, label, x, y, width, TEXT);
        graphics.fill(x, y + 10, x + width, y + 11, BORDER);
    }

    static void drawLabeledSection(GuiGraphics graphics, Font font, Component label, String detail, int x, int y, int width) {
        int detailWidth = font.width(detail);
        drawText(graphics, font, label, x, y, width - detailWidth - 6, TEXT);
        graphics.drawString(font, detail, x + width - detailWidth, y, MUTED, false);
        graphics.fill(x, y + 10, x + width, y + 11, BORDER);
    }

    static void drawText(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
        drawFittedLine(graphics, font, text, x, y, width, font.lineHeight, false, color);
    }

    private static void drawFittedLine(GuiGraphics graphics, Font font, Component text, int x, int y,
                                       int width, int height, boolean centered, int color) {
        int measured = font.width(text);
        if (measured == 0 || width <= 0 || height <= 0) return;

        float scale = Math.min(1.0F, Math.min((float) width / measured, (float) height / font.lineHeight));
        float left = centered ? x + (width - measured * scale) / 2.0F : x;
        float top = y + (height - font.lineHeight * scale) / 2.0F;
        if (scale == 1.0F) {
            graphics.drawString(font, text, Math.round(left), Math.round(top), color, false);
            return;
        }
        graphics.pose().pushPose();
        graphics.pose().translate(left, top, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        graphics.drawString(font, text, 0, 0, color, false);
        graphics.pose().popPose();
    }

    static void drawParagraph(GuiGraphics graphics, Font font, Component text, int x, int y,
                              int width, int height, int color) {
        var lines = font.split(text, width);
        int lineHeight = font.lineHeight + 1;
        float scale = Math.min(1.0F, (float) height / Math.max(1, lines.size() * lineHeight));
        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0.0F);
        graphics.pose().scale(scale, scale, 1.0F);
        for (int i = 0; i < lines.size(); i++) {
            graphics.drawString(font, lines.get(i), 0, i * lineHeight, color, false);
        }
        graphics.pose().popPose();
    }

    static void drawNativeHeader(GuiGraphics graphics, Font font, int x, int y, int width, int height,
                                 Component title, Component detail, int accent) {
        drawHeaderBackground(graphics, x, y, width, height, accent);
        int textY = y + (height - font.lineHeight) / 2;
        int detailWidth = detail == null ? 0 : Math.min(font.width(detail), width / 2 - 8);
        drawNativeText(graphics, font, title, x + 9, textY, width - 18 - (detailWidth > 0 ? detailWidth + 8 : 0), TEXT);
        if (detail != null) {
            drawNativeText(graphics, font, detail, x + width - detailWidth - 9, textY, detailWidth, MUTED);
        }
    }

    static void drawNativeText(GuiGraphics graphics, Font font, Component text, int x, int y, int width, int color) {
        if (width <= 0) return;
        if (font.width(text) <= width) {
            graphics.drawString(font, text, x, y, color, false);
        } else {
            int ellipsis = font.width("\u2026");
            if (width < ellipsis) return;
            var shortened = font.getSplitter().headByWidth(text, width - ellipsis, Style.EMPTY);
            graphics.drawString(font, Language.getInstance().getVisualOrder(shortened), x, y, color, false);
            graphics.drawString(font, "\u2026", x + font.width(shortened), y, color, false);
        }
    }

    static void drawNativeParagraph(GuiGraphics graphics, Font font, Component text, int x, int y,
                                    int width, int height, int color) {
        var lines = font.split(text, width);
        int lineHeight = font.lineHeight + 1;
        int visible = Math.min(lines.size(), (height + 1) / lineHeight);
        for (int i = 0; i < visible; i++) {
            var line = lines.get(i);
            if (i == visible - 1 && visible < lines.size()) {
                int ellipsis = font.width("\u2026");
                int textWidth = Math.min(font.width(line), width - ellipsis);
                enableLocalScissor(graphics, x, y + i * lineHeight, x + textWidth, y + (i + 1) * lineHeight);
                graphics.drawString(font, line, x, y + i * lineHeight, color, false);
                graphics.popScissor();
                graphics.drawString(font, "\u2026", x + textWidth, y + i * lineHeight, color, false);
                break;
            }
            graphics.drawString(font, line, x, y + i * lineHeight, color, false);
        }
    }

    static void drawNativeControlLabel(GuiGraphics graphics, Font font, Component label,
                                       int x, int y, int width, int height, int color) {
        int margin = width < 14 ? 0 : 2;
        int available = width - margin * 2;
        int textWidth = Math.min(font.width(label), available);
        drawNativeText(graphics, font, label, x + (width - textWidth) / 2,
                y + (height - font.lineHeight) / 2, available, color);
    }

    static void drawInset(GuiGraphics graphics, int x, int y, int width, int height, boolean focused) {
        graphics.fill(x, y, x + width, y + height, RECESSED);
        graphics.renderOutline(x, y, width, height, focused ? SCREEN_ACCENT : BORDER);
    }

    static void drawControl(GuiGraphics graphics, int x, int y, int width, int height,
                            int accent, boolean selected, boolean highlighted, boolean enabled) {
        int fill = !enabled ? RECESSED : highlighted || selected ? 0xFF344456 : HEADER;
        graphics.fill(x, y, x + width, y + height, fill);
        graphics.renderOutline(x, y, width, height, enabled && (selected || highlighted) ? accent : BORDER);
        if (selected && enabled) {
            graphics.fill(x + 1, y + height - 2, x + width - 1, y + height - 1, accent);
        }
    }

    static void drawControlLabel(GuiGraphics graphics, Font font, Component label, int x, int y, int width, int height, int color) {
        drawFittedLine(graphics, font, label, x + 2, y, width - 4, height, true, color);
    }

    static String normalizeSearch(String value) {
        String normalized = Normalizer.normalize(value.strip().toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return SEARCH_ACCENTS.matcher(normalized).replaceAll("").replace('\u0131', 'i');
    }

    static boolean matchesSearch(String query, String id, Component label) {
        return query.isEmpty() || id.contains(query) || normalizeSearch(id.replace('_', ' ')).contains(query)
                || normalizeSearch(label.getString()).contains(query);
    }

    static class ActionButton extends com.boran.signbuilder.client.gui.GuiButton {
        private final boolean primary;
        private final Runnable action;

        ActionButton(int x, int y, int width, int height, Component label, boolean primary, Runnable action) {
            super(x, y, width, height, label);
            this.primary = primary;
            this.action = action;
        }

        @Override
        protected void renderWidget(GuiGraphics graphics, int mouseX, int mouseY, float partialTick) {
            drawControl(graphics, getX(), getY(), width, height, ACCENT, primary, isHoveredOrFocused(), active);
            renderLabel(graphics);
        }

        protected void renderLabel(GuiGraphics graphics) {
            drawControlLabel(graphics, Minecraft.getInstance().font, getMessage(), getX(), getY(), width, height,
                    active ? TEXT : MUTED);
        }

        @Override
        public void onPress() {
            action.run();
        }

        @Override
        protected void updateWidgetNarration(NarrationElementOutput output) {
            defaultButtonNarrationText(output);
        }
    }

    public static void drawCenteredStringNoShadow(GuiGraphics graphics, Font font, Component text, int x, int y, int color) {
        graphics.drawString(font, text, x - font.width(text) / 2, y, color, true);
    }

    public static void drawCenteredStringNoShadow(GuiGraphics graphics, Font font, String text, int x, int y, int color) {
        graphics.drawString(font, text, x - font.width(text) / 2, y, color, true);
    }
    static final class NativeButton extends ActionButton {
        NativeButton(int x, int y, int width, int height, Component label, boolean primary, Runnable action) {
            super(x, y, width, height, label, primary, action);
        }

        @Override
        protected void renderLabel(GuiGraphics graphics) {
            drawNativeControlLabel(graphics, Minecraft.getInstance().font, getMessage(),
                    getX(), getY(), width, height, active ? TEXT : MUTED);
        }
    }
}
