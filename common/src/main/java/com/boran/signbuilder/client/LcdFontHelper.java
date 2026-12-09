package com.boran.signbuilder.client;

import net.minecraft.client.gui.Font;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.StringDecomposer;

public class LcdFontHelper {

    public static final int FONT_DOT_MATRIX = 0;
    public static final int FONT_DIGITAL_SEGMENT = 1;
    public static final int FONT_MODERN_LCD = 2;
    public static final int FONT_RETRO_ARCADE = 3;
    public static final int FONT_VANILLA = 4;
    public static final int FONT_COUNT = 5;

    public static final ResourceLocation FONT_DOT_MATRIX_LOC = ResourceLocation.fromNamespaceAndPath("signbuilder", "dot_matrix");
    public static final ResourceLocation FONT_DIGITAL_SEGMENT_LOC = ResourceLocation.fromNamespaceAndPath("signbuilder", "digital_segment");
    public static final ResourceLocation FONT_MODERN_LCD_LOC = ResourceLocation.fromNamespaceAndPath("signbuilder", "modern_lcd");
    public static final ResourceLocation FONT_RETRO_ARCADE_LOC = ResourceLocation.fromNamespaceAndPath("signbuilder", "retro_arcade");

    public static final String[] FONT_STYLE_KEYS = {
            "gui.signbuilder.lcd.font.dot_matrix",
            "gui.signbuilder.lcd.font.digital_segment",
            "gui.signbuilder.lcd.font.modern_lcd",
            "gui.signbuilder.lcd.font.retro_arcade",
            "gui.signbuilder.lcd.font.vanilla"
    };

    public static final String[] FONT_STYLE_TOOLTIPS = {
            "gui.signbuilder.lcd.font.dot_matrix.tooltip",
            "gui.signbuilder.lcd.font.digital_segment.tooltip",
            "gui.signbuilder.lcd.font.modern_lcd.tooltip",
            "gui.signbuilder.lcd.font.retro_arcade.tooltip",
            "gui.signbuilder.lcd.font.vanilla.tooltip"
    };

    public static ResourceLocation getFontLocation(int fontStyle) {
        return switch (fontStyle) {
            case FONT_DOT_MATRIX -> FONT_DOT_MATRIX_LOC;
            case FONT_DIGITAL_SEGMENT -> FONT_DIGITAL_SEGMENT_LOC;
            case FONT_MODERN_LCD -> FONT_MODERN_LCD_LOC;
            case FONT_RETRO_ARCADE -> FONT_RETRO_ARCADE_LOC;
            default -> Style.DEFAULT_FONT;
        };
    }

    public static final Style[] FONT_BASE_STYLES = new Style[] {
            Style.EMPTY.withFont(FONT_DOT_MATRIX_LOC),
            Style.EMPTY.withFont(FONT_DIGITAL_SEGMENT_LOC),
            Style.EMPTY.withFont(FONT_MODERN_LCD_LOC),
            Style.EMPTY.withFont(FONT_RETRO_ARCADE_LOC),
            Style.EMPTY.withFont(Style.DEFAULT_FONT)
    };

    public static Style getBaseStyle(int fontStyle) {
        if (fontStyle >= 0 && fontStyle < FONT_BASE_STYLES.length) {
            return FONT_BASE_STYLES[fontStyle];
        }
        return FONT_BASE_STYLES[FONT_VANILLA];
    }

    public static final int RGB_FORMAT_LENGTH = 14;

    public static int rgbAt(String text, int at) {
        if (at + RGB_FORMAT_LENGTH > text.length() || text.charAt(at) != '\u00A7'
                || Character.toLowerCase(text.charAt(at + 1)) != 'x') return -1;
        int color = 0;
        for (int index = at + 2; index < at + RGB_FORMAT_LENGTH; index += 2) {
            int digit = Character.digit(text.charAt(index + 1), 16);
            if (text.charAt(index) != '\u00A7' || digit < 0) return -1;
            color = (color << 4) | digit;
        }
        return color;
    }

    public static FormattedCharSequence toFormatted(String text, int fontStyle) {
        if (text == null || text.isEmpty()) return FormattedCharSequence.EMPTY;
        Style baseStyle = getBaseStyle(fontStyle);
        if (!text.contains("\u00A7x") && !text.contains("\u00A7X")) {
            return sink -> StringDecomposer.iterateFormatted(text, 0, baseStyle, baseStyle, sink);
        }
        return sink -> {
            Style current = baseStyle;
            for (int i = 0; i < text.length(); ) {
                if (text.charAt(i) == '\u00A7') {
                    if (i + 1 == text.length()) break;
                    int rgb = rgbAt(text, i);
                    if (rgb >= 0) {
                        current = baseStyle.withColor(rgb);
                        i += RGB_FORMAT_LENGTH;
                        continue;
                    }
                    ChatFormatting format = ChatFormatting.getByCode(Character.toLowerCase(text.charAt(i + 1)));
                    if (format != null) current = format == ChatFormatting.RESET ? baseStyle : current.applyLegacyFormat(format);
                    i += 2;
                    continue;
                }
                int cp = text.codePointAt(i);
                if (!sink.accept(i, current, cp)) return false;
                i += Character.charCount(cp);
            }
            return true;
        };
    }

    private static final int CACHE_SIZE = 64;
    private static final String[] CACHED_KEYS = new String[CACHE_SIZE];
    private static final int[] CACHED_WIDTHS = new int[CACHE_SIZE];

    public static int getWidth(Font font, String text, int fontStyle) {
        if (text == null || text.isEmpty() || font == null) return 0;
        int hash = (text.hashCode() * 31 + fontStyle) & (CACHE_SIZE - 1);
        String cachedKey = CACHED_KEYS[hash];
        if (cachedKey != null && cachedKey.length() == text.length() + 1 && cachedKey.startsWith(text) && cachedKey.charAt(text.length()) == (char) ('0' + fontStyle)) {
            return CACHED_WIDTHS[hash];
        }
        int w = font.width(toFormatted(text, fontStyle));
        CACHED_KEYS[hash] = text + (char) ('0' + fontStyle);
        CACHED_WIDTHS[hash] = w;
        return w;
    }

    public static Component getFontNameComponent(int fontStyle) {
        int idx = Math.max(0, Math.min(FONT_COUNT - 1, fontStyle));
        return Component.translatable(FONT_STYLE_KEYS[idx]);
    }
}
