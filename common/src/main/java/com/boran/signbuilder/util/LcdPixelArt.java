package com.boran.signbuilder.util;

import net.minecraft.nbt.CompoundTag;

import java.util.Arrays;
import java.util.Base64;

public final class LcdPixelArt {
    public static final int TILE_SIZE = 16;
    public static final int MAX_BLOCKS = 32;
    public static final LcdPixelArt EMPTY = new LcdPixelArt(1, 1, new int[256]);
    private static final int[] LEGACY_COLORS = {0, 0xFFFFFFFF, 0xFF141922, 0xFF62DBEE, 0xFF75E199,
            0xFFFFCC66, 0xFFF78264, 0xFFB387F0, 0xFFFF85AC};

    private final int blocksWide;
    private final int blocksHigh;
    private final int[] pixels;
    private byte[] packedForStorage;
    private boolean compressedStorage;

    public LcdPixelArt(int blocksWide, int blocksHigh, int[] pixels) {
        this.blocksWide = blocksWide;
        this.blocksHigh = blocksHigh;
        // Transparent pixels after the final stroke do not need backing storage.
        int used = pixels.length;
        while (used > 0 && pixels[used - 1] == 0) used--;
        this.pixels = Arrays.copyOf(pixels, used);
    }

    public int blocksWide() { return blocksWide; }
    public int blocksHigh() { return blocksHigh; }

    public int pixelAt(int x, int y) {
        int index = y * blocksWide * TILE_SIZE + x;
        return index < pixels.length ? pixels[index] : 0;
    }

    public boolean isEmpty() {
        return pixels.length == 0;
    }

    public int[] copyPixels(int width, int height) {
        int[] result = new int[width * height * TILE_SIZE * TILE_SIZE];
        int stride = blocksWide * TILE_SIZE;
        int newStride = width * TILE_SIZE;
        int span = Math.min(stride, newStride);
        int rows = Math.min(blocksHigh, height) * TILE_SIZE;
        for (int y = 0, start = 0; y < rows && start < pixels.length; y++, start += stride) {
            System.arraycopy(pixels, start, result, y * newStride, Math.min(span, pixels.length - start));
        }
        return result;
    }

    // Separate opacity bits keep an all-opaque 32 x 32-block canvas below the payload limit.
    private byte[] pack() {
        int count = blocksWide * blocksHigh * TILE_SIZE * TILE_SIZE;
        int rgbSize = count * 3;
        byte[] bytes = new byte[rgbSize + count / 8];
        for (int i = 0; i < pixels.length; i++) {
            int color = pixels[i];
            if (color == 0) continue;
            bytes[i * 3] = (byte) (color >> 16);
            bytes[i * 3 + 1] = (byte) (color >> 8);
            bytes[i * 3 + 2] = (byte) color;
            bytes[rgbSize + i / 8] |= (byte) (1 << (i % 8));
        }
        return bytes;
    }

    private static LcdPixelArt unpack(int width, int height, byte[] bytes) {
        if (width < 1 || width > MAX_BLOCKS || height < 1 || height > MAX_BLOCKS) return null;
        int count = width * height * TILE_SIZE * TILE_SIZE;
        int rgbSize = count * 3;
        if (bytes.length != rgbSize + count / 8) return null;
        int[] colors = new int[count];
        for (int i = 0; i < count; i++) {
            if ((bytes[rgbSize + i / 8] & (1 << (i % 8))) != 0) {
                colors[i] = 0xFF000000 | (Byte.toUnsignedInt(bytes[i * 3]) << 16)
                        | (Byte.toUnsignedInt(bytes[i * 3 + 1]) << 8) | Byte.toUnsignedInt(bytes[i * 3 + 2]);
            }
        }
        return new LcdPixelArt(width, height, colors);
    }

