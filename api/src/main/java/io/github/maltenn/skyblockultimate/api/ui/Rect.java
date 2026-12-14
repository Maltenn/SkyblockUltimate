package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** An axis-aligned rectangle in GUI pixels. Width and height are never negative. */
@Experimental
public record Rect(float x, float y, float width, float height) {
    public static final Rect EMPTY = new Rect(0, 0, 0, 0);

    public Rect {
        if (width < 0 || height < 0 || Float.isNaN(x) || Float.isNaN(y)) {
            throw new IllegalArgumentException("invalid rect " + x + "," + y + " " + width + "x" + height);
        }
    }

    public float right() {
        return x + width;
    }

    public float bottom() {
        return y + height;
    }

    public float centerX() {
        return x + width / 2;
    }

    public float centerY() {
        return y + height / 2;
    }

    public boolean contains(float px, float py) {
        return px >= x && py >= y && px < x + width && py < y + height;
    }

    public boolean intersects(Rect other) {
        return x < other.right() && other.x < right() && y < other.bottom() && other.y < bottom();
    }

    public Rect translate(float dx, float dy) {
        return new Rect(x + dx, y + dy, width, height);
    }

    public Rect withPosition(float nx, float ny) {
        return new Rect(nx, ny, width, height);
    }

    /** The smallest rectangle holding both. */
    public Rect union(Rect other) {
        float nx = Math.min(x, other.x);
        float ny = Math.min(y, other.y);
        return new Rect(nx, ny, Math.max(right(), other.right()) - nx, Math.max(bottom(), other.bottom()) - ny);
    }

    /** Two corners in any order. */
    public static Rect between(float x1, float y1, float x2, float y2) {
        return new Rect(Math.min(x1, x2), Math.min(y1, y2), Math.abs(x2 - x1), Math.abs(y2 - y1));
    }
}
