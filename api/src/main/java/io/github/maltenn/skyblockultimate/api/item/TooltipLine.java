package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * A line a feature adds to an item's tooltip.
 *
 * @param text plain text
 * @param rgb its colour, 0xRRGGBB
 */
@Experimental
public record TooltipLine(String text, int rgb) {
    public static final int GRAY = 0xAAAAAA;
    public static final int GOLD = 0xFFAA00;
    public static final int GREEN = 0x55FF55;
    public static final int RED = 0xFF5555;
    public static final int YELLOW = 0xFFFF55;
    public static final int AQUA = 0x55FFFF;

    public TooltipLine {
        Objects.requireNonNull(text, "text");
    }
}
