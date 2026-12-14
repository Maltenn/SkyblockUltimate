package io.github.maltenn.skyblockultimate.api.ui;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** A width and height in GUI pixels. */
@Experimental
public record Size(float width, float height) {
    public static final Size ZERO = new Size(0, 0);

    public Size {
        if (!(width >= 0) || !(height >= 0)) {
            throw new IllegalArgumentException("invalid size " + width + "x" + height);
        }
    }
}
