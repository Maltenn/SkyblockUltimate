package io.github.maltenn.skyblockultimate.core.ui;

/**
 * WCAG 2.2 contrast between two colours, and alpha blending to measure a translucent colour over
 * a backdrop. Used by the theme contrast test (design-language.md section 2.9) and available to
 * anything that has to pick a readable colour at run time.
 */
public final class Contrast {
    private Contrast() {
    }

    /** The contrast ratio of two opaque colours, from 1 to 21. Alpha is ignored. */
    public static double ratio(int a, int b) {
        double la = luminance(a);
        double lb = luminance(b);
        return (Math.max(la, lb) + 0.05) / (Math.min(la, lb) + 0.05);
    }

    /** {@code top} drawn at its own alpha over {@code bottom}; the result is opaque. */
    public static int over(int top, int bottom) {
        return over(top, (top >>> 24) / 255.0, bottom);
    }

    /** {@code top} drawn at {@code alpha} (0 to 1, its own alpha ignored) over {@code bottom}. */
    public static int over(int top, double alpha, int bottom) {
        int r = mix(top >> 16 & 0xFF, bottom >> 16 & 0xFF, alpha);
        int g = mix(top >> 8 & 0xFF, bottom >> 8 & 0xFF, alpha);
        int b = mix(top & 0xFF, bottom & 0xFF, alpha);
        return 0xFF000000 | r << 16 | g << 8 | b;
    }

    /** Relative luminance of an sRGB colour, from 0 (black) to 1 (white). */
    public static double luminance(int argb) {
        return 0.2126 * channel(argb >> 16 & 0xFF) + 0.7152 * channel(argb >> 8 & 0xFF) + 0.0722 * channel(argb & 0xFF);
    }

    private static double channel(int value) {
        double c = value / 255.0;
        return c <= 0.04045 ? c / 12.92 : Math.pow((c + 0.055) / 1.055, 2.4);
    }

    private static int mix(int top, int bottom, double alpha) {
        return (int) Math.round(top * alpha + bottom * (1 - alpha));
    }
}
