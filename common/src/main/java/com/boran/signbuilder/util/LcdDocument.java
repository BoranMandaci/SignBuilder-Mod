package com.boran.signbuilder.util;

import java.util.ArrayList;
import java.util.List;

public final class LcdDocument {
    public static final int MAX_LINES = 64;
    public static final int MAX_LINE_LENGTH = 256;
    private static final int EFFECT_MASK = (1 << 13) - 1;
    private static final int HEADING = 1 << 13;
    private static final int ALIGN_SHIFT = 14;

    private LcdDocument() {}

    public static List<String> split(String text) {
        List<String> lines = new ArrayList<>();
        for (String line : (text == null ? "" : text).split("\\R", MAX_LINES + 1)) {
            if (lines.size() == MAX_LINES) break;
            lines.add(limitLine(line));
        }
        return lines;
    }

    public static String limitLine(String line) {
        if (line.length() <= MAX_LINE_LENGTH) return line;
        int end = Character.isHighSurrogate(line.charAt(MAX_LINE_LENGTH - 1)) ? MAX_LINE_LENGTH - 1 : MAX_LINE_LENGTH;
        return line.substring(0, end);
    }

    public static int style(int effects, boolean heading, int alignment) {
        return LcdTextEffects.normalize(effects) | (heading ? HEADING : 0)
                | ((net.minecraft.util.Mth.clamp(alignment, -1, 2) + 1) << ALIGN_SHIFT);
    }

    public static int effects(int style) { return LcdTextEffects.normalize(style & EFFECT_MASK); }
    public static boolean heading(int style) { return (style & HEADING) != 0; }
    public static int alignment(int style) { return ((style >> ALIGN_SHIFT) & 3) - 1; }

    public static int[] sanitizeStyles(int[] styles) {
        int[] clean = new int[Math.min(MAX_LINES, styles.length)];
        for (int i = 0; i < clean.length; i++) {
            int entry = styles[i];
            clean[i] = style(effects(entry), heading(entry), alignment(entry));
        }
        return clean;
    }

    public static float lineScale(int style) { return heading(style) ? 1.40f : 1.0f; }
}
