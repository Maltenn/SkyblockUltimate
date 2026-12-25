package io.github.maltenn.skyblockultimate.features.fishing;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Fishing Speed and its caps. The stat icon U+E00C stands before or after a number, or was cleaned away. */
final class SpeedPatterns {
    private SpeedPatterns() {}

    private static final String VALUE = "(?<value>\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d{1,9}(?:\\.\\d+)?)";
    private static final String ICON = "[^\\s\\d+-]?";

    /** Source: live recording 2026-12-14 (Stats & Equipment, Your Stats Breakdown); VERIFIED */
    static final TextPattern TOTAL = TextPattern.of("menu.fishing.speed_total",
            "\\s*(?:" + ICON + "\\s+)?Fishing Speed\\s+" + VALUE,
            " \uE00C Fishing Speed 76", "\uE00C Fishing Speed 76", "Fishing Speed 1,076.5");
    /** Source: live recording 2026-12-14 (Your Stats Breakdown); VERIFIED */
    static final TextPattern FLAT = TextPattern.of("menu.fishing.speed_flat",
            "\\s*Flat: \\+" + VALUE + ICON + "\\s*", "Flat: +76\uE00C", "Flat: +76");
    /** Source: live recording 2026-12-14 (Your Stats Breakdown); VERIFIED */
    static final TextPattern CAP = TextPattern.of("menu.fishing.speed_cap",
            "\\s*(?<place>[A-Z][A-Za-z' ]{1,40}) cap: " + VALUE + ICON + "\\s*",
            "The Hub cap: 100\uE00C", "Backwater Bayou cap: 200\uE00C", "Lotus Atoll cap: 250\uE00C",
            "Crimson Isle cap: 350\uE00C", "The Hub cap: 100");
    /** Source: live recording 2026-12-14 (Your Stats Breakdown); VERIFIED */
    static final TextPattern CAP_ELSE = TextPattern.of("menu.fishing.speed_cap_else",
            "\\s*The cap is " + VALUE + ICON + "\\s+everywhere else!",
            "The cap is 300\uE00C everywhere else!", "The cap is 300 everywhere else!");
    /** Source: SkyHanni SkyblockStat.kt (stats.tablist.no-color.fishing.speed); OBSERVED. Numbers are ours. */
    static final TextPattern TAB = TextPattern.of("tab.fishing.speed",
            "\\s*Fishing Speed:\\s*" + ICON + "\\s*" + VALUE + "\\s*",
            " Fishing Speed: \uE00C76", "Fishing Speed: \uE00C1,076", "Fishing Speed: 176");

    static final List<TextPattern> ALL = List.of(TOTAL, FLAT, CAP, CAP_ELSE, TAB);
}
