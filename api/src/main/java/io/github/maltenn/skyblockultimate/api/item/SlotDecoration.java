package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * Something drawn over an item slot in a menu.
 *
 * @param text a short text in the slot's bottom right corner, like the stack count (at most 4 characters is best)
 * @param textRgb its colour, 0xRRGGBB
 * @param highlight a colour to tint the slot's background with, 0xAARRGGBB
 */
@Experimental
public record SlotDecoration(Optional<String> text, int textRgb, OptionalInt highlight) {
    public SlotDecoration {
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(highlight, "highlight");
    }

    public static SlotDecoration text(String text, int rgb) {
        return new SlotDecoration(Optional.of(text), rgb, OptionalInt.empty());
    }

    public static SlotDecoration highlight(int argb) {
        return new SlotDecoration(Optional.empty(), 0xFFFFFF, OptionalInt.of(argb));
    }
}
