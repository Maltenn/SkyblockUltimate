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
 * @param corner a second, smaller text in the top left corner (at most 3 characters is best); left out when
 *               the slot holds a stack, because the main text then needs that corner
 * @param cornerRgb its colour, 0xRRGGBB
 * @param small whether the text is drawn at half its size, so that the item under it stays readable
 */
@Experimental
public record SlotDecoration(Optional<String> text, int textRgb, OptionalInt highlight,
                             Optional<String> corner, int cornerRgb, OptionalInt outline, boolean small) {
    public SlotDecoration(Optional<String> text, int textRgb, OptionalInt highlight,
                          Optional<String> corner, int cornerRgb, OptionalInt outline) {
        this(text, textRgb, highlight, corner, cornerRgb, outline, false);
    }

    public SlotDecoration(Optional<String> text, int textRgb, OptionalInt highlight,
                          Optional<String> corner, int cornerRgb) {
        this(text, textRgb, highlight, corner, cornerRgb, OptionalInt.empty());
    }

    /** An independent border that leaves item text and counts visible. */
    public static SlotDecoration outline(int argb) {
        return new SlotDecoration(Optional.empty(), 0, OptionalInt.empty(), Optional.empty(), 0, OptionalInt.of(argb));
    }

    public SlotDecoration {
        Objects.requireNonNull(outline);
        Objects.requireNonNull(text, "text");
        Objects.requireNonNull(highlight, "highlight");
        Objects.requireNonNull(corner, "corner");
    }

    public SlotDecoration(Optional<String> text, int textRgb, OptionalInt highlight) {
        this(text, textRgb, highlight, Optional.empty(), 0xFFFFFF);
    }

    /** Only the second corner. Overlays asked later may still add the text and the tint. */
    public static SlotDecoration corner(String corner, int rgb) {
        return new SlotDecoration(Optional.empty(), 0xFFFFFF, OptionalInt.empty(), Optional.of(corner), rgb);
    }

    public SlotDecoration withCorner(String corner, int rgb) {
        return new SlotDecoration(text, textRgb, highlight, Optional.of(corner), rgb, outline, small);
    }

    /** Whether the second corner is all there is. */
    public boolean cornerOnly() {
        return corner.isPresent() && text.isEmpty() && highlight.isEmpty() && outline.isEmpty();
    }

    public static SlotDecoration text(String text, int rgb) {
        return new SlotDecoration(Optional.of(text), rgb, OptionalInt.empty());
    }

    /** A text at half size, for a number that matters less than the picture under it. */
    public static SlotDecoration small(String text, int rgb) {
        return new SlotDecoration(Optional.of(text), rgb, OptionalInt.empty(), Optional.empty(), 0xFFFFFF,
                OptionalInt.empty(), true);
    }

    public static SlotDecoration highlight(int argb) {
        return new SlotDecoration(Optional.empty(), 0xFFFFFF, OptionalInt.of(argb));
    }
}
