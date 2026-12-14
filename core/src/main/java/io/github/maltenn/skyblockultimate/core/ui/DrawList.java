package io.github.maltenn.skyblockultimate.core.ui;

import io.github.maltenn.skyblockultimate.api.ui.TextShadow;
import java.util.Arrays;

/**
 * Recorded draw commands, replayed into a {@link Painter} every frame without being rebuilt. This
 * is the "retained" in the retained toolkit: a HUD widget records once when its content changes
 * and replays the same list until it changes again.
 *
 * <p>Commands live in flat, growing arrays that are reused after {@link #clear()}, so recording and
 * replaying allocate nothing once the arrays have reached their working size.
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
    private static final TextShadow[] SHADOWS = TextShadow.values();

    private int[] ops = new int[16];
    private int opCount;
    private float[] floats = new float[64];
    private int floatCount;
    private int[] ints = new int[16];
    private int intCount;
    private Object[] objects = new Object[8];
    private int objectCount;

    public void clear() {
        opCount = 0;
        floatCount = 0;
        intCount = 0;
        Arrays.fill(objects, 0, objectCount, null);
        objectCount = 0;
    }

    public boolean isEmpty() {
        return opCount == 0;
    }

    /** Number of commands, for tests and the profiler. */
    public int size() {
        return opCount;
    }

    public void fillRect(float x, float y, float w, float h, float radius, int argb) {
        if ((argb >>> 24) == 0 || w <= 0 || h <= 0) {
            return;
        }
        op(FILL);
        f(x, y, w, h);
        f(radius);
        i(argb);
    }

    public void strokeRect(float x, float y, float w, float h, float lineWidth, float radius, int argb) {
        if ((argb >>> 24) == 0 || lineWidth <= 0 || w <= 0 || h <= 0) {
            return;
        }
        op(STROKE);
        f(x, y, w, h);
        f(lineWidth);
        f(radius);
        i(argb);
    }

    public void text(String text, float x, float y, float scale, int argb, boolean bold, TextShadow shadow) {
        if (text.isEmpty() || (argb >>> 24) == 0) {
            return;
        }
        op(TEXT);
        f(x, y, scale);
        i(argb);
        i((bold ? 1 : 0) | shadow.ordinal() << 1);
        o(text);
    }

    public void item(String itemId, float x, float y, float size) {
        op(ITEM);
        f(x, y, size);
        o(itemId);
    }

    public void pushClip(float x, float y, float w, float h) {
        op(CLIP);
        f(x, y, w, h);
    }

    public void popClip() {
        op(UNCLIP);
    }

    public void pushTransform(float tx, float ty, float scale) {
        op(TRANSFORM);
        f(tx, ty, scale);
    }

    public void popTransform() {
        op(UNTRANSFORM);
    }

    /** Appends every command of another list. */
    public void append(DrawList other) {
        other.replay(new Painter() {
            @Override
            public void fillRect(float x, float y, float w, float h, float r, int argb) {
                DrawList.this.fillRect(x, y, w, h, r, argb);
            }

            @Override
            public void strokeRect(float x, float y, float w, float h, float lw, float r, int argb) {
                DrawList.this.strokeRect(x, y, w, h, lw, r, argb);
            }

            @Override
            public void text(String t, float x, float y, float s, int argb, boolean bold, TextShadow sh) {
                DrawList.this.text(t, x, y, s, argb, bold, sh);
            }

            @Override
            public void item(String id, float x, float y, float size) {
                DrawList.this.item(id, x, y, size);
            }

            @Override
            public void pushClip(float x, float y, float w, float h) {
                DrawList.this.pushClip(x, y, w, h);
            }

            @Override
            public void popClip() {
                DrawList.this.popClip();
            }

            @Override
            public void pushTransform(float tx, float ty, float scale) {
                DrawList.this.pushTransform(tx, ty, scale);
            }

            @Override
            public void popTransform() {
                DrawList.this.popTransform();
            }
        });
    }

    /** Sends every command to the painter, in order. */
    public void replay(Painter painter) {
        int fi = 0;
        int ii = 0;
        int oi = 0;
        for (int n = 0; n < opCount; n++) {
            switch (ops[n]) {
                case FILL -> {
                    painter.fillRect(floats[fi], floats[fi + 1], floats[fi + 2], floats[fi + 3], floats[fi + 4], ints[ii]);
                    fi += 5;
                    ii += 1;
                }
                case STROKE -> {
                    painter.strokeRect(floats[fi], floats[fi + 1], floats[fi + 2], floats[fi + 3], floats[fi + 4],
                            floats[fi + 5], ints[ii]);
                    fi += 6;
                    ii += 1;
                }
                case TEXT -> {
                    int flags = ints[ii + 1];
                    painter.text((String) objects[oi], floats[fi], floats[fi + 1], floats[fi + 2], ints[ii],
                            (flags & 1) != 0, SHADOWS[flags >> 1]);
                    fi += 3;
                    ii += 2;
                    oi += 1;
                }
                case ITEM -> {
                    painter.item((String) objects[oi], floats[fi], floats[fi + 1], floats[fi + 2]);
                    fi += 3;
                    oi += 1;
                }
                case CLIP -> {
                    painter.pushClip(floats[fi], floats[fi + 1], floats[fi + 2], floats[fi + 3]);
                    fi += 4;
                }
                case UNCLIP -> painter.popClip();
                case TRANSFORM -> {
                    painter.pushTransform(floats[fi], floats[fi + 1], floats[fi + 2]);
                    fi += 3;
                }
                case UNTRANSFORM -> painter.popTransform();
                default -> throw new IllegalStateException("corrupt draw list");
            }
        }
    }

    private void op(int op) {
        if (opCount == ops.length) {
            ops = Arrays.copyOf(ops, opCount * 2);
        }
        ops[opCount++] = op;
    }

    private void f(float a) {
        if (floatCount == floats.length) {
            floats = Arrays.copyOf(floats, floatCount * 2);
        }
        floats[floatCount++] = a;
    }

    private void f(float a, float b, float c) {
        f(a);
        f(b);
        f(c);
    }

    private void f(float a, float b, float c, float d) {
        f(a, b, c);
        f(d);
    }

    private void i(int a) {
        if (intCount == ints.length) {
            ints = Arrays.copyOf(ints, intCount * 2);
        }
        ints[intCount++] = a;
    }

    private void o(Object a) {
        if (objectCount == objects.length) {
            objects = Arrays.copyOf(objects, objectCount * 2);
        }
        objects[objectCount++] = a;
    }
}
