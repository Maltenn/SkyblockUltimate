package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import io.github.maltenn.skyblockultimate.api.ui.WornPiece;
import java.util.Arrays;
import java.util.List;

/**
 * Recorded draw commands, replayed into a {@link Painter} every frame without being rebuilt. This
 * is the "retained" in the retained toolkit: a HUD widget records once when its content changes
 * and replays the same list until it changes again.
 *
 * <p>Commands live in flat, growing arrays that are reused after {@link #clear()}, so recording and
 * replaying allocate nothing once the arrays have reached their working size. A
 * {@link #driftGradient} is recorded as one operation and evaluated on replay with the painter's
 * {@link Painter#ambientDrift()}, so the ambient colour moves without rebuilding the list
 * (design-language.md section 7.1).
 */
public final class DrawList implements Painter {
    private static final int FILL = 1;
    private static final int STROKE = 2;
    private static final int TEXT = 3;
    private static final int ITEM = 4;
    private static final int CLIP = 5;
    private static final int UNCLIP = 6;
    private static final int TRANSFORM = 7;
    private static final int UNTRANSFORM = 8;
    private static final int GRADIENT = 9;
    private static final int HGRADIENT = 10;
    private static final int STROKE_GRADIENT = 11;
    private static final int GRAIN = 12;
    private static final int SHADOW = 13;
    private static final int DRIFT = 14;
    private static final int LAYER = 15;
    private static final int WORN = 16;
    private static final int LANDING = 17;
    private static final int REVEAL = 18;
    /** Set on the operation that fills a meter, so {@link ListChange} can ease it. */
    private static final int GAUGE = 1 << 8;
    /** How many floats, ints and objects each operation holds, by its number. */
    private static final int[] FLOATS = {0, 5, 6, 2, 4, 4, 0, 3, 0, 6, 6, 7, 6, 7, 6, 0, 4, 3, 2};
    private static final int[] INTS = {0, 1, 1, 2, 0, 0, 0, 0, 0, 3, 3, 2, 0, 1, 2, 0, 0, 1, 0};
    private static final int[] OBJECTS = {0, 0, 0, 2, 1, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1};
    private static final TextShadow[] SHADOWS = TextShadow.values();

    private static final int[] NO_INTS = {};
    private static final float[] NO_FLOATS = {};
    private static final Object[] NO_OBJECTS = {};

    // Made with the first command: every card has three lists, and most cards of an island never show.
    private int[] ops = NO_INTS;
    private int opCount;
    private float[] floats = NO_FLOATS;
    private int floatCount;
    private int[] ints = NO_INTS;
    private int intCount;
    private Object[] objects = NO_OBJECTS;
    private int objectCount;
    private float fade = 1;
    private int mark;
    private String landing;
    private double landingMs;

    /**
     * Records everything that follows at {@code opacity} (0 to 1) of its own, until set back: for a
     * row or panel that arrives or leaves. Returns the value before, to set back.
     */
    public float fade(float opacity) {
        float before = fade;
        fade = Math.max(0, Math.min(1, opacity));
        return before;
    }

    /** A colour at the current {@link #fade}. */
    private int c(int argb) {
        return fade >= 1 ? argb : Colors.scaleAlpha(argb, fade);
    }

    public void clear() {
        fade = 1;
        mark = 0;
        landing = null;
        landingMs = 0;
        opCount = 0;
        floatCount = 0;
        intCount = 0;
        Arrays.fill(objects, 0, objectCount, null);
        objectCount = 0;
    }

    /** The next fill is how full a meter is; a change of it eases while the rest of the list snaps. */
    public void gauge() {
        mark = GAUGE;
    }

    public boolean isEmpty() {
        return opCount == 0;
    }

    /** Number of commands, for tests and the profiler. */
    public int size() {
        return opCount;
    }

    @Override
    public void fillRect(float x, float y, float w, float h, float radius, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        op(FILL);
        f(x, y, w, h);
        f(radius);
        i(c(argb));
    }

    @Override
    public void strokeRect(float x, float y, float w, float h, float lineWidth, float radius, int argb) {
        if ((argb >>> 24) == 0 || lineWidth <= 0 || w <= 0 || h <= 0) {
            return;
        }
        op(STROKE);
        f(x, y, w, h);
        f(lineWidth);
        f(radius);
        i(c(argb));
    }

