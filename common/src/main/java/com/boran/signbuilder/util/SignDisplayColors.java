package com.boran.signbuilder.util;

import net.minecraft.world.item.DyeColor;

public final class SignDisplayColors {
    private SignDisplayColors() {}

    public static int dyeRgb(DyeColor dye) {
        float[] rgb = dye.getTextureDiffuseColors();
        return (Math.round(rgb[0] * 255) << 16) | (Math.round(rgb[1] * 255) << 8) | Math.round(rgb[2] * 255);
    }

    public static int abgr(int argb) {
        return (argb & 0xFF00FF00) | ((argb >>> 16) & 0xFF) | ((argb & 0xFF) << 16);
    }
}
