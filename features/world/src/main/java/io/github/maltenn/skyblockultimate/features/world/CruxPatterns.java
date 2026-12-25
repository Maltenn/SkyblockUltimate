package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

public final class CruxPatterns {
    private CruxPatterns() {}

    private static final String HEAD = "(?i)\\s*(?:(?<tier>\\d+|I{1,3}|IV|VI{0,3}|IX|X|-)\\s+)?"
            + "(?<kind>[a-z]+(?: +[a-z]+)*)\\s*:\\s*";
    private static final String COUNT = "\\d+(?:,\\d{3})*";
    /** Source: SkyHanni CruxTalismanDisplay.kt; OBSERVED */
    public static final TextPattern PROGRESS = TextPattern.of("lore.rift.crux_progress",
            HEAD + "(?<current>" + COUNT + ")\\s*/\\s*(?<needed>" + COUNT + ")(?:\\s+kills)?\\s*",
            "  3 Shy: 88/100 kills", "  2 Shadow: 42/50 kills", "  - Volt: 6/10 kills",
            "IV Shadow : 17 / 90 kills", "- Volt: 0/25", "2 Scribe: 894/1,200");
    /** Source: SkyHanni CruxTalismanDisplay.kt; OBSERVED */
    public static final TextPattern MAXED = TextPattern.of("lore.rift.crux_maxed",
            HEAD + "maxed!?\\s*", "  4 Puff: MAXED", "X Shy: MAXED!", "Frozille: Maxed");
    /** Source: SkyHanni CruxTalismanDisplay.kt; OBSERVED */
    public static final TextPattern BONUS_HEADING = TextPattern.of("lore.rift.crux_bonuses",
            "(?i)\\s*total\\s+bonuses\\s*:?\\s*", "Total Bonuses:", "TOTAL BONUSES");
    /** Source: NotEnoughUpdates-REPO item names; OBSERVED */
    static final TextPattern ITEM = TextPattern.of("item.rift.crux",
            "(?i).*crux.*", "Crux Talisman", "Crux Ring");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern WORD = TextPattern.of("mob.rift.crux_word",
            "\\b[a-zA-Z]+\\b", "Shadow", "Volt");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern VOLT = TextPattern.of("mob.rift.volt", "(?i)Volt", "Volt", "VOLT");
    public static final List<TextPattern> ALL = List.of(PROGRESS, MAXED, BONUS_HEADING);
}
