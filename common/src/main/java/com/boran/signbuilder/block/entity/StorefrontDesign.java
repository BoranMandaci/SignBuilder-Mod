package com.boran.signbuilder.block.entity;

import com.boran.signbuilder.util.LcdPixelArt;
import com.boran.signbuilder.util.SignText;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

public record StorefrontDesign(String title, String subtitle, int background, int frame, int textColor, Logo logo) {
    public static final int TITLE_LIMIT = 36;
    public static final int SUBTITLE_LIMIT = 48;
    public static final int LOGO_TILES = 6;
    public static final int LOGO_SIZE = LOGO_TILES * LcdPixelArt.TILE_SIZE;
    private static final int LEGACY_TILES = 4;
    private static final int IMPORTED_LOGO = 0x80;
    private static final int MAX_IMAGE_BYTES = LOGO_SIZE * LOGO_SIZE * 25 / 8;
    public static final StorefrontDesign DEFAULT = new StorefrontDesign("", "", 0x1D4D43, 0xC1CFBD, 0xF6F3E5, Logo.EMPTY);

    public record Logo(LcdPixelArt art, int width, int height, boolean imported) {
        public static final Logo EMPTY = new Logo(LcdPixelArt.EMPTY, 0, 0);

        public Logo(LcdPixelArt art, int width, int height) { this(art, width, height, false); }

        public Logo {
            int side = art.blocksWide() * LcdPixelArt.TILE_SIZE;
            if (art.isEmpty() || art.blocksWide() != art.blocksHigh() || !supported(art.blocksWide())) {
                art = LcdPixelArt.EMPTY;
                width = height = 0;
                imported = false;
            } else {
                width = net.minecraft.util.Mth.clamp(width, 1, side);
                height = net.minecraft.util.Mth.clamp(height, 1, side);
            }
        }

        public boolean isEmpty() { return art.isEmpty(); }
        public int size() { return art.blocksWide() * LcdPixelArt.TILE_SIZE; }

        public LcdPixelArt drawing() {
            if (isEmpty() || size() == LOGO_SIZE) return art;
            int side = size();
            int[] source = art.copyPixels(art.blocksWide(), art.blocksHigh());
            int[] pixels = new int[LOGO_SIZE * LOGO_SIZE];
            for (int y = 0; y < LOGO_SIZE; y++) {
                for (int x = 0; x < LOGO_SIZE; x++) {
                    pixels[y * LOGO_SIZE + x] = source[(y * side / LOGO_SIZE) * side + x * side / LOGO_SIZE];
                }
            }
            return new LcdPixelArt(LOGO_TILES, LOGO_TILES, pixels);
        }
    }

    public StorefrontDesign {
        title = SignText.clean(title, TITLE_LIMIT);
        subtitle = SignText.clean(subtitle, SUBTITLE_LIMIT);
        background &= 0xFFFFFF;
        frame &= 0xFFFFFF;
        textColor &= 0xFFFFFF;
    }

    private static boolean supported(int tiles) { return tiles == LOGO_TILES || tiles == LEGACY_TILES; }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Title", title);
        tag.putString("Subtitle", subtitle);
        tag.putInt("Background", background);
        tag.putInt("Frame", frame);
        tag.putInt("TextColor", textColor);
        tag.put("Logo", logo.art.save());
        if (!logo.isEmpty()) {
            tag.putInt("LogoWidth", logo.width);
            tag.putInt("LogoHeight", logo.height);
            tag.putBoolean("ImportedLogo", logo.imported);
        }
        return tag;
    }

    public static StorefrontDesign load(CompoundTag tag) {
        if (tag.isEmpty()) return DEFAULT;
        CompoundTag image = tag.getCompound("Logo");
        int tiles = image.getInt("Width");
        Logo logo = Logo.EMPTY;
        if (supported(tiles) && image.getInt("Height") == tiles) {
            int size = tiles * LcdPixelArt.TILE_SIZE;
            int width = tag.contains("LogoWidth") ? tag.getInt("LogoWidth") : size;
            int height = tag.contains("LogoHeight") ? tag.getInt("LogoHeight") : size;
            boolean imported = tag.contains("ImportedLogo") ? tag.getBoolean("ImportedLogo") : width != height;
            logo = new Logo(LcdPixelArt.load(image), width, height, imported);
        }
        return new StorefrontDesign(tag.getString("Title"), tag.getString("Subtitle"), tag.getInt("Background"),
                tag.getInt("Frame"), tag.getInt("TextColor"), logo);
    }

    public void write(FriendlyByteBuf buffer) {
        buffer.writeUtf(title, TITLE_LIMIT * 2);
        buffer.writeUtf(subtitle, SUBTITLE_LIMIT * 2);
        buffer.writeMedium(background);
        buffer.writeMedium(frame);
        buffer.writeMedium(textColor);
        if (logo.isEmpty()) {
            buffer.writeByte(0);
            return;
        }
        buffer.writeByte(logo.art.blocksWide() | (logo.imported ? IMPORTED_LOGO : 0));
        buffer.writeByte(logo.width);
        buffer.writeByte(logo.height);
        CompoundTag image = logo.art.save();
        boolean compressed = image.contains("Packed");
        buffer.writeBoolean(compressed);
        buffer.writeByteArray(image.getByteArray(compressed ? "Packed" : "Pixels"));
    }

    public static StorefrontDesign read(FriendlyByteBuf buffer) { return read(buffer, false); }

    public static StorefrontDesign readLegacy(FriendlyByteBuf buffer) { return read(buffer, true); }

    private static StorefrontDesign read(FriendlyByteBuf buffer, boolean legacy) {
        String title = buffer.readUtf(TITLE_LIMIT * 2);
        String subtitle = buffer.readUtf(SUBTITLE_LIMIT * 2);
        int background = buffer.readUnsignedMedium();
        int frame = buffer.readUnsignedMedium();
        int textColor = buffer.readUnsignedMedium();
        Logo logo = Logo.EMPTY;
        int flags = legacy ? LEGACY_TILES : buffer.readUnsignedByte();
        int tiles = flags & ~IMPORTED_LOGO;
        if (tiles != 0) {
            if (!supported(tiles)) throw new IllegalArgumentException("Unsupported storefront image size");
            int side = tiles * LcdPixelArt.TILE_SIZE;
            int width = legacy ? side : buffer.readUnsignedByte();
            int height = legacy ? side : buffer.readUnsignedByte();
            boolean compressed = !legacy && buffer.readBoolean();
            byte[] bytes = buffer.readByteArray(MAX_IMAGE_BYTES);
            CompoundTag image = new CompoundTag();
            image.putInt("Width", tiles);
            image.putInt("Height", tiles);
            image.putByteArray(compressed ? "Packed" : "Pixels", bytes);
            logo = new Logo(LcdPixelArt.load(image), width, height, (flags & IMPORTED_LOGO) != 0 || width != height);
        }
        return new StorefrontDesign(title, subtitle, background, frame, textColor, logo);
    }
}
