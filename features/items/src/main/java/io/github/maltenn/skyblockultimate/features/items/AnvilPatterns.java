package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class AnvilPatterns {
    private AnvilPatterns() {}

    /** Source: SkyHanni XPInInventories.kt (misc.xp-in-inventory.exp-levels.new), Skyblocker ItemUtilsTest.java; OBSERVED */
    static final TextPattern EXP_LEVELS = TextPattern.of("lore.items.exp_levels",
            "(?:(?:Apply Cost|Starting cost): )?(?<levels>[0-9][0-9,]*) (?:Exp|XP) Levels",
            "0 Exp Levels", "10 XP Levels", "Starting cost: 350 XP Levels", "Apply Cost: 140 Exp Levels");
    static final List<TextPattern> ALL = List.of(EXP_LEVELS);
}
