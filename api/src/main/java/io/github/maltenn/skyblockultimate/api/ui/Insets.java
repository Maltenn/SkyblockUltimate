package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** Space inside a box's edges, in GUI pixels. */
@Experimental
public record Insets(float left, float top, float right, float bottom) {
    public static final Insets NONE = new Insets(0, 0, 0, 0);

    public static Insets all(float value) {
        return new Insets(value, value, value, value);
    }

    public static Insets symmetric(float horizontal, float vertical) {
        return new Insets(horizontal, vertical, horizontal, vertical);
    }

    public float horizontal() {
        return left + right;
    }

    public float vertical() {
        return top + bottom;
    }
}