    @Override
    public void text(String text, float x, float y, TextStyle style, int argb, TextShadow shadow) {
        // A line too faint to read is left out: the game draws text of a very low alpha as opaque.
        if (text.isEmpty() || (argb >>> 24) == 0 || fade < 1 && c(argb) >>> 24 < 8) {
            return;
        }
        op(TEXT);
        f(x, y);
        i(c(argb));
        i(shadow.ordinal());
        o(text);
        o(style);
    }

    @Override
    public void item(String itemId, float x, float y, float size) {
        item(itemId, x, y, size, 1);
    }

    @Override
    public void item(String itemId, float x, float y, float size, float opacity) {
        if (fade < 0.5f || opacity <= 0) {
            return; // an icon cannot be drawn half there
        }
        op(ITEM);
        f(x, y, size, opacity);
        o(itemId);
    }

    /** An item falling into its slot ({@link Landing}); lying in it when replayed without a time. */
    void landing(String itemId, float x, float y, float size, int rgb) {
        op(LANDING);
        f(x, y, size);
        i(rgb);
        o(itemId);
        landing = itemId;
        landingMs = Landing.MS;
    }

    /** A drop that is shown off ({@link Reveal}); standing still when replayed without a time. */
    void reveal(RevealPlan plan, float x, float y) {
        op(REVEAL);
        f(x, y);
        o(plan);
        landing = plan.key();
        landingMs = plan.length();
    }

    /** What lands or is shown off in this list, or null. */
    public String landing() {
        return landing;
    }

    /** How long that moves, in milliseconds. */
    public double landingMs() {
        return landingMs;
    }

    @Override
    public void worn(List<WornPiece> pieces, float x, float y, float w, float h) {
        if (fade < 0.5f) {
            return;
        }
        op(WORN);
        f(x, y, w, h);
        o(pieces);
    }

    @Override
    public void pushClip(float x, float y, float w, float h) {
        op(CLIP);
        f(x, y, w, h);
    }

    @Override
    public void popClip() {
        op(UNCLIP);
    }

    @Override
    public void layer() {
        op(LAYER);
    }

    @Override
    public void pushTransform(float tx, float ty, float scale) {
        op(TRANSFORM);
        f(tx, ty, scale);
    }

    @Override
    public void popTransform() {
        op(UNTRANSFORM);
    }

    @Override
    public void fillGradient(float x, float y, float w, float h, float radius, int top, int mid, float midStop,
            int bottom) {
        if (w <= 0 || h <= 0 || ((top | mid | bottom) >>> 24) == 0) {
            return;
        }
        op(GRADIENT);
        f(x, y, w, h);
        f(radius, midStop);
        i(c(top), c(mid), c(bottom));
    }

    @Override
    public void fillHorizontalGradient(float x, float y, float w, float h, float radius, int left, int mid,
            float midStop, int right) {
        if (w <= 0 || h <= 0 || ((left | mid | right) >>> 24) == 0) {
            return;
        }
        op(HGRADIENT);
        f(x, y, w, h);
        f(radius, midStop);
        i(c(left), c(mid), c(right));
    }

    @Override
    public void strokeGradient(float x, float y, float w, float h, float lineWidth, float radius, int top, int bottom,
            float stop) {
        if (w <= 0 || h <= 0 || lineWidth <= 0 || ((top | bottom) >>> 24) == 0) {
            return;
        }
        op(STROKE_GRADIENT);
        f(x, y, w, h);
        f(lineWidth, radius, stop);
        i(c(top));
        i(c(bottom));
    }

    @Override
    public void grain(float x, float y, float w, float h, float radius, float peakAlpha) {
        if (w <= 0 || h <= 0 || peakAlpha <= 0) {
            return;
        }
        op(GRAIN);
        f(x, y, w, h);
        f(radius, peakAlpha * fade);
    }

    @Override
    public void shadow(float x, float y, float w, float h, float radius, float spread, float offsetY, int argb) {
        if (w <= 0 || h <= 0 || spread <= 0 || (argb >>> 24) == 0) {
            return;
        }
        op(SHADOW);
        f(x, y, w, h);
        f(radius, spread, offsetY);
        i(c(argb));
    }

