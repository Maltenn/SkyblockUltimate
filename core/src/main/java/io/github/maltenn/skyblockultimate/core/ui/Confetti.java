package io.github.maltenn.skyblockultimate.core.ui;

/**
 * Square confetti that is thrown up, spreads and flutters down. Where each piece is follows from its number and the time
 * alone, so nothing is kept between frames; near the edge of its area a piece is gone, so none is ever cut.
 */
public final class Confetti {
    /** How long a throw is in the air, in milliseconds. */
    public static final double MS = 1700;
    private static final float TOP_AT = 0.26f;
    private static final float SOFT = 5;
    /** How far a burst sinks. */
    private static final float SINK = 20;

    /** Where it may fly, in the painter's pixels. */
    public record Area(float left, float top, float right, float bottom) {
    }

    private Confetti() {
    }

    /** A number from 0 to 1 that looks like chance and is always the same. */
    static float chance(int number, int salt) {
        int h = number * 0x9E3779B1 ^ salt * 0x85EBCA6B;
        h = (h ^ h >>> 15) * 0xC2B2AE35;
        h ^= h >>> 13;
        return (h & 0xFFFF) / 65535f;
    }

    /**
     * One throw.
     *
     * @param elapsed milliseconds since it was thrown
     * @param reach how far the widest pieces fly to each side
     * @param lift how high the highest rise
     * @param colors the pieces' colours, the most common first
     * @param salt another number for another throw
     */
    public static void paint(Painter out, int count, double elapsed, float x, float y, float reach, float lift, Area area,
            int[] colors, int salt) {
        if (elapsed <= 0 || elapsed >= MS || colors.length == 0) {
            return;
        }
        for (int i = 0; i < count; i++) {
            float age = (float) (elapsed / (MS * (0.68 + 0.32 * chance(i, salt + 1))));
            if (age >= 1) {
                continue;
            }
            float side = (i + chance(i, salt)) / count * 2 - 1;
            float way = 1 - (1 - age) * (1 - age);
            float px = x + side * (0.45f + 0.55f * chance(i, salt + 2)) * reach * way;
            float high = lift * (0.35f + 0.65f * chance(i, salt + 3));
            float up = age / TOP_AT;
            float py = y - high * up * (2 - up);
            float size = 2 + (i * 5 + salt) % 3;
            float faint = Math.min(1, (1 - age) / 0.3f) * inside(area, px, py, size);
            if (faint <= 0.02f) {
                continue;
            }
            // It turns over as it falls: wide, narrow, wide.
            float turn = 0.3f + 0.7f * (float) Math.abs(Math.cos(elapsed * 0.004 * (0.6 + chance(i, salt + 4)) + i));
            piece(out, px, py, size, turn, Colors.scaleAlpha(color(colors, i), faint));
        }
    }

    /**
     * A burst to all sides, fast at first, then sinking.
     *
     * @param reachX how far to each side, {@code reachY} up and down; less where the area ends before
     */
    public static void burst(Painter out, int count, double elapsed, float x, float y, float reachX, float reachY, Area area,
            int[] colors, int salt) {
        if (elapsed <= 0 || elapsed >= MS || colors.length == 0) {
            return;
        }
        float up = Math.clamp(y - area.top - SOFT, 0, reachY);
        float down = Math.clamp(area.bottom - y - SINK - SOFT, 0, reachY);
        for (int i = 0; i < count; i++) {
            float age = (float) (elapsed / (MS * (0.62 + 0.38 * chance(i, salt + 1))));
            if (age >= 1) {
                continue;
            }
            double angle = i * 2.39996 + salt; // the golden angle: even all around, in no visible order
            float way = (1 - (1 - age) * (1 - age) * (1 - age)) * (0.4f + 0.6f * chance(i, salt + 2));
            float sin = (float) Math.sin(angle);
            float px = x + (float) Math.cos(angle) * reachX * way;
            float py = y + sin * (sin < 0 ? up : down) * way + SINK * age * age;
            float size = 2 + (i * 5 + salt) % 4;
            float faint = Math.min(1, (1 - age) / 0.35f) * inside(area, px, py, size);
            if (faint > 0.02f) {
                float turn = 0.35f + 0.65f * (float) Math.abs(Math.cos(elapsed * 0.004 * (0.6 + chance(i, salt + 4)) + i));
                piece(out, px, py, size, turn, Colors.scaleAlpha(color(colors, i), faint));
            }
        }
    }

    /** Pieces that hang in the air beside the middle, for a picture that stands still. */
    public static void still(Painter out, int count, float x, float reach, Area area, int[] colors) {
        for (int i = 0; i < count && colors.length > 0; i++) {
            float side = (i + chance(i, 9)) / count * 2 - 1;
            float px = Math.round(x + side * reach);
            float py = Math.round(area.top + (area.bottom - area.top) * (0.08f + 0.84f * chance(i, 3)));
            // Not on the item and its name.
            if (Math.abs(side) > 0.4f && inside(area, px, py, 4) > 0) {
                piece(out, px, py, 2 + i * 5 % 3, 1, color(colors, i));
            }
        }
    }

    private static void piece(Painter out, float x, float y, float size, float turn, int argb) {
        float wide = size * turn;
        out.fillRect(x - wide / 2, y - size / 2, wide, size, 0, argb);
        if (size >= 3 && turn > 0.55f) {
            // Light from above, as on every block of ours.
            out.fillRect(x - wide / 2, y - size / 2, wide, 1, 0, Colors.mix(argb, argb & 0xFF000000 | 0xFFFFFF, 0.45f));
        }
    }

    /** The first colour a little more often than the others; every third piece a shade lighter or darker. */
    static int color(int[] colors, int i) {
        int color = colors[i % (colors.length + 1) % colors.length];
        return switch (i / 2 % 3) {
            case 0 -> Colors.mix(color, 0xFFFFFFFF, 0.18f);
            case 1 -> Colors.mix(color, 0xFF000000, 0.1f);
            default -> color;
        };
    }

    private static float inside(Area area, float x, float y, float size) {
        float room = Math.min(Math.min(x - area.left, area.right - x), Math.min(y - area.top, area.bottom - y)) - size;
        return Math.clamp(room / SOFT, 0f, 1f);
    }
}
