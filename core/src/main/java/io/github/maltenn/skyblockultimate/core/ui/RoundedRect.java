package io.github.maltenn.skyblockultimate.core.ui;

/**
 * Splits a rounded rectangle into plain rectangles, so a painter that can only fill rectangles
 * (the game's GUI renderer) can still draw rounded corners without a custom shader.
 *
 * <p>Each corner is cut into rows one unit high (one GUI pixel at scale 1). A row's edge is where
 * the corner circle crosses the row's middle; the pixel that the edge cuts through is drawn as a
 * one-unit rectangle with partial {@code coverage}, which the painter turns into alpha. That gives
 * cheap anti-aliasing: a radius of 4 costs about 25 rectangles, all with the same pipeline as a
 * square fill, so they batch together. Nothing is allocated.
 *
 * <p>A shader with a signed distance field (one quad, exact edges) is the later upgrade
 * (docs/ui-toolkit.md); this class stays the fallback for when that pipeline is unavailable.
 */
public final class RoundedRect {
    /** Below this radius corners are drawn square. */
    public static final float MIN_RADIUS = 0.5f;
    /** Coverage below this is not drawn at all. */
    private static final float MIN_COVERAGE = 1 / 32f;

    /** Receives the rectangles; {@code coverage} is 0 to 1, multiplied into the colour's alpha. */
    @FunctionalInterface
    public interface Sink {
        void fill(float x, float y, float width, float height, float coverage);
    }

    private RoundedRect() {
    }

    /** The radius actually used: no larger than half the shorter side. */
    public static float clampRadius(float width, float height, float radius) {
        return Math.max(0, Math.min(radius, Math.min(width, height) / 2));
    }

    /** Fills a rectangle with rounded corners. */
    public static void fill(float x, float y, float width, float height, float radius, Sink sink) {
        if (width <= 0 || height <= 0) {
            return;
        }
        float r = clampRadius(width, height, radius);
        if (r < MIN_RADIUS) {
            sink.fill(x, y, width, height, 1);
            return;
        }
        float done = 0;
        for (int row = 0; done < r; row++) {
            float rowHeight = Math.min(1, r - done);
            float inset = inset(r, done + rowHeight / 2);
            span(x, y + done, width, rowHeight, inset, width - inset, true, true, sink);
            span(x, y + height - done - rowHeight, width, rowHeight, inset, width - inset, true, true, sink);
            done += rowHeight;
        }
        if (height - 2 * r > 0) {
            sink.fill(x, y + r, width, height - 2 * r, 1);
        }
    }

    /** Draws a rounded outline {@code lineWidth} thick, inside the bounds. */
    public static void stroke(float x, float y, float width, float height, float lineWidth, float radius, Sink sink) {
        if (width <= 0 || height <= 0 || lineWidth <= 0) {
            return;
        }
        float t = Math.min(lineWidth, Math.min(width, height) / 2);
        float r = clampRadius(width, height, radius);
        if (r < MIN_RADIUS) {
            squareStroke(x, y, width, height, t, sink);
            return;
        }
        float inner = Math.max(0, r - t);
        float done = 0;
        for (int row = 0; done < r; row++) {
            float rowHeight = Math.min(1, r - done);
            float middle = done + rowHeight / 2;
            float outer = inset(r, middle);
            float top = y + done;
            float bottom = y + height - done - rowHeight;
            if (middle < t) {
                // Still inside the top (and bottom) line: the whole row is outline.
                span(x, top, width, rowHeight, outer, width - outer, true, true, sink);
                span(x, bottom, width, rowHeight, outer, width - outer, true, true, sink);
            } else {
                float in = inner > 0 && middle - t < inner ? t + inset(inner, middle - t) : t;
                in = Math.max(in, outer);
                span(x, top, width, rowHeight, outer, in, true, false, sink);
                span(x, top, width, rowHeight, width - in, width - outer, false, true, sink);
                span(x, bottom, width, rowHeight, outer, in, true, false, sink);
                span(x, bottom, width, rowHeight, width - in, width - outer, false, true, sink);
            }
            done += rowHeight;
        }
        if (t > r) {
            // A line thicker than the radius: the rest of the top and bottom lines are straight.
            sink.fill(x, y + r, width, t - r, 1);
            sink.fill(x, y + height - t, width, t - r, 1);
        }
        float sideTop = Math.max(r, t);
        float sideHeight = height - 2 * sideTop;
        if (sideHeight > 0) {
            sink.fill(x, y + sideTop, t, sideHeight, 1);
            sink.fill(x + width - t, y + sideTop, t, sideHeight, 1);
        }
    }

    private static void squareStroke(float x, float y, float width, float height, float t, Sink sink) {
        sink.fill(x, y, width, t, 1);
        sink.fill(x, y + height - t, width, t, 1);
        if (height - 2 * t > 0) {
            sink.fill(x, y + t, t, height - 2 * t, 1);
            sink.fill(x + width - t, y + t, t, height - 2 * t, 1);
        }
    }

    /** How far the corner circle of radius {@code r} is from the side, {@code fromTop} units down. */
    static float inset(float r, float fromTop) {
        float dy = r - fromTop;
        if (dy <= 0) {
            return 0;
        }
        return (float) (r - Math.sqrt(Math.max(0, r * r - dy * dy)));
    }

    /**
     * Fills [{@code from}, {@code to}) of one row, relative to {@code x}. An edge marked smooth whose
     * position is not on a whole unit gets a one-unit rectangle with partial coverage.
     */
    private static void span(float x, float y, float width, float rowHeight, float from, float to,
            boolean smoothLeft, boolean smoothRight, Sink sink) {
        if (to - from <= 0) {
            return;
        }
        float solidFrom = from;
        float solidTo = to;
        if (smoothLeft) {
            float edge = (float) Math.ceil(from - 1e-4f);
            float coverage = edge - from;
            if (coverage > MIN_COVERAGE && edge - 1 >= 0 && edge <= to) {
                sink.fill(x + edge - 1, y, 1, rowHeight, coverage);
            }
            solidFrom = Math.min(edge, to);
        }
        if (smoothRight) {
            // Mirror of the left edge, measured from the right side so both corners look alike.
            float fromRight = width - to;
            float edge = (float) Math.ceil(fromRight - 1e-4f);
            float coverage = edge - fromRight;
            float edgeX = width - edge;
            if (coverage > MIN_COVERAGE && edgeX >= solidFrom && edgeX + 1 <= width) {
                sink.fill(x + edgeX, y, 1, rowHeight, coverage);
            }
            solidTo = Math.max(solidFrom, edgeX);
        }
        if (solidTo - solidFrom > 0) {
            sink.fill(x + solidFrom, y, solidTo - solidFrom, rowHeight, 1);
        }
    }
}
