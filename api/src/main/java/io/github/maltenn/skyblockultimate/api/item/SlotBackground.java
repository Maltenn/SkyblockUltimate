package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.ui.ColorRef;
import java.util.Objects;

/** A shape under the item. Alpha is 0..255. Mark adds an opaque recombobulation notch. */
@Experimental
public record SlotBackground(ColorRef color, int alpha, Shape shape, boolean mark) {
    public SlotBackground {
        Objects.requireNonNull(color);
        Objects.requireNonNull(shape);
        if (alpha < 0 || alpha > 255) {
            throw new IllegalArgumentException("Alpha outside 0..255");
        }
    }

    /** Geometry within the item's 16 pixel square. */
    @Experimental
    public enum Shape { SQUARE, CIRCLE, OUTLINE, FLOOR }
}
