package com.boran.signbuilder.item;

/** Re-positions glyphs by distance along the same curve used by the panel builder. */
public final class ArchTextLayout {
    private static final float[][][] OFFSETS = new float[2][ArchBlueprint.TEXT_LIMIT][];

    static {
        for (int height = 1; height <= 2; height++) {
            for (int span = 2; span < ArchBlueprint.TEXT_LIMIT; span++) {
                float[] offsets = new float[span + 1];
                double maxSlope = -curvature(span, height) * span / 2;
                double length = arc(1, maxSlope);
                for (int index = 1; index < span; index++) {
                    double position = (2.0 * index / span) - 1;
                    double low = -1;
                    double high = 1;
                    for (int step = 0; step < 18; step++) {
                        double mid = (high + low) / 2;
                        if (arc(mid, maxSlope) < position * length) low = mid;
                        else high = mid;
                    }
                    offsets[index] = (float) (((high + low) / 2 - position) * span / 2);
                }
                OFFSETS[height - 1][span] = offsets;
            }
        }
    }

    private ArchTextLayout() {}

    static float rise(int span, int height) {
        return Math.min(height == 2 ? 4.0F : 2.0F, span * (height == 2 ? 0.24F : 0.14F));
    }

    public static float curvature(int span, int height) {
        return -8 * rise(span, height) / (span * span);
    }

    public static int legacySpan(float slope, float curvature) {
        if (!Float.isFinite(curvature) || curvature >= 0) return 0;
        for (int span = 2; span < ArchBlueprint.TEXT_LIMIT; span++) {
            double index = span / 2.0 + slope / curvature;
            if (index < -0.0001 || index > span + 0.0001 || Math.abs(index - Math.round(index)) > 0.0001) continue;
            if (Math.abs(curvature - curvature(span, 1)) < 0.0001 || Math.abs(curvature - curvature(span, 2)) < 0.0001) return span;
        }
        return 0;
    }

    public static float offset(float slope, float curvature, int span) {
        if (span < 2 || span >= ArchBlueprint.TEXT_LIMIT || !Float.isFinite(curvature) || curvature >= 0) return 0;
        int index = net.minecraft.util.Mth.clamp(Math.round(span / 2F + slope / curvature), 0, span);
        int height = Math.abs(curvature - curvature(span, 1)) <= Math.abs(curvature - curvature(span, 2)) ? 0 : 1;
        return OFFSETS[height][span][index];
    }

    private static double arc(double position, double maxSlope) {
        double t = position * maxSlope;
        double root = Math.sqrt(1 + t * t);
        return (t * root + Math.log(t + root)) / (2 * maxSlope);
    }
}
