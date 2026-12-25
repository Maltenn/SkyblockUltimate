package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.Optional;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Observed on tab. Menu lore still needs a recording. */
final class PityLine {
    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)";
    /** Source: SkyHanni MineshaftPityDisplay.kt, SkyOcean PityMessage.kt; OBSERVED */
    static final TextPattern LINE = TextPattern.of("tab.mining.mineshaft_pity",
            "(?i)\\s*Glacite Mineshafts\\s*:?\\s*(?<current>" + NUMBER + ")\\s*/\\s*(?<max>" + NUMBER + ")\\s*",
            " Glacite Mineshafts: 124/2,000", "Glacite Mineshafts: 640/2,000", "  Glacite Mineshafts: 1,999/2,000");

    record Reading(long current, long max) {}

    static Optional<Reading> parse(String line) {
        var match = LINE.compiled().matcher(line.indexOf('§') < 0 ? line : MiningPatterns.COLOR.compiled().matcher(line).replaceAll(""));
        if (!match.matches()) return Optional.empty();
        try {
            long current = Long.parseLong(match.group("current").replace(",", ""));
            long max = Long.parseLong(match.group("max").replace(",", ""));
            if (max > 0 && current <= max) return Optional.of(new Reading(current, max));
        } catch (NumberFormatException ignored) {
            // Out of range.
        }
        return Optional.empty();
    }
}