    private synchronized byte[] storageBytes() {
        if (packedForStorage == null) {
            byte[] raw = pack();
            byte[] compressed = new byte[raw.length];
            var compressor = new java.util.zip.Deflater(java.util.zip.Deflater.BEST_SPEED);
            try {
                compressor.setInput(raw);
                compressor.finish();
                int length = compressor.deflate(compressed);
                compressedStorage = compressor.finished() && length < raw.length;
                packedForStorage = compressedStorage ? java.util.Arrays.copyOf(compressed, length) : raw;
            } finally {
                compressor.end();
            }
        }
        return packedForStorage;
    }

    public int storedSize() {
        return isEmpty() ? 0 : storageBytes().length + 64;
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        if (!isEmpty()) {
            tag.putInt("Width", blocksWide);
            tag.putInt("Height", blocksHigh);
            byte[] bytes = storageBytes();
            tag.putByteArray(compressedStorage ? "Packed" : "Pixels", bytes.clone());
        }
        return tag;
    }

    public static LcdPixelArt load(CompoundTag tag) {
        int width = tag.getInt("Width");
        int height = tag.getInt("Height");
        if (width < 1 || width > MAX_BLOCKS || height < 1 || height > MAX_BLOCKS) return EMPTY;
        byte[] bytes;
        if (tag.contains("Packed")) {
            int count = width * height * TILE_SIZE * TILE_SIZE;
            bytes = new byte[count * 3 + count / 8];
            byte[] packed = tag.getByteArray("Packed");
            if (packed.length >= bytes.length) return EMPTY;
            var inflater = new java.util.zip.Inflater();
            try {
                inflater.setInput(packed);
                if (inflater.inflate(bytes) != bytes.length || !inflater.finished() || inflater.getRemaining() != 0) return EMPTY;
            } catch (java.util.zip.DataFormatException invalid) {
                return EMPTY;
            } finally {
                inflater.end();
            }
        } else {
            bytes = tag.getByteArray("Pixels");
        }
        LcdPixelArt art = unpack(width, height, bytes);
        return art == null ? EMPTY : art;
    }

    public String copyCode() {
        return blocksWide + ":" + blocksHigh + ":" + Base64.getEncoder().encodeToString(pack());
    }

    public static LcdPixelArt fromCopyCode(String code) {
        if (code.length() > 1_100_000) return null;
        String[] parts = code.split(":", 3);
        if (parts.length != 3) return fromLegacyLogo(code);
        try {
            return unpack(Integer.parseInt(parts[0]), Integer.parseInt(parts[1]), Base64.getDecoder().decode(parts[2]));
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }

    public static LcdPixelArt fromLegacyLogo(String logo) {
        int[] pixels = new int[TILE_SIZE * TILE_SIZE];
        if (logo.length() == pixels.length) {
            for (int i = 0; i < pixels.length; i++) {
                int index = logo.charAt(i) - '0';
                if (index < 0 || index >= LEGACY_COLORS.length) return null;
                pixels[i] = LEGACY_COLORS[index];
            }
        } else if (logo.length() == pixels.length * 6) {
            for (int i = 0; i < pixels.length; i++) {
                int start = i * 6;
                if (logo.startsWith("------", start)) continue;
                try {
                    pixels[i] = 0xFF000000 | Integer.parseUnsignedInt(logo, start, start + 6, 16);
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        } else {
            return null;
        }
        return new LcdPixelArt(1, 1, pixels);
    }

    @FunctionalInterface
    public interface RunConsumer {
        void draw(int x, int y, int width, int color);
    }

    public void forEachRun(int width, int height, RunConsumer consumer) {
        if (isEmpty()) return;
        int stride = blocksWide * TILE_SIZE;
        int visibleWidth = Math.min(stride, width * TILE_SIZE);
        int visibleHeight = Math.min(blocksHigh, height) * TILE_SIZE;
        for (int y = 0, row = 0; y < visibleHeight && row < pixels.length; y++, row += stride) {
            int end = Math.min(visibleWidth, pixels.length - row);
            for (int x = 0; x < end;) {
                int start = x;
                int color = pixels[row + x++];
                while (x < end && pixels[row + x] == color) x++;
                if (color != 0) consumer.draw(start, y, x - start, color);
            }
        }
    }
}
