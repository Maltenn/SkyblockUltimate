package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.MenuItemPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class AnvilPatterns {
    private AnvilPatterns() {}

    /** Source: SkyHanni XPInInventories.kt (misc.xp-in-inventory.exp-levels.new), Skyblocker ItemUtilsTest.java,
     * 2026-12-14-menus.jsonl.gz ("Apply Cost: 25 Exp Levels"); OBSERVED. Group apply marks a book's own cost. */
    static final TextPattern EXP_LEVELS = MenuItemPatterns.EXP_LEVELS;
    static final List<TextPattern> ALL = List.of(EXP_LEVELS);
}
