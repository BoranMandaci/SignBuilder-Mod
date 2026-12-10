package com.boran.signbuilder.util;

/** Old saves use individual IDs. The marker identifies a combination of independent effect layers. */
public final class LcdTextEffects {
    public static final int COUNT = 14;
    private static final int COMPOSITE = 1 << 12;
    private static final int[] MASKS = {0, 7, 7, 384, 24, 384, 96, 24, 512, 7, 7, 96, 384, 24};
    private static final int[] VALUES = {0, 1, 2, 128, 8, 256, 32, 16, 512, 3, 4, 64, 384, 24};

    public enum Group {
        TRAVEL(7), REVEAL(24), SHAPE(96), LIGHT(384), COLOR(512);

        private final int mask;

        Group(int mask) {
            this.mask = mask;
        }
    }

    public static Group groupOf(int effect) {
        if (effect <= 0 || effect >= COUNT) return null;
        for (Group group : Group.values()) {
            if (MASKS[effect] == group.mask) return group;
        }
        return null;
    }

    public static int activeEffect(int setting, Group group) {
        int bits = layers(setting) & group.mask;
        for (int effect = 1; effect < COUNT; effect++) {
            if (MASKS[effect] == group.mask && VALUES[effect] == bits) return effect;
        }
        return 0;
    }

    public static int count(int setting) {
        int count = 0;
        int bits = layers(setting);
        for (Group group : Group.values()) {
            if ((bits & group.mask) != 0) count++;
        }
        return count;
    }

    private LcdTextEffects() {
    }

    public static int normalize(int setting) {
        if (setting >= 0 && setting < COUNT) return setting;
        if ((setting & ~1023) != COMPOSITE || (setting & 7) > 4 || (setting & 96) == 96) return 0;
        return setting;
    }

    public static int override(int setting) {
        return setting < 0 ? -1 : normalize(setting);
    }

    private static int layers(int setting) {
        int mode = normalize(setting);
        return mode < COUNT ? VALUES[mode] : mode & 1023;
    }

    public static boolean has(int setting, int effect) {
        if (effect < 0 || effect >= COUNT) return false;
        int bits = layers(setting);
        return effect == 0 ? bits == 0 : (bits & MASKS[effect]) == VALUES[effect];
    }

    public static int toggle(int setting, int effect) {
        if (effect <= 0 || effect >= COUNT) return 0;
        int bits = layers(setting) & ~MASKS[effect];
        if (!has(setting, effect)) bits |= VALUES[effect];
        for (int i = 0; i < COUNT; i++) {
            if (bits == VALUES[i]) return i;
        }
        return COMPOSITE | bits;
    }
}
