package io.github.maltenn.skyblockultimate.platform.item;

import java.util.function.ToIntFunction;

/**
 * Fits a slot label inside its 16 px slot (#505: Auction House labels such as {@code +45%} and
 * {@code 999+} are wider than a slot and spilled into their neighbours). A label that fits keeps
 * full size; a wider one shrinks to fit, down to {@link #MIN_SCALE}; past that, characters are cut
 * from the end, so nothing is ever drawn outside the slot.
 */
record SlotTextFit(String text, float scale) {
    static final int SLOT = 16;
    static final float MIN_SCALE = 0.5f;

    static SlotTextFit of(String text, ToIntFunction<String> width) {
        int full = width.applyAsInt(text);
        if (full <= SLOT) {
            return new SlotTextFit(text, 1f);
        }
        float scale = (float) SLOT / full;
        if (scale >= MIN_SCALE) {
            return new SlotTextFit(text, scale);
        }
        String cut = text;
        while (cut.length() > 1 && width.applyAsInt(cut) * MIN_SCALE > SLOT) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return new SlotTextFit(cut, MIN_SCALE);
    }

    /** Drawn width in slot pixels. */
    float width(ToIntFunction<String> width) {
        return width.applyAsInt(text) * scale;
    }
}
