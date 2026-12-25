package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Chat and stripped widget values. */
final class SprayPatterns {
    /** Source: SkyHanni GardenPlotApi.kt; OBSERVED */
    static final TextPattern SPRAYED = TextPattern.anchored("chat.garden.sprayed", "SPRAYONATOR!",
            "SPRAYONATOR! You sprayed Plot - (?<plot>.+?) with (?:(?<amount>\\d+) )?(?<material>.+)!",
            "SPRAYONATOR! You sprayed Plot - 6 with Compost!",
            "SPRAYONATOR! You sprayed Plot - 7 with 3 Plant Matter!",
            "SPRAYONATOR! You sprayed Plot - 8 with 5 Jelly!");
    /** Source: SkyHanni GardenPlotApi.kt; OBSERVED */
    static final TextPattern WASHED = TextPattern.anchored("chat.garden.spray_washed", "SPLASH!",
            "SPLASH! Your Garden was cleared of all active Sprayonator effects!",
            "SPLASH! Your Garden was cleared of all active Sprayonator effects!");
    /** Source: SkyHanni NonGodPotEffect.kt (an icon follows "YUM!"); OBSERVED */
    static final TextPattern DRANK = TextPattern.anchored("chat.garden.repellent", "YUM!",
            "YUM! .*Pests will now spawn (?<factor>\\d+)x less while you break crops for the next (?<time>[0-9dhms ]+)!",
            "YUM! \uE018 Pests will now spawn 4x less while you break crops for the next 60m!",
            "YUM! \uE018 Pests will now spawn 2x less while you break crops for the next 60m!",
            "YUM!  Pests will now spawn 4x less while you break crops for the next 60m!");
    /** Source: SkyHanni GardenPlotApi.kt; OBSERVED */
    static final TextPattern SPRAY = TextPattern.of("tab.garden.spray",
            "(?<material>[A-Za-z0-9_ ]+?)\\s*(?:\\((?<time>[0-9dhms ]+)\\))?",
            "None", "Compost (12m)", "Honey Jar (1m 3s)", "Compost (53s)",
            "Compost (1m 3s)", "Honey Jar (53s)");
    /** Source: SkyHanni EffectApi.kt; OBSERVED */
    static final TextPattern REPELLENT = TextPattern.of("tab.garden.repellent",
            "(?<tier>\\w+)(?:\\s*\\((?<time>[0-9dhms ]+)\\))?",
            "None", "MAX (12s)", "Regular (58m)", "Max (58m)");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni GardenPlotApi.kt; VERIFIED */
    static final TextPattern MENU_PLOT = TextPattern.anchored("menu.garden.plot", "Plot - ",
            "Plot - (?<plot>.+)", "Plot - 4");
    /** Source: live recording 2026-12-14, SkyHanni PestApi.kt; VERIFIED */
    static final TextPattern PLOT = TextPattern.of("sidebar.garden.plot", "Plot - (?<plot>.+?)(?: +x[0-9]+)?",
            "Plot - 12", "Plot - 22a", "Plot - 4  x1", "Plot - 3");

    private SprayPatterns() {}
}