    @Override
    public void driftGradient(float x, float y, float w, float h, float radius, int start, int end, float amplitude) {
        if (w <= 0 || h <= 0 || ((start | end) >>> 24) == 0) {
            return;
        }
        op(DRIFT);
        f(x, y, w, h);
        f(radius, amplitude);
        i(c(start));
        i(c(end));
    }

    /** Appends every command of another list. */
    public void append(DrawList other) {
        if (other.landing != null) {
            landing = other.landing;
            landingMs = other.landingMs;
        }
        for (int n = 0; n < other.opCount; n++) {
            op(other.ops[n]);
        }
        for (int n = 0; n < other.floatCount; n++) {
            f(other.floats[n]);
        }
        for (int n = 0; n < other.intCount; n++) {
            i(other.ints[n]);
        }
        for (int n = 0; n < other.objectCount; n++) {
            o(other.objects[n]);
        }
    }

    /** Walks the texts and meters of a list for {@link ListChange}, without copying them. */
    static final class Cursor {
        private DrawList list;
        private int op;
        private int f;
        private int o;
        String text;
        boolean gauge;
        float width;

        void start(DrawList from) {
            list = from;
            op = 0;
            f = 0;
            o = 0;
        }

        void end() {
            list = null;
            text = null;
        }

        /** Moves to the next text or meter; {@code false} at the end. */
        boolean next() {
            while (op < list.opCount) {
                int code = list.ops[op++];
                int kind = code & 0xFF;
                gauge = (code & GAUGE) != 0;
                text = kind == TEXT ? (String) list.objects[o] : null;
                width = gauge ? list.floats[f + 2] : 0;
                f += FLOATS[kind];
                o += OBJECTS[kind];
                if (gauge || text != null) {
                    return true;
                }
            }
            return false;
        }
    }

    /** Sends every command to the painter, in order. */
    public void replay(Painter painter) {
        replay(painter, null, 0);
    }

    /**
     * {@link #replay(Painter)} while what changed since the list before is still settling: a new value
     * rises into its place and a meter eases to its new length.
     *
     * @param change what changed, or {@code null} for a list at rest
     * @param now UI time in milliseconds
     */
    public void replay(Painter painter, ListChange change, double now) {
        replay(painter, change, now, Landing.DONE);
    }

