package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Unverified until captured in the Garden. */
final class SprayPatterns {
    static final TextPattern SPRAYED = TextPattern.anchored("chat.garden.sprayed", "SPRAYONATOR!",
            "SPRAYONATOR! You sprayed Plot - (?<plot>.+?) with (?:(?<amount>\\d+) )?(?<material>.+)!",
            "SPRAYONATOR! You sprayed Plot - 6 with Compost!",
            "SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!");
    static final TextPattern WASHED = TextPattern.anchored("chat.garden.spray_washed", "SPLASH!",
            "SPLASH! Your Garden was cleared of all active Sprayonator effects!",
            "SPLASH! Your Garden was cleared of all active Sprayonator effects!");
    static final TextPattern DRANK = TextPattern.anchored("chat.garden.repellent", "YUM!",
            "YUM! .*Pests will now spawn (?<factor>\\d+)x less while you break crops for the next (?<time>[\\dhms ]+)!",
            "YUM! Pests will now spawn 4x less while you break crops for the next 60m!");
    static final TextPattern SPRAY = TextPattern.of("tab.garden.spray",
            "(?<material>[A-Za-z ]+?)\\s*(?:\\((?<time>[\\dhms ]+)\\))?",
            "None", "Compost (12m)", "Honey Jar (1m 3s)", "Compost (53s)");
    static final TextPattern REPELLENT = TextPattern.of("tab.garden.repellent",
            "(?<tier>\\w+)(?:\\s*\\((?<time>[\\dhms ]+)\\))?",
            "None", "MAX (12s)", "Regular (58m)", "Max (58m)");
    static final TextPattern PLOT = TextPattern.of("sidebar.garden.plot", "Plot - (?<plot>.+)", "Plot - 12");

    private SprayPatterns() {}
}
