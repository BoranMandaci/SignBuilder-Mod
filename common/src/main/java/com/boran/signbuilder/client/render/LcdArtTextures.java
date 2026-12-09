package com.boran.signbuilder.client.render;

import com.boran.signbuilder.util.LcdPixelArt;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayDeque;
import java.util.LinkedHashMap;

/** Render-thread cache for immutable LCD drawings. */
public final class LcdArtTextures {
    private static final int MAX_TEXTURES = 64;
    private static final int MAX_PIXELS = 1024 * 1024;
    private static final LinkedHashMap<LcdPixelArt, Entry> TEXTURES = new LinkedHashMap<>(16, 0.75F, true);
    private static final ArrayDeque<Integer> FREE_SLOTS = new ArrayDeque<>();
    private static int slots;
    private static int usedPixels;
    private static ClientLevel world;

    private record Entry(int slot, int pixels, ResourceLocation id) {}

    private LcdArtTextures() {}

    public static void tick(Minecraft client) {
        if (world == client.level) return;
        world = client.level;
        for (var entry : TEXTURES.values()) client.getTextureManager().release(entry.id());
        TEXTURES.clear();
        FREE_SLOTS.clear();
        slots = 0;
        usedPixels = 0;
    }

    static ResourceLocation get(LcdPixelArt art) {
        var client = Minecraft.getInstance();
        tick(client);
        Entry cached = TEXTURES.get(art);
        if (cached != null) return cached.id();

        int width = art.blocksWide() * LcdPixelArt.TILE_SIZE;
        int height = art.blocksHigh() * LcdPixelArt.TILE_SIZE;
        int pixels = width * height;
        var manager = client.getTextureManager();
        while (TEXTURES.size() >= MAX_TEXTURES || usedPixels + pixels > MAX_PIXELS) {
            var iterator = TEXTURES.values().iterator();
            Entry oldest = iterator.next();
            iterator.remove();
            manager.release(oldest.id());
            usedPixels -= oldest.pixels();
            FREE_SLOTS.addLast(oldest.slot());
        }
        int slot = FREE_SLOTS.isEmpty() ? slots++ : FREE_SLOTS.removeFirst();
        var id = new ResourceLocation("signbuilder", "lcd_art/" + slot);
        var image = new NativeImage(width, height, false);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) image.setPixelRGBA(x, y, com.boran.signbuilder.util.SignDisplayColors.abgr(art.pixelAt(x, y)));
        }
        manager.register(id, new DynamicTexture(image));
        TEXTURES.put(art, new Entry(slot, pixels, id));
        usedPixels += pixels;
        return id;
    }
}
