package com.boran.signbuilder.util;

import net.minecraft.nbt.CompoundTag;

import java.util.Arrays;
import java.util.List;

public record LcdLoopContent(String name, Document document, LcdPixelArt art) {
    public static final int MAX_NAME_LENGTH = 40;
    // Leave room in the 1 MiB payload for the base document, legacy steps and packet metadata.
    public static final int MAX_STORAGE_BYTES = 896 * 1024;
    public static final LcdLoopContent EMPTY = new LcdLoopContent("", null, null);

    public LcdLoopContent {
        name = name == null ? "" : name.strip();
        if (name.length() > MAX_NAME_LENGTH) {
            int end = Character.isHighSurrogate(name.charAt(MAX_NAME_LENGTH - 1)) ? MAX_NAME_LENGTH - 1 : MAX_NAME_LENGTH;
            name = name.substring(0, end);
        }
    }

    public record Document(List<String> lines, int[] styles, int speed, int[] corners) {
        public Document {
            lines = List.copyOf(LcdDocument.split(String.join("\n", lines)));
            styles = LcdDocument.sanitizeStyles(styles);
            speed = net.minecraft.util.Mth.clamp(speed, 1, 4);
            corners = Arrays.copyOf(corners, 4);
            for (int i = 0; i < corners.length; i++) corners[i] = net.minecraft.util.Mth.clamp(corners[i], 0, 11);
        }

        @Override public int[] styles() { return styles.clone(); }
        @Override public int[] corners() { return corners.clone(); }
        public int style(int line) { return line < styles.length ? styles[line] : 0; }
        public int corner(int index) { return corners[index]; }

        private CompoundTag save() {
            var tag = new CompoundTag();
            tag.putString("Lines", String.join("\n", lines));
            tag.putIntArray("Styles", styles);
            tag.putInt("Speed", speed);
            tag.putIntArray("Corners", corners);
            return tag;
        }

        private static Document load(CompoundTag tag) {
            return new Document(LcdDocument.split(tag.getString("Lines")), tag.getIntArray("Styles"),
                    tag.getInt("Speed"), tag.getIntArray("Corners"));
        }
    }

    public boolean isEmpty() { return name.isEmpty() && document == null && art == null; }

    public LcdLoopContent forStep(boolean textStep, boolean artStep) {
        return new LcdLoopContent(name, textStep ? document : null, artStep ? art : null);
    }

    public int storedSize() {
        int bytes = name.length() * 3 + 96;
        if (document != null) {
            bytes += 256 + 4 * document.styles.length;
            for (String line : document.lines()) bytes += line.length() * 3 + 3;
        }
        if (art != null) bytes += art.storedSize();
        return bytes;
    }

    public static boolean fits(LcdPixelArt art, List<LcdLoopContent> steps) {
        int bytes = art.storedSize();
        for (var step : steps) bytes += step.storedSize();
        return bytes <= MAX_STORAGE_BYTES;
    }

    public CompoundTag save() {
        var tag = new CompoundTag();
        if (!name.isEmpty()) tag.putString("Name", name);
        if (document != null) tag.put("Document", document.save());
        if (art != null) tag.put("Art", art.save());
        return tag;
    }

    public static LcdLoopContent load(CompoundTag tag) {
        return new LcdLoopContent(tag.getString("Name"), tag.contains("Document") ? Document.load(tag.getCompound("Document")) : null,
                tag.contains("Art") ? LcdPixelArt.load(tag.getCompound("Art")) : null);
    }
}
