package com.boran.signbuilder.client;

import com.boran.signbuilder.block.entity.LcdTextFormatter;
import com.boran.signbuilder.util.LcdTextEffects;
import com.boran.signbuilder.util.RainbowColorHelper;
import net.minecraft.client.gui.Font;

public final class LcdTextAnimation {
    private LcdTextAnimation() {
    }

    public record Line(String text, float x, int color) {
    }

    public static Line sample(String text, int effects, float alignedX, float minX, float maxX, float textWidth,
                              double pixelsPerSecond, int speed, long time, int color, boolean eInk) {
        if (LcdTextEffects.has(effects, 3) && (time / switch (speed) {
            case 1 -> 800;
            case 3 -> 300;
            case 4 -> 150;
            default -> 500;
        } & 1L) != 0L) return null;

        boolean right = LcdTextEffects.has(effects, 2);
        if (right || LcdTextEffects.has(effects, 1)
                || (LcdTextEffects.has(effects, 9) && textWidth > maxX - minX)) {
            double track = maxX - minX + textWidth + 12;
            long cycle = Math.max(100L, (long) (1000.0 * track / pixelsPerSecond));
            float offset = (float) (Math.floorMod(time, cycle) * track / cycle);
            alignedX = right ? minX - textWidth + offset : maxX - offset;
        } else if (LcdTextEffects.has(effects, 10)) {
            float edge = maxX - textWidth;
            float travel = Math.abs(edge - minX);
            long duration = Math.max(400L, (long) (2000 * travel / pixelsPerSecond));
            double phase = (double) Math.floorMod(time, duration) / duration;
            alignedX = Math.min(minX, edge) + travel * (float) (1.0 - Math.abs(2.0 * phase - 1.0));
        }

        if (LcdTextEffects.has(effects, 4) || LcdTextEffects.has(effects, 13)) {
            int delay = switch (speed) {
                case 1 -> 250;
                case 3 -> 90;
                case 4 -> 50;
                default -> 150;
            };
            if (LcdTextEffects.has(effects, 13)) delay = Math.max(20, delay / 3);
            int length = LcdTextFormatter.countVisibleChars(text);
            int visible = (int) ((time / delay) % (length + 10));
            text = LcdTextFormatter.substringVisibleChars(text, Math.min(length, visible));
        } else if (LcdTextEffects.has(effects, 7)) {
            text = LcdTextFormatter.buildGlitchText(text, speed, time);
        }

        if (!usesGlyphs(effects)) color = shade(color, effects, speed, time, 0, eInk);
        return new Line(text, alignedX, color);
    }

    public static boolean usesGlyphs(int effects) {
        return LcdTextEffects.has(effects, 6) || LcdTextEffects.has(effects, 8)
                || LcdTextEffects.has(effects, 11) || LcdTextEffects.has(effects, 12);
    }

    @FunctionalInterface
    public interface GlyphSink {
        void draw(String text, float x, float y, int color);
    }

    public static void drawGlyphs(Font font, int fontStyle, Line line, int effects, float y,
                                  float minX, float maxX, int speed, long time, boolean eInk, GlyphSink sink) {
        String text = line.text();
        boolean rainbow = LcdTextEffects.has(effects, 8);
        boolean wave = LcdTextEffects.has(effects, 6);
        boolean drift = LcdTextEffects.has(effects, 11);
        StringBuilder formatting = new StringBuilder();
        double frequency = switch (speed) {
            case 1 -> 0.003;
            case 3 -> 0.010;
            case 4 -> 0.016;
            default -> 0.006;
        };
        double rainbowSpeed = switch (speed) {
            case 1 -> 0.0008;
            case 3 -> 0.0028;
            case 4 -> 0.0045;
            default -> 0.0016;
        };
        float x = line.x();
        int index = 0;
        for (int cursor = 0; cursor < text.length();) {
            char ch = text.charAt(cursor);
            if (ch == '\u00a7' && cursor + 1 < text.length()) {
                int rgb = LcdFontHelper.rgbAt(text, cursor);
                if (rgb >= 0) {
                    formatting.setLength(0);
                    int end = cursor + LcdFontHelper.RGB_FORMAT_LENGTH;
                    if (!rainbow) formatting.append(text, cursor, end);
                    cursor = end;
                    continue;
                }
                char code = Character.toLowerCase(text.charAt(cursor + 1));
                boolean colorCode = "0123456789abcdef".indexOf(code) >= 0;
                if (code == 'r' || colorCode) formatting.setLength(0);
                if (code != 'r' && (!rainbow || !colorCode)) formatting.append('\u00a7').append(code);
                cursor += 2;
                continue;
            }
            int size = Character.charCount(text.codePointAt(cursor));
            String glyph = text.substring(cursor, cursor + size);
            String styled = formatting.isEmpty() ? glyph : formatting + glyph;
            int width = LcdFontHelper.getWidth(font, styled, fontStyle);
            if (x >= minX && x + width <= maxX) {
                double phase = (time % 10000000L) * frequency;
                float offset = wave ? (float) (2.2 * Math.sin(phase + index * 0.45))
                        : drift ? (float) (2.0 * Math.sin(phase * 0.55)) : 0.0f;
                int color = line.color();
                if (rainbow) {
                    float hue = (float) (((time % 10000000L) * rainbowSpeed + index * 0.065) % 1);
                    color = RainbowColorHelper.hsbToRgb(hue, eInk ? 0.92f : 0.88f, eInk ? 0.60f : 1.0f);
                }
                sink.draw(styled, x, y + offset, shade(color, effects, speed, time, index, eInk));
            }
            cursor += size;
            x += width;
            index++;
        }
    }

    private static int shade(int color, int effects, int speed, long time, int index, boolean eInk) {
        boolean shimmer = LcdTextEffects.has(effects, 12);
        if (!shimmer && !LcdTextEffects.has(effects, 5)) return color;
        double frequency = switch (speed) {
            case 1 -> 0.002;
            case 3 -> 0.007;
            case 4 -> 0.012;
            default -> 0.004;
        };
        double wave = Math.sin((time % 10000000L) * frequency - (shimmer ? index * 0.55 : 0));
        double factor = eInk ? 0.80 + 0.20 * wave : 0.625 + 0.375 * wave;
        return ((int) ((color >> 16 & 255) * factor) << 16)
                | ((int) ((color >> 8 & 255) * factor) << 8) | (int) ((color & 255) * factor);
    }
}
