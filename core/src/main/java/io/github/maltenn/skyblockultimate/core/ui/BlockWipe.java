package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.core.ui.anim.Easing;
import java.util.Arrays;
import java.util.Locale;

/**
 * Blocks that grow over the screen from its top left corner and shrink away again (round 17, "Block wipe"). It only draws:
 * whoever uses it says when the screen is covered anyway and when it no longer is, and it follows. When it is told to
 * clear before it has covered everything, or to cover again while it clears, each block turns round where it is.
 */
public final class BlockWipe {
    public static final int COLUMNS = 16;
    public static final int ROWS = 9;
    /** Each block a step along the diagonal starts this much later. */
    static final double STEP_MS = 13;
    static final double GROW_MS = 200;
    /** One way across the whole screen. */
    public static final double MS = (COLUMNS + ROWS - 2) * STEP_MS + GROW_MS;
    private static final double NAME_AT = 220;
    private static final double NAME_IN = 150;
    private static final double NAME_OUT = 120;
    private static final double BLEND_MS = 160;
    private static final double BOUNCE_MS = 1200;
    private static final int NIGHT = 0xFF0B0C1D;
    private static final Easing GROW = Easing.cubicBezier(.2f, 1.2f, .4f, 1);
    private static final Easing SHRINK = Easing.cubicBezier(.6f, 0, .9f, .4f);
    private static final TextStyle NAME = new TextStyle(TextStyle.Weight.MEDIUM, 18);

    private final float[] from = new float[COLUMNS * ROWS];
    private boolean covering;
    private boolean active;
    /** When it turned to where it is heading now. */
    private double turned;
    /** When it began to cover a screen that was free, for the name. */
    private double began;
    private float nameLeft;
    private String name = "";
    private int color;
    private int colorBefore;
    private double coloredAt = Double.NEGATIVE_INFINITY;

    /** The screen is covered from now on: the blocks grow. */
    public void cover(double now) {
        if (active && covering) {
            return;
        }
        if (!active) {
            Arrays.fill(from, 0);
            began = now;
            nameLeft = 0;
            coloredAt = Double.NEGATIVE_INFINITY;
        } else {
            turn(now);
        }
        active = true;
        covering = true;
        turned = now;
    }

    /** The screen is free again: the blocks that are there shrink away over it. */
    public void clear(double now) {
        if (!active || !covering) {
            return;
        }
        nameLeft = nameAlpha(now);
        turn(now);
        covering = false;
        turned = now;
    }

    /** Gone at once. */
    public void stop() {
        active = false;
        covering = false;
    }

    public boolean active() {
        return active;
    }

    public boolean covering() {
        return active && covering;
    }

    /** How long the screen has been covered, in milliseconds. */
    public double covered(double now) {
        return covering() ? now - began : 0;
    }

    /** The colour and name of the place; the blocks blend over when they change on the way. */
    public void place(int rgb, String called, double now) {
        int next = 0xFF000000 | rgb;
        if (next != color) {
            colorBefore = active ? color(now) : next;
            coloredAt = now;
            color = next;
        }
        name = called.toUpperCase(Locale.ROOT);
    }

    private void turn(double now) {
        for (int row = 0; row < ROWS; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                from[row * COLUMNS + column] = Math.clamp(scale(column, row, now), 0, 1);
            }
        }
    }

    /** How large a block is, 0 to 1 and a little over on its way. */
    float scale(int column, int row, double now) {
        float start = from[row * COLUMNS + column];
        float goal = covering ? 1 : 0;
        double t = (now - turned - (column + row) * STEP_MS) / GROW_MS;
        if (t <= 0 || start == goal) {
            return start;
        }
        return t >= 1 ? goal : start + (goal - start) * (covering ? GROW : SHRINK).apply((float) t);
    }

    private int color(double now) {
        double t = (now - coloredAt) / BLEND_MS;
        return t >= 1 ? color : Colors.mix(colorBefore, color, (float) Math.max(0, t));
    }

    private float nameAlpha(double now) {
        return covering ? (float) Math.clamp((now - began - NAME_AT) / NAME_IN, nameLeft, 1)
                : nameLeft * (float) Math.clamp(1 - (now - turned) / NAME_OUT, 0, 1);
    }

    /**
     * Draws this moment over a screen of this size.
     *
     * @param base whether to lay a dark ground under the blocks: where the game shows a screen of its own anyway
     */
    public void paint(Painter out, TextMeasurer measurer, float width, float height, double now, boolean base) {
        if (active && !covering && now - turned >= MS) {
            active = false;
        }
        if (!active) {
            return;
        }
        int place = color(now);
        if (base && !(covering && now - turned >= MS)) { // whole blocks leave nothing of it to see
            out.fillRect(0, 0, width, height, 0, Colors.mix(place, NIGHT, 0.9f));
        }
        for (int row = 0; row < ROWS; row++) {
            float top = Math.round(height * row / ROWS);
            float tall = Math.round(height * (row + 1) / ROWS) - top;
            for (int column = 0; column < COLUMNS; column++) {
                float scale = scale(column, row, now);
                if (scale <= 0.01f) {
                    continue;
                }
                float left = Math.round(width * column / COLUMNS);
                float wide = Math.round(width * (column + 1) / COLUMNS) - left;
                block(out, left + wide * (1 - scale) / 2, top + tall * (1 - scale) / 2, wide * scale, tall * scale,
                        Colors.mix(place, NIGHT, 0.66f + (column * 7 + row * 13) % 5 * 0.04f));
            }
        }
        name(out, measurer, width, height, now);
    }

    private static void block(Painter out, float x, float y, float w, float h, int argb) {
        out.fillRect(x, y, w, h, 0, argb);
        if (w < 4 || h < 4) {
            return;
        }
        out.fillRect(x, y, w, 1, 0, 0x14FFFFFF);
        out.fillRect(x, y + 1, 1, h - 1, 0, 0x14FFFFFF);
        out.fillRect(x, y + h - 1, w, 1, 0, 0x55000000);
        out.fillRect(x + w - 1, y, 1, h - 1, 0, 0x55000000);
    }

    private void name(Painter out, TextMeasurer measurer, float width, float height, double now) {
        float alpha = nameAlpha(now);
        if (alpha <= 0.04f) {
            return;
        }
        out.layer();
        int white = Colors.withAlpha(0xFFFFFFFF, Math.round(alpha * 255));
        float line = measurer.lineHeight(NAME);
        float y = Math.round(height / 2 - line);
        if (!name.isEmpty()) {
            out.text(name, Math.round((width - measurer.width(name, NAME)) / 2), y, NAME, white, TextShadow.SHADOW);
        }
        float dots = name.isEmpty() ? Math.round(height / 2) : y + line + 8;
        for (int i = 0; i < 3; i++) {
            double wave = Math.sin(((now - began) / BOUNCE_MS - i * 0.12) * 2 * Math.PI);
            out.fillRect(Math.round(width / 2) - 10 + i * 8, dots - Math.round(Math.max(0, wave) * 3), 4, 4, 0, white);
        }
    }
}
