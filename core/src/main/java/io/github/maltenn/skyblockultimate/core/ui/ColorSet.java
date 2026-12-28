package io.github.maltenn.skyblockultimate.core.ui;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A color set that changes the panels too, not only the accent (design-language.md section 2.3): every color of the
 * indigo palette is turned to another hue and keeps its brightness (WCAG luminance), so what passes the contrast
 * test in indigo passes it here. Hue and chroma are OKLCH.
 *
 * @param hue the hue of panels, lines and quiet text, in degrees
 * @param chroma how much of the indigo's color they keep, 0 to 1
 * @param accentHue the hue the accent takes
 * @param accentChroma how much color the accent keeps
 * @param spread how far the two ends of the signature gradient stand from the accent, 1 as in indigo
 */
public record ColorSet(double hue, double chroma, double accentHue, double accentChroma, double spread) {
    /** The hue of the indigo accent, which the other accent colors are measured from. */
    private static final double INDIGO = lch(0x7C74FF)[2];
    /** Quiet text sits right at the minimum in indigo. This much more light keeps rounding from taking it below. */
    private static final double TEXT_LIFT = 1.02;

    private static final Map<Long, Integer> TURNED = new ConcurrentHashMap<>();

    private enum Part { SURFACE, TEXT, ACCENT }

    /** A panel, a line or a shade of the night blue. Alpha is kept, and greys stay grey. */
    public int surface(int argb) {
        return turn(argb, Part.SURFACE);
    }

    /** Text that carries a little of the panels' color. */
    public int text(int argb) {
        return turn(argb, Part.TEXT);
    }

    /** A shade of the accent. */
    public int accent(int argb) {
        return turn(argb, Part.ACCENT);
    }

    private int turn(int argb, Part part) {
        int rgb = argb & 0xFFFFFF;
        if ((rgb >> 8) == (rgb & 0xFFFF)) {
            return argb;
        }
        long key = (long) hashCode() << 32 | (long) part.ordinal() << 24 | rgb;
        return argb & 0xFF000000 | TURNED.computeIfAbsent(key, k -> compute(rgb, part));
    }

    private int compute(int rgb, Part part) {
        double[] lch = lch(rgb);
        double light = Contrast.luminance(rgb);
        return switch (part) {
            case SURFACE -> fit(light, lch[1] * chroma, hue);
            case TEXT -> fit(Math.min(1, light * TEXT_LIFT), lch[1] * Math.min(1, chroma + 0.15), hue);
            case ACCENT -> fit(light, lch[1] * accentChroma,
                    accentHue + spread * ((lch[2] - INDIGO + 540) % 360 - 180));
        };
    }

    /** The color of this luminance and hue, with as much of the chroma as the screen can show. */
    private static int fit(double light, double chroma, double hue) {
        for (double c = chroma;; c *= 0.94) {
            double low = 0;
            double high = 1;
            for (int i = 0; i < 26; i++) {
                double mid = (low + high) / 2;
                double[] at = linear(mid, c, hue);
                if (0.2126 * clamp(at[0]) + 0.7152 * clamp(at[1]) + 0.0722 * clamp(at[2]) < light) {
                    low = mid;
                } else {
                    high = mid;
                }
            }
            double[] rgb = linear(low, c, hue);
            if (c < 0.002 || shows(rgb[0]) && shows(rgb[1]) && shows(rgb[2])) {
                return byteOf(rgb[0]) << 16 | byteOf(rgb[1]) << 8 | byteOf(rgb[2]);
            }
        }
    }

    private static boolean shows(double channel) {
        return channel > -0.004 && channel < 1.004;
    }

    private static double clamp(double channel) {
        return Math.clamp(channel, 0.0, 1.0);
    }

    private static int byteOf(double linear) {
        double v = clamp(linear);
        return (int) Math.round(255 * (v <= 0.0031308 ? 12.92 * v : 1.055 * Math.pow(v, 1 / 2.4) - 0.055));
    }

    private static double linearOf(int channel) {
        double v = channel / 255.0;
        return v <= 0.04045 ? v / 12.92 : Math.pow((v + 0.055) / 1.055, 2.4);
    }

    /** Lightness, chroma and hue in degrees of an sRGB color (OKLCH). */
    private static double[] lch(int rgb) {
        double[] lab = lab(rgb);
        return new double[] {lab[0], Math.hypot(lab[1], lab[2]), Math.toDegrees(Math.atan2(lab[2], lab[1]))};
    }

    /** An sRGB color in OKLab. */
    static double[] lab(int rgb) {
        double r = linearOf(rgb >> 16 & 0xFF);
        double g = linearOf(rgb >> 8 & 0xFF);
        double b = linearOf(rgb & 0xFF);
        double l = Math.cbrt(0.4122214708 * r + 0.5363325363 * g + 0.0514459929 * b);
        double m = Math.cbrt(0.2119034982 * r + 0.6806995451 * g + 0.1073969566 * b);
        double s = Math.cbrt(0.0883024619 * r + 0.2817188376 * g + 0.6299787005 * b);
        return new double[] {0.2104542553 * l + 0.7936177850 * m - 0.0040720468 * s,
                1.9779984951 * l - 2.4285922050 * m + 0.4505937099 * s,
                0.0259040371 * l + 0.7827717662 * m - 0.8086757660 * s};
    }

    private static double[] linear(double light, double chroma, double hue) {
        double a = chroma * Math.cos(Math.toRadians(hue));
        double b = chroma * Math.sin(Math.toRadians(hue));
        double l = Math.pow(light + 0.3963377774 * a + 0.2158037573 * b, 3);
        double m = Math.pow(light - 0.1055613458 * a - 0.0638541728 * b, 3);
        double s = Math.pow(light - 0.0894841775 * a - 1.2914855480 * b, 3);
        return new double[] {4.0767416621 * l - 3.3077115913 * m + 0.2309699292 * s,
                -1.2684380046 * l + 2.6097574011 * m - 0.3413193965 * s,
                -0.0041960863 * l - 0.7034186147 * m + 1.7076147010 * s};
    }
}
