package io.github.maltenn.skyblockultimate.core.hud.editor;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.DrawList;
import io.github.maltenn.skyblockultimate.core.ui.TextMeasurer;
import io.github.maltenn.skyblockultimate.core.ui.TextStyle;

/**
 * The HUD editor's icon glyphs (design-language.md 9.13): drawn shapes in a 10 x 10 box with a
 * 1 px stroke, so they need no font glyph the bundled Space Grotesk subset may lack and stay sharp at every
 * GUI scale. Curves are plotted as small overlapping squares half a pixel apart, which the painter
 * rasterises at the screen's own pixel size.
 */
public final class Glyphs {
    /** The glyph box, in GUI pixels. */
    public static final float SIZE = 10;
    private static final float STROKE = 1;
    private static final float STEP = 0.25f;

    private Glyphs() {
    }

    /** A curved arrow back: undo. {@code mirror} turns it into redo. */
    public static void undo(DrawList out, float x, float y, int argb, boolean mirror) {
        // An arrow head pointing left, a stem to the right, a half turn down and a short tail back.
        Pen p = new Pen(out, x, y, argb, mirror);
        p.line(3.6f, 6.2f, 1.2f, 3.8f);
        p.line(1.2f, 3.8f, 3.6f, 1.4f);
        p.line(1.2f, 3.8f, 6.0f, 3.8f);
        p.arc(6.0f, 6.0f, 2.2f, -90, 90);
        p.line(6.0f, 8.2f, 3.8f, 8.2f);
    }

    /** A padlock, closed or open. */
    public static void lock(DrawList out, float x, float y, int argb, boolean locked) {
        Pen p = new Pen(out, x, y, argb, false);
        out.fillRect(x + 1.5f, y + 4.5f, 7, 5, 1.2f, argb);
        if (locked) {
            p.arc(5, 4.2f, 2.3f, 180, 360);
            p.line(2.7f, 4.2f, 2.7f, 5);
            p.line(7.3f, 4.2f, 7.3f, 5);
        } else {
            p.arc(5, 2.9f, 2.3f, 180, 360);
            p.line(2.7f, 2.9f, 2.7f, 5);
        }
    }

    /** An eye, crossed out when the card is hidden. */
    public static void eye(DrawList out, float x, float y, int argb, boolean hidden) {
        Pen p = new Pen(out, x, y, argb, false);
        int steps = 40;
        for (int i = 0; i <= steps; i++) {
            float t = (float) i / steps;
            float lift = 3.1f * (float) Math.sin(Math.PI * t);
            float px = 0.6f + 8.8f * t;
            p.dot(px, 5 - lift);
            p.dot(px, 5 + lift);
        }
        out.fillRect(x + 3.5f, y + 3.5f, 3, 3, 1.5f, argb);
        if (hidden) {
            p.line(1.2f, 1.2f, 8.8f, 8.8f);
        }
    }

    /**
     * Show: a ring, filled at its centre when the card always shows; a dashed ring when it shows
     * only while active (it fades out when idle).
     */
    public static void show(DrawList out, float x, float y, int argb, boolean always) {
        Pen p = new Pen(out, x, y, argb, false);
        if (always) {
            p.arc(5, 5, 3.6f, 0, 360);
            out.fillRect(x + 3.5f, y + 3.5f, 3, 3, 1.5f, argb);
        } else {
            for (int a = 0; a < 360; a += 60) {
                p.arc(5, 5, 3.6f, a, a + 35);
            }
        }
    }

    /** A minus sign. */
    public static void minus(DrawList out, float x, float y, int argb) {
        out.fillRect(x + 2, y + 4.5f, 6, 1, 0, argb);
    }

    /** A plus sign. */
    public static void plus(DrawList out, float x, float y, int argb) {
        out.fillRect(x + 2, y + 4.5f, 6, 1, 0, argb);
        out.fillRect(x + 4.5f, y + 2, 1, 6, 0, argb);
    }

    /** A question mark in a ring: the shortcut sheet. */
    public static void help(DrawList out, float x, float y, int argb, TextMeasurer measurer) {
        out.strokeRect(x, y, SIZE, SIZE, STROKE, SIZE / 2, argb);
        TextStyle style = TextStyle.CHIP;
        float w = measurer.width("?", style);
        out.text("?", x + (SIZE - w) / 2, y + (SIZE - measurer.lineHeight(style)) / 2 + 0.5f, style, argb,
                TextShadow.NONE);
    }

    /** Plots strokes in a glyph box, mirrored left to right when asked. */
    private record Pen(DrawList out, float x, float y, int argb, boolean mirror) {
        void dot(float gx, float gy) {
            float px = mirror ? SIZE - gx : gx;
            out.fillRect(x + px - STROKE / 2, y + gy - STROKE / 2, STROKE, STROKE, 0, argb);
        }

        void line(float x0, float y0, float x1, float y1) {
            float len = (float) Math.hypot(x1 - x0, y1 - y0);
            int n = Math.max(1, (int) Math.ceil(len / STEP));
            for (int i = 0; i <= n; i++) {
                float t = (float) i / n;
                dot(x0 + (x1 - x0) * t, y0 + (y1 - y0) * t);
            }
        }

        /** An arc around (cx, cy), from {@code from} to {@code to} degrees (0 is right, 90 is down). */
        void arc(float cx, float cy, float r, float from, float to) {
            float len = (float) Math.toRadians(to - from) * r;
            int n = Math.max(2, (int) Math.ceil(Math.abs(len) / STEP));
            for (int i = 0; i <= n; i++) {
                double a = Math.toRadians(from + (to - from) * i / n);
                dot(cx + r * (float) Math.cos(a), cy + r * (float) Math.sin(a));
            }
        }
    }
}