    /** @param landed milliseconds since what {@link #landing()} names began; {@link Landing#DONE} for the still picture */
    @SuppressWarnings("unchecked")
    public void replay(Painter painter, ListChange change, double now, double landed) {
        int texts = 0;
        int gauges = 0;
        float[] fl = floats;
        int[] in = ints;
        int fi = 0;
        int ii = 0;
        int oi = 0;
        for (int n = 0; n < opCount; n++) {
            float gauge = (ops[n] & GAUGE) == 0 ? -1
                    : change == null ? fl[fi + 2] : change.width(gauges++, fl[fi + 2], now);
            switch (ops[n] & 0xFF) {
                case FILL -> {
                    painter.fillRect(fl[fi], fl[fi + 1], gauge < 0 ? fl[fi + 2] : gauge, fl[fi + 3], fl[fi + 4], in[ii]);
                    fi += 5;
                    ii += 1;
                }
                case STROKE -> {
                    painter.strokeRect(fl[fi], fl[fi + 1], fl[fi + 2], fl[fi + 3], fl[fi + 4], fl[fi + 5], in[ii]);
                    fi += 6;
                    ii += 1;
                }
                case TEXT -> {
                    float risen = change == null ? 1 : change.risen(texts++, now);
                    painter.text((String) objects[oi], fl[fi], risen >= 1 ? fl[fi + 1] : fl[fi + 1] + change.drop(risen),
                            (TextStyle) objects[oi + 1], risen >= 1 ? in[ii] : ListChange.arriving(in[ii], risen),
                            SHADOWS[in[ii + 1]]);
                    fi += 2;
                    ii += 2;
                    oi += 2;
                }
                case ITEM -> {
                    if (fl[fi + 3] < 1) {
                        painter.item((String) objects[oi], fl[fi], fl[fi + 1], fl[fi + 2], fl[fi + 3]);
                    } else {
                        painter.item((String) objects[oi], fl[fi], fl[fi + 1], fl[fi + 2]);
                    }
                    fi += 4;
                    oi += 1;
                }
                case WORN -> {
                    painter.worn((List<WornPiece>) objects[oi], fl[fi], fl[fi + 1], fl[fi + 2], fl[fi + 3]);
                    fi += 4;
                    oi += 1;
                }
                case LANDING -> {
                    Landing.paint(painter, (String) objects[oi], fl[fi], fl[fi + 1], fl[fi + 2], in[ii], landed);
                    fi += 3;
                    ii += 1;
                    oi += 1;
                }
                case REVEAL -> {
                    Reveal.paint(painter, (RevealPlan) objects[oi], fl[fi], fl[fi + 1], landed);
                    fi += 2;
                    oi += 1;
                }
                case CLIP -> {
                    painter.pushClip(fl[fi], fl[fi + 1], fl[fi + 2], fl[fi + 3]);
                    fi += 4;
                }
                case UNCLIP -> painter.popClip();
                case LAYER -> painter.layer();
                case TRANSFORM -> {
                    painter.pushTransform(fl[fi], fl[fi + 1], fl[fi + 2]);
                    fi += 3;
                }
                case UNTRANSFORM -> painter.popTransform();
                case GRADIENT -> {
                    painter.fillGradient(fl[fi], fl[fi + 1], fl[fi + 2], fl[fi + 3], fl[fi + 4], in[ii], in[ii + 1],
                            fl[fi + 5], in[ii + 2]);
                    fi += 6;
                    ii += 3;
                }
                case HGRADIENT -> {
                    painter.fillHorizontalGradient(fl[fi], fl[fi + 1], fl[fi + 2], fl[fi + 3], fl[fi + 4], in[ii],
                            in[ii + 1], fl[fi + 5], in[ii + 2]);
                    fi += 6;
                    ii += 3;
                }
                case STROKE_GRADIENT -> {
                    painter.strokeGradient(fl[fi], fl[fi + 1], fl[fi + 2], fl[fi + 3], fl[fi + 4], fl[fi + 5], in[ii],
                            in[ii + 1], fl[fi + 6]);
                    fi += 7;
                    ii += 2;
                }
                case GRAIN -> {
                    painter.grain(fl[fi], fl[fi + 1], fl[fi + 2], fl[fi + 3], fl[fi + 4], fl[fi + 5]);
                    fi += 6;
                }
                case SHADOW -> {
                    painter.shadow(fl[fi], fl[fi + 1], fl[fi + 2], fl[fi + 3], fl[fi + 4], fl[fi + 5], fl[fi + 6],
                            in[ii]);
                    fi += 7;
                    ii += 1;
                }
                case DRIFT -> {
                    painter.driftGradient(fl[fi], fl[fi + 1], gauge < 0 ? fl[fi + 2] : gauge, fl[fi + 3], fl[fi + 4], in[ii], in[ii + 1],
                            fl[fi + 5]);
                    fi += 6;
                    ii += 2;
                }
                default -> throw new IllegalStateException("corrupt draw list");
            }
        }
    }

    private void op(int op) {
        if (opCount == ops.length) {
            ops = Arrays.copyOf(ops, Math.max(16, opCount * 2));
        }
        ops[opCount++] = op | mark;
        mark = 0;
    }

    private void f(float a) {
        if (floatCount == floats.length) {
            floats = Arrays.copyOf(floats, Math.max(64, floatCount * 2));
        }
        floats[floatCount++] = a;
    }

    private void f(float a, float b) {
        f(a);
        f(b);
    }

    private void f(float a, float b, float c) {
        f(a, b);
        f(c);
    }

    private void f(float a, float b, float c, float d) {
        f(a, b, c);
        f(d);
    }

    private void i(int a) {
        if (intCount == ints.length) {
            ints = Arrays.copyOf(ints, Math.max(16, intCount * 2));
        }
        ints[intCount++] = a;
    }

    private void i(int a, int b, int c) {
        i(a);
        i(b);
        i(c);
    }

    private void o(Object a) {
        if (objectCount == objects.length) {
            objects = Arrays.copyOf(objects, Math.max(8, objectCount * 2));
        }
        objects[objectCount++] = a;
    }
}
