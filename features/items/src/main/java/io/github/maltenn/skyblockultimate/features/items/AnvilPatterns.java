package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class AnvilPatterns {
    private AnvilPatterns() {}

    /** Source: SkyHanni XPInInventories.kt (misc.xp-in-inventory.exp-levels.new), Skyblocker ItemUtilsTest.java,
     * 2026-12-14-menus.jsonl.gz ("Apply Cost: 25 Exp Levels"); OBSERVED. Group apply marks a book's own cost. */
    static final TextPattern EXP_LEVELS = TextPattern.of("lore.items.exp_levels",
            "(?:(?<apply>Apply Cost: )|Starting cost: )?(?<levels>[0-9][0-9,]*) (?:Exp|XP) Levels",
            "0 Exp Levels", "10 XP Levels", "Starting cost: 350 XP Levels", "Apply Cost: 140 Exp Levels",
            "Apply Cost: 25 Exp Levels", "Apply Cost: 200 Exp Levels");
    static final List<TextPattern> ALL = List.of(EXP_LEVELS);
}
