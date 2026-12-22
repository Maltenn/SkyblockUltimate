package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ContestPacePatterns {
    private ContestPacePatterns() {}

    private static final String COUNT = "(?<amount>[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)\\s*";

    /** Source: SkyHanni ScoreboardPattern.kt farming.jacobscontest and Skyblocker GardenGlowAdder.java; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("sidebar.garden.contest_title",
            "Jacob's Contest", "Jacob's Contest");

    /** Source: SkyHanni FarmingContestApi.kt sidebarcrop.colorless, ScoreboardEventJacobContest.kt
     * and Skyblocker GardenGlowAdder.java; OBSERVED. Time from examples only. */
    static final TextPattern CROP = TextPattern.of("sidebar.garden.contest_crop",
            "\\s*(?:○ +)?(?<crop>\\p{L}[\\p{L}' ]*?) +(?<time>(?:[0-9]{1,2}m)?[0-9]{1,2}s|[0-9]{1,2}m)\\s*",
            " ○ Cocoa Beans 15m14s", "○ Carrot 18m17s", "  Wheat 18m17s", " ○ Melon 0m35s");

    /** Source: no reference; UNVERIFIED. SkyHanni ScoreboardEventJacobContest.kt display sample only. */
    static final TextPattern COLLECTED = TextPattern.of("sidebar.garden.contest_collected",
            "\\s*Collected:? +" + COUNT, " Collected 8,264", "Collected 1,240,000");

    /** Source: no reference; UNVERIFIED. Constructed examples. */
    static final TextPattern BRACKET = TextPattern.of("sidebar.garden.contest_bracket",
            "\\s*(?<bracket>BRONZE|SILVER|GOLD|PLATINUM|DIAMOND) +with +" + COUNT,
            " GOLD with 1,240,000", "BRONZE with 8,264");

    /** Source: Skyblocker JacobsContestWidget.java CROP_PATTERN; OBSERVED. Constructed examples. */
    static final TextPattern TOP = TextPattern.of("tab.garden.contest_top",
            "[^\\p{L}:]*(?<crop>\\p{L}[^:]*?)(?: ◆ | +)Top +(?<top>[0-9]{1,2}(?:\\.[0-9]+)?)%",
            "○ Wheat ◆ Top 1.5%", " Wheat ◆ Top 12%", "Cocoa Beans ◆ Top 60%");

    static final List<TextPattern> ALL = List.of(TITLE, CROP, COLLECTED, BRACKET, TOP);
}
