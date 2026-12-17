package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;

/** A single run of lore text in 0xRRGGBB. */
@Experimental
public record LoreSpan(String text, int rgb, boolean bold) {
    public LoreSpan {
        java.util.Objects.requireNonNull(text);
    }
}
