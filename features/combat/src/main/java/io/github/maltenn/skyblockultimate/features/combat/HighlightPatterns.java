package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class HighlightPatterns {
    private HighlightPatterns() {}

    /** Source: Skysoft SkyBlockMobNames.kt; OBSERVED */
    static final TextPattern MODIFIER = TextPattern.of("mob.combat.name_modifier",
            "(?i)(?:Empyrean|Exalted|Runic|Venerable|Stalwart|Blessed) (?<name>.+)",
            "Empyrean King Minos");

    /**
     * What a dungeon mob can have before its name. Flaming Spider and Flaming Worm are families of their own, and
     * other words ("Golden") start too many names. Source: live recording 2026-12-29 (F5); VERIFIED
     */
    static final TextPattern ATTRIBUTE = TextPattern.of("mob.combat.dungeon_attribute",
            "(?!Flaming (?:Spider|Worm)$)(?:Flaming|Fortified|Healing|Healthy|Speedy|Stormy) (?<name>.+)",
            "Healthy Crypt Dreadlord", "Flaming Zombie Soldier", "Speedy Skeleton Master", "Stormy Bonzo");
}
