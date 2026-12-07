package com.boran.signbuilder.client.render;

import com.boran.signbuilder.block.entity.StorefrontDesign.Logo;
import com.boran.signbuilder.util.LcdPixelArt;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

import java.util.LinkedHashMap;

public final class StorefrontLogoTextures {
    private static final int CACHE_SIZE = 128;
    private static final LinkedHashMap<LcdPixelArt, ResourceLocation> TEXTURES = new LinkedHashMap<>(16, 0.75F, true);
    private static int nextId;

    private StorefrontLogoTextures() {}

    public static ResourceLocation get(Logo logo) {
        LcdPixelArt key = logo.art();
        ResourceLocation existing = TEXTURES.get(key);
        if (existing != null) return existing;

        var manager = Minecraft.getInstance().getTextureManager();
        if (TEXTURES.size() == CACHE_SIZE) {
            var oldest = TEXTURES.pollFirstEntry();
            manager.release(oldest.getValue());
        }
        int size = logo.size();
        var image = new NativeImage(size, size, true);
        int[] pixels = logo.art().copyPixels(logo.art().blocksWide(), logo.art().blocksHigh());
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) image.setPixel(x, y, pixels[y * size + x]);
        }
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("signbuilder", "storefront_logo/" + nextId++);
        manager.register(id, new DynamicTexture(image));
        TEXTURES.put(key, id);
        return id;
    }

}
