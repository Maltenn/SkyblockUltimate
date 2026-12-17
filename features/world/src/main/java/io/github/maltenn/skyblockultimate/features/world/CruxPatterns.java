package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Plain accessory lore, pending a Rift recording. */
public final class CruxPatterns {
    private CruxPatterns() {}

    private static final String HEAD = "(?i)\\s*(?:(?<tier>\\d+|I{1,3}|IV|VI{0,3}|IX|X|-)\\s+)?"
            + "(?<kind>[a-z]+(?: +[a-z]+)*)\\s*:\\s*";
    private static final String COUNT = "\\d+(?:,\\d{3})*";
    public static final TextPattern PROGRESS = TextPattern.of("lore.rift.crux_progress",
            HEAD + "(?<current>" + COUNT + ")\\s*/\\s*(?<needed>" + COUNT + ")(?:\\s+kills)?\\s*",
            "IV Shadow : 17 / 90 kills", "- Volt: 0/25", "2 Scribe: 894/1,200");
    public static final TextPattern MAXED = TextPattern.of("lore.rift.crux_maxed",
            HEAD + "maxed!?\\s*", "X Shy: MAXED!", "Frozille: Maxed");
    public static final TextPattern BONUS_HEADING = TextPattern.of("lore.rift.crux_bonuses",
            "(?i)\\s*total\\s+bonuses\\s*:?\\s*", "Total Bonuses:", "TOTAL BONUSES");
    public static final List<TextPattern> ALL = List.of(PROGRESS, MAXED, BONUS_HEADING);
}
