package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** No reference mod reads this menu. Every example is from our live recording 2026-12-14-menus. */
final class AdventPatterns {
    static final TextPattern TITLE = TextPattern.of("menu.advent.title", "SkyBlock Advent Calendar (?<year>\\d{4})",
            "SkyBlock Advent Calendar 2026");
    static final TextPattern DAY = TextPattern.of("menu.advent.day", "December (?<day>\\d{1,2})(?:st|nd|rd|th)",
            "December 1st", "December 2nd", "December 3rd", "December 14th");
    static final TextPattern GIFT = TextPattern.of("lore.advent.gift", " *\\d(?:st|nd|rd|th) Gift (?<state>[✔✖])",
            " 1st Gift ✔", " 2nd Gift ✖", " 3rd Gift ✖");
    static final TextPattern OPEN = TextPattern.of("lore.advent.open", "Click to open!", "Click to open!");

    static final List<TextPattern> ALL = List.of(TITLE, DAY, GIFT, OPEN);

    private AdventPatterns() {}
}
