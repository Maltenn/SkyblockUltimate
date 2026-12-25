package io.github.maltenn.skyblockultimate.core.ui;

/** Small ARGB helpers for painters and surface recipes. Nothing allocates. */
public final class Colors {
    private Colors() {
    }

    /** {@code a} and {@code b} mixed per channel, alpha included; {@code t} 0 gives {@code a}. */
    public static int mix(int a, int b, float t) {
        if (t <= 0) {
            return a;
        }
        if (t >= 1) {
            return b;
        }
        int alpha = channel(a >>> 24, b >>> 24, t);
        int red = channel(a >> 16 & 0xFF, b >> 16 & 0xFF, t);
        int green = channel(a >> 8 & 0xFF, b >> 8 & 0xFF, t);
        int blue = channel(a & 0xFF, b & 0xFF, t);
        return alpha << 24 | red << 16 | green << 8 | blue;
    }

    private static int channel(int a, int b, float t) {
        return Math.round(a + (b - a) * t);
    }

    /** The colour with another alpha, 0 to 255. */
    public static int withAlpha(int argb, int alpha) {
        return Math.clamp(alpha, 0, 255) << 24 | argb & 0x00FFFFFF;
    }

    /** The colour with its alpha multiplied by {@code factor}. */
    public static int scaleAlpha(int argb, float factor) {
        return withAlpha(argb, Math.round((argb >>> 24) * factor));
    }

    private static final int READABLE = 96;

    /**
     * The colour light enough for text straight over the world: dark blue, dark red or black move toward
     * white until they read, every other colour stays as it is.
     */
    public static int readable(int argb) {
        int light = ((argb >> 16 & 0xFF) * 54 + (argb >> 8 & 0xFF) * 183 + (argb & 0xFF) * 19) >> 8;
        return light >= READABLE ? argb
                : mix(argb, argb | 0x00FFFFFF, (READABLE - light) / (float) (255 - light));
    }

    /** The RGB of {@code rgb} with the alpha of {@code alphaFrom}. */
    public static int rgbWithAlphaOf(int rgb, int alphaFrom) {
        return alphaFrom & 0xFF000000 | rgb & 0x00FFFFFF;
    }

    /**
     * The colour of a three-stop gradient at {@code t} (0 to 1): {@code first} at 0, {@code mid} at
     * {@code midStop}, {@code last} at 1.
     */
    public static int threeStop(int first, int mid, float midStop, int last, float t) {
        if (t <= midStop) {
            return midStop <= 0 ? mid : mix(first, mid, t / midStop);
        }
        return midStop >= 1 ? mid : mix(mid, last, (t - midStop) / (1 - midStop));
    }
}
