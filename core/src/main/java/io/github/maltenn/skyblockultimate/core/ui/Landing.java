package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;

/**
 * An item falling into its slot (round 17, "Into the slot"): it drops from above, the slot lights up as it lands and a
 * few bits fly off. Drawn from the time since it began, so a recorded card plays it without being recorded again.
 */
public final class Landing {
    /** The whole motion; from then on the item lies in its lit slot. */
    public static final double MS = 1250;
    /** At rest. */
    public static final double DONE = Double.POSITIVE_INFINITY;
    /** When the item starts to fall, how long it falls, and from how far above. */
    static final double WAIT = 120;
    static final double FALL = 500;
    static final float HEIGHT = 36;
    private static final double LIGHT = 500;
    private static final double BITS_AT = 700;
    private static final double BITS = 550;
    private static final Easing DROP = Easing.cubicBezier(.5f, 0, .9f, .6f);
    /** Where each bit flies to, from the middle of the slot. */
    private static final int[][] BIT = {{-24, -8}, {-17, -17}, {-9, -20}, {3, -18}, {12, -20}, {21, -12}, {25, 2}, {15, 11},
            {-14, 10}, {-26, 4}};

    private Landing() {
    }

    /** Draws the slot and its item, {@code elapsed} milliseconds after the card came; {@link #DONE} for the still picture. */
    static void paint(Painter out, String item, float x, float y, float size, int rgb, double elapsed) {
        int color = 0xFF000000 | rgb;
        double landed = elapsed - WAIT - FALL;
        float slot = size + 2;
        // Inside a transform nothing here counts as the card's own edge while the card grows.
        out.pushTransform(x - 1, y - 1, 1);
        slot(out, slot, color, landed >= 0);
        double fall = (elapsed - WAIT) / FALL;
        if (fall >= 1) {
            out.item(item, 1, 1, size);
        } else if (fall > 0) {
            float left = 1 - DROP.apply((float) fall);
            out.item(item, 1, 1 - Math.round(left * HEIGHT), size, (float) Math.min(1, fall / 0.3));
        }
        lit(out, slot, color, landed, elapsed - BITS_AT);
        out.popTransform();
    }

    /** The item's own slot at 0, 0, empty or with the item in it. */
    static void slot(Painter out, float slot, int color, boolean filled) {
        out.fillRect(0, 0, slot, slot, 0, Colors.mix(color, 0xFF0B0C1D, filled ? 0.68f : 0.84f));
        out.strokeRect(-1, -1, slot + 2, slot + 2, 1, 0, 0xC00B0C1D);
        out.strokeRect(0, 0, slot, slot, 1, 0, filled ? color : Colors.withAlpha(color, 0x8C));
    }

    /** The slot at 0, 0 lights up {@code landed} milliseconds after the item came, and bits fly off. */
    static void lit(Painter out, float slot, int color, double landed, double flew) {
        float size = slot - 2;
        if (landed >= 0 && landed < LIGHT) {
            float glow = 1 - (float) (landed / LIGHT);
            out.fillRect(1, 1, size, size, 0, Colors.withAlpha(Colors.mix(color, 0xFFFFFFFF, 0.5f), Math.round(0x78 * glow * glow)));
            out.strokeRect(0, 0, slot, slot, 1, 0, Colors.withAlpha(0xFFFFFFFF, Math.round(0xE0 * glow)));
        }
        double flying = flew / BITS;
        if (flying > 0 && flying < 1) {
            float way = Easing.EASE_OUT.apply((float) flying);
            int faint = Math.round(255 * (1 - (float) (flying * flying)));
            for (int i = 0; i < BIT.length; i++) {
                float bx = Math.round(slot / 2 - 1 + BIT[i][0] * way);
                float by = Math.round(slot / 2 - 1 + BIT[i][1] * way);
                out.fillRect(bx, by, 2, 2, 0, Colors.withAlpha(i % 3 == 0 ? 0xFFFFFFFF : color, faint));
            }
        }
    }
}
