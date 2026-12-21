package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Stats and tool lore, after formatting removal. */
public final class BreakPatterns {
    /** Source: Skyblocker BlockBreakPrediction.java; OBSERVED */
    public static final TextPattern SPEED = TextPattern.of("tab.mining.speed",
            "Mining Speed:\\s*[^\\p{L}\\d\\s]?\\s*(?<speed>\\d{1,9}|\\d{1,3}(?:,\\d{3}){1,2})\\s*[^\\p{L}\\d\\s]?",
            "Mining Speed: ⸕1,234", "Mining Speed: 1234", "Mining Speed: 8,100 ⸕",
            "Mining Speed: \uE0151234");
    /** Source: Skyblocker BlockBreakPrediction.java; OBSERVED */
    public static final TextPattern POWER = TextPattern.of("item.mining.breaking_power",
            "Breaking Power:?\\s+(?<power>\\d{1,2})", "Breaking Power 9", "Breaking Power: 7");
    public static final List<TextPattern> ALL = List.of(SPEED, POWER);

    private BreakPatterns() {}
}
