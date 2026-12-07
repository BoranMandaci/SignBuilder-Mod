package com.boran.signbuilder.client;

import com.boran.signbuilder.block.entity.StorefrontDesign;
import com.boran.signbuilder.util.LcdPixelArt;

import javax.imageio.ImageIO;
import javax.imageio.stream.FileImageInputStream;
import java.awt.AlphaComposite;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class StorefrontImageImport {
    private static final int MAX_DIMENSION = 4096;
    private static final long MAX_FILE_SIZE = 16L * 1024 * 1024;

    private StorefrontImageImport() {}

    public static StorefrontDesign.Logo readPng(Path path) throws IOException {
        if (!Files.isRegularFile(path) || Files.size(path) > MAX_FILE_SIZE) throw new IOException("Invalid image size");
        var readers = ImageIO.getImageReadersByFormatName("png");
        if (!readers.hasNext()) throw new IOException("PNG decoder unavailable");
        var reader = readers.next();
        try (var stream = new FileImageInputStream(path.toFile())) {
            reader.setInput(stream, true, true);
            int width = reader.getWidth(0), height = reader.getHeight(0);
            if (width < 1 || height < 1 || width > MAX_DIMENSION || height > MAX_DIMENSION) {
                throw new IOException("Invalid image dimensions");
            }
            BufferedImage source = reader.read(0);
            int canvas = StorefrontDesign.LOGO_SIZE;
            double scale = canvas / (double) Math.max(width, height);
            int w = Math.max(1, (int) Math.round(width * scale));
            int h = Math.max(1, (int) Math.round(height * scale));
            var resized = new BufferedImage(canvas, canvas, BufferedImage.TYPE_INT_ARGB);
            var graphics = resized.createGraphics();
            try {
                graphics.setComposite(AlphaComposite.Src);
                graphics.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
                graphics.drawImage(source, (canvas - w) / 2, (canvas - h) / 2, w, h, null);
            } finally {
                graphics.dispose();
            }
            int[] pixels = resized.getRGB(0, 0, canvas, canvas, null, 0, canvas);
            for (int i = 0; i < pixels.length; i++) {
                pixels[i] = (pixels[i] >>> 24) >= 128 ? pixels[i] | 0xFF000000 : 0;
            }
            return new StorefrontDesign.Logo(new LcdPixelArt(StorefrontDesign.LOGO_TILES, StorefrontDesign.LOGO_TILES, pixels), w, h, true);
        } finally {
            reader.dispose();
        }
    }
}
