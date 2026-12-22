package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class HighlightPatterns {
    private HighlightPatterns() {}

    // Dungeon attributes ("Flaming", "Golden") are left out: they also start the names of other families.
    /** Source: Skysoft SkyBlockMobNames.kt; OBSERVED */
    static final TextPattern MODIFIER = TextPattern.of("mob.combat.name_modifier",
            "(?i)(?:Empyrean|Exalted|Runic|Venerable|Stalwart|Blessed) (?<name>.+)",
            "Empyrean King Minos");
}
