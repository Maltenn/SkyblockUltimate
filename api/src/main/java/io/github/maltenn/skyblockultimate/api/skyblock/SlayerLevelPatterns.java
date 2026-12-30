package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Where the game says a Slayer level, for all modules that need one. */
@Experimental
public final class SlayerLevelPatterns {
    private SlayerLevelPatterns() {}

    public static final String WORD = "(?<word>Zombie|Spider|Wolf|Enderman|Blaze|Vampire)";
    public static final String NUMBER = "(?:\\d{1,12}|\\d{1,3}(?:,\\d{3}){1,3})";
    /** On a boss in the Slayer menu. Source: recording 2026-12-17 (not committed); VERIFIED */
    public static final TextPattern MENU = TextPattern.anchored("menu.combat.slayer_line_level", " Slayer: LVL ",
            WORD + " Slayer: LVL (?<level>\\d)", "Zombie Slayer: LVL 9");
    /** Source: Skyblocker SlayerManager.java, live recording 2026-12-17; VERIFIED */
    public static final TextPattern LEVEL = TextPattern.anchored("chat.combat.slayer_level", "Slayer LVL",
            "\\s*" + WORD + " Slayer LVL (?<level>\\d) - (?:Next LVL in (?<left>" + NUMBER
                    + ") XP!|LVL MAXED OUT!)\\s*", "   Zombie Slayer LVL 7 - Next LVL in 123,456 XP!",
            "   Wolf Slayer LVL 9 - LVL MAXED OUT!");
    /** Source: Skyblocker SlayerManager.java; OBSERVED */
    public static final TextPattern UP = TextPattern.anchored("chat.combat.slayer_level_up", "LVL UP!",
            "\\s*LVL UP! \u279c " + WORD + " Slayer LVL (?<level>[1-9])\\s*", "  LVL UP! \u279c Zombie Slayer LVL 8");
}
