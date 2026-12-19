package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import java.util.Objects;

/**
 * A single run of lore text in 0xRRGGBB. The role tells our tooltip card what the run is, so it can
 * lay enchantments out as a list and animate maxed ones; the game's own tooltip ignores it.
 */
@Experimental
public record LoreSpan(String text, int rgb, boolean bold, Role role) {
    /** What a run of lore is. Separators between enchantments are {@link #TEXT}. */
    @Experimental
    public enum Role {
        TEXT,
        /** An enchantment below its highest level, with its level: {@code Cleave V}. */
        ENCHANT,
        /** An enchantment at its highest level. */
        ENCHANT_MAX,
        /** The ultimate enchantment. */
        ENCHANT_ULTIMATE,
        /** The counter of a levelling enchantment, such as {@code 4,481}. */
        ENCHANT_COUNT
    }

    public LoreSpan {
        Objects.requireNonNull(text);
        Objects.requireNonNull(role);
    }

    public LoreSpan(String text, int rgb, boolean bold) {
        this(text, rgb, bold, Role.TEXT);
    }
}
