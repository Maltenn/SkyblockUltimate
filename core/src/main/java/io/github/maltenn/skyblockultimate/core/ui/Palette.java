package io.github.maltenn.skyblockultimate.core.ui;

import java.util.Arrays;

/** Picks the few colours that make up a small picture, for confetti in the colours of an item. Pure arithmetic. */
public final class Palette {
    public static final int[] NONE = {};
    /** The most colours worth telling apart in flying pixels. */
    public static final int MOST = 5;
    private static final int DARK = 48;
    private static final double APART = 95;
    /** A colour needs this share of the picture's visible pixels. */
    private static final double SHARE = 0.03;

    private Palette() {
    }

    /**
     * The colours that stand out, strongest first, all opaque. See-through and nearly black pixels (outlines) do not
     * count; a picture of nothing else has no colours.
     */
    public static int[] of(int[] argb) {
        // Four bits a channel: near shades fall together, and their mean is the colour.
        int[] count = new int[4096];
        long[] red = new long[4096];
        long[] green = new long[4096];
        long[] blue = new long[4096];
        int seen = 0;
        for (int pixel : argb) {
            int r = pixel >> 16 & 0xFF;
            int g = pixel >> 8 & 0xFF;
            int b = pixel & 0xFF;
            if (pixel >>> 24 < 128 || Math.max(r, Math.max(g, b)) < DARK) {
                continue;
            }
            int bucket = r >> 4 << 8 | g >> 4 << 4 | b >> 4;
            count[bucket]++;
            red[bucket] += r;
            green[bucket] += g;
            blue[bucket] += b;
            seen++;
        }
        int[] found = new int[MOST];
        int size = 0;
        while (size < MOST) {
            double best = 0;
            int color = 0;
            for (int bucket = 0; bucket < count.length; bucket++) {
                if (count[bucket] == 0) {
                    continue;
                }
                double near = near(count, bucket);
                int mean = 0xFF000000 | (int) (red[bucket] / count[bucket]) << 16
                        | (int) (green[bucket] / count[bucket]) << 8 | (int) (blue[bucket] / count[bucket]);
                // A blade's few red pixels say more than its many grey ones.
                double weight = near * (0.4 + 1.2 * saturation(mean));
                if (weight > best && near >= SHARE * seen && apart(mean, found, size)) {
                    best = weight;
                    color = mean;
                }
            }
            if (best == 0) {
                break;
            }
            found[size++] = color;
        }
        return size == 0 ? NONE : Arrays.copyOf(found, size);
    }

    /** The pixels of a bucket and half of those one step away, so a shaded area counts as one. */
    private static double near(int[] count, int bucket) {
        double sum = count[bucket];
        for (int shift = 0; shift <= 8; shift += 4) {
            int part = bucket >> shift & 0xF;
            if (part > 0) {
                sum += 0.5 * count[bucket - (1 << shift)];
            }
            if (part < 15) {
                sum += 0.5 * count[bucket + (1 << shift)];
            }
        }
        return sum;
    }

    private static double saturation(int color) {
        int r = color >> 16 & 0xFF;
        int g = color >> 8 & 0xFF;
        int b = color & 0xFF;
        int most = Math.max(r, Math.max(g, b));
        return (most - Math.min(r, Math.min(g, b))) / (double) most;
    }

    private static boolean apart(int color, int[] found, int size) {
        for (int i = 0; i < size; i++) {
            if (distance(color, found[i]) < APART) {
                return false;
            }
        }
        return true;
    }

    /** About as far as the eye sees them apart: 0 to 765. */
    static double distance(int a, int b) {
        double mean = ((a >> 16 & 0xFF) + (b >> 16 & 0xFF)) / 2.0;
        int r = (a >> 16 & 0xFF) - (b >> 16 & 0xFF);
        int g = (a >> 8 & 0xFF) - (b >> 8 & 0xFF);
        int l = (a & 0xFF) - (b & 0xFF);
        return Math.sqrt((2 + mean / 256) * r * r + 4 * g * g + (2 + (255 - mean) / 256) * l * l);
    }

    /** Every pixel times {@code tint}, as the game colours grey leather. */
    public static int[] tinted(int[] argb, int tint) {
        int[] out = new int[argb.length];
        for (int i = 0; i < argb.length; i++) {
            int p = argb[i];
            out[i] = p & 0xFF000000 | (p >> 16 & 0xFF) * (tint >> 16 & 0xFF) / 255 << 16
                    | (p >> 8 & 0xFF) * (tint >> 8 & 0xFF) / 255 << 8 | (p & 0xFF) * (tint & 0xFF) / 255;
        }
        return out;
    }
}
