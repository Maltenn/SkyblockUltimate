package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;
import java.util.OptionalInt;

final class MilestonePatterns {
    private static final String CLASS = "(?<class>(?i:Archer|Berserk|Healer|Mage|Tank))";
    private static final String AMOUNT = "(?<amount>\\d+(?:,\\d{3})*(?:\\.\\d+)?[kKmMbB]?)";
    private static final String RECORD = AMOUNT + "\\s*(?<record>\\(NEW RECORD!\\))?\\s*$";

    /**
     * Source: SkyHanni DungeonMilestonesDisplay.kt dungeon.milestone.colorless; OBSERVED. It takes any text after
     * "so far!". The Healer line and "this run!" are from a wiki: no reference.
     */
    static final TextPattern LINE = TextPattern.of("chat.dungeon.class_milestone",
            "^\\s*" + CLASS + " Milestone (?<step>[❶-❾①-⑨1-9\\p{Co}]): You have "
                    + "(?<verb>dealt|healed|tanked and dealt)\\s*" + AMOUNT
                    + "\\s+[^!]+ (?:this run!|so far!(?:\\s+(?:(?<time>(?:\\d+h )?(?:\\d+m )?\\d+s)|\\S.*))?)\\s*$",
            "Mage Milestone ❷: You have dealt 300,000 Total Damage so far! 07s",
            "Tank Milestone ❷: You have tanked and dealt 180,000 Total Damage so far! 16s",
            "Healer Milestone ①: You have healed 500 total damage this run!");
    /**
     * The number comes 5 to 20 ticks after the chat line. Source: Skyblocker DungeonsTabPlaceholder.java and
     * DungeonDeathWidget.java, live recording 2026-12-29; OBSERVED
     */
    static final TextPattern TAB = TextPattern.of("tab.dungeon.milestone",
            "^\\s*Your Milestone: +(?<value>\\S.{0,31}?)\\s*$", "Your Milestone: ?", " Your Milestone: ?  ",
            " Your Milestone: ☠⓿", " Your Milestone: ☠❺");
    /** Source: Skyblocker DungeonsTabPlaceholder.java and DungeonDeathWidget.java; OBSERVED */
    static final TextPattern DAMAGE = TextPattern.of("tab.dungeon.team_damage",
            "^\\s*Team Damage Dealt: " + AMOUNT + "❤?\\s*$",
            "Team Damage Dealt: 0❤", " Team Damage Dealt: 0", "Team Damage Dealt: 1.2M❤",
            "Team Damage Dealt: 1,234,567❤");
    /** Source: Skyblocker DungeonsTabPlaceholder.java and DungeonDeathWidget.java; OBSERVED */
    static final TextPattern HEALING = TextPattern.of("tab.dungeon.team_healing",
            "^\\s*Team Healing Done: " + AMOUNT + "❤?\\s*$", "Team Healing Done: 0❤", "Team Healing Done: 12.5k");
    /** Source: Odin ExtraStats.kt damageRegex; OBSERVED. Minimal matching examples, no literals in Odin. */
    static final TextPattern OWN_DAMAGE = TextPattern.of("chat.dungeon.summary_damage",
            "^\\s*Total Damage as " + CLASS + ": " + RECORD,
            "Total Damage as Mage: 1,234,567", "   Total Damage as Berserk: 9,876,543 (NEW RECORD!)");
    /** Source: Odin ExtraStats.kt healRegex; OBSERVED. Minimal matching examples, no literals in Odin. */
    static final TextPattern OWN_HEALING = TextPattern.of("chat.dungeon.summary_healing",
            "^\\s*Ally Healing: " + RECORD, "Ally Healing: 45,210", "  Ally Healing: 1,234 (NEW RECORD!)");
    /** Source: Odin ExtraStats.kt cancel list; OBSERVED */
    static final TextPattern NONE = TextPattern.of("chat.dungeon.no_milestone",
            "^\\s*\\+0 Experience \\(No Class Milestone Reached\\)\\s*$",
            "+0 Experience (No Class Milestone Reached)", "    +0 Experience (No Class Milestone Reached)");
    static final List<TextPattern> ALL = List.of(LINE, TAB, DAMAGE, HEALING, OWN_DAMAGE, OWN_HEALING, NONE);

    static OptionalInt step(String glyph) {
        if (glyph != null && glyph.length() == 1) {
            for (char first : new char[]{'❶', '①', '1'}) {
                int offset = glyph.charAt(0) - first;
                if (offset >= 0 && offset < 9) return OptionalInt.of(offset + 1);
            }
        }
        return OptionalInt.empty();
    }

    private MilestonePatterns() {}
}
