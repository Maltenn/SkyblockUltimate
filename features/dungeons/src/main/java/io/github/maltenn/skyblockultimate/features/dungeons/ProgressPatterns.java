package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class ProgressPatterns {
    /**
     * Source: SkyHanni TabWidget.kt DUNGEON_SKILLS_AND_STATS reads this line of the dungeon's tab list with any skill, and
     * Skyblocker DungeonsTabPlaceholder.java has "Foraging 23: 11.4%" in it. Nobody shows it with Catacombs; UNVERIFIED
     */
    static final TextPattern SKILL = TextPattern.of("tab.dungeon.catacombs_level",
            "^Skills: Catacombs (?<level>\\d{1,2}): (?<percent>[\\d.]+)%$", "Skills: Catacombs 42: 12.3%");
    /** The Catacombs icon of the Dungeoneering menu. Source: live recording 2026-12-14; VERIFIED */
    static final TextPattern MASTERY = TextPattern.of("menu.dungeon.mastery_progress",
            "^Progress to Mastery \\d{1,2}: (?<percent>\\d{1,3}(?:\\.\\d+)?)%$", "Progress to Mastery 25: 37.3%");
    /** Source: Odin ExtraStats.kt expRegex (it renames the Catacombs one); OBSERVED */
    static final TextPattern XP = TextPattern.anchored("chat.dungeon.catacombs_xp", "Catacombs Experience",
            "^\\s*\\+(?<xp>\\d[\\d,]*(?:\\.\\d+)?)\\s?Catacombs Experience\\s?(?:\\(.+\\))?$",
            "                  +30,000 Catacombs Experience", "+1,234.5 Catacombs Experience (Bonus)");
    /** Source: Devonian MiddleClickGui.kt (menus it keeps out of); OBSERVED */
    static final TextPattern CONVERT = TextPattern.of("menu.dungeon.convert",
            "^Convert to Dungeon Item$", "Convert to Dungeon Item");

    private ProgressPatterns() {}
}
