package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SackContentPatterns {
    private SackContentPatterns() {}

    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3}){1,4}|\\d{1,15})";
    static final TextPattern HUB = TextPattern.anchored("menu.sacks.hub", "Sack",
            "Sacks|Sack of Sacks", "Sacks", "Sack of Sacks");
    static final TextPattern SACK = TextPattern.anchored("menu.sacks.sack", " Sack",
            "(?<sack>\\S.+? Sack)(?: \\((?<page>[1-9]\\d?)/(?<pages>[1-9]\\d?)\\))?",
            "Fishing Sack", "Large Enchanted Agronomy Sack (2/3)");
    static final TextPattern STORED = TextPattern.anchored("menu.sacks.stored", "Stored:",
            "Stored: (?<have>" + NUMBER + ")/(?<cap>" + NUMBER + "(?:\\.\\d{1,6}(?=[kM]))?)(?<unit>[kM])?",
            "Stored: 17/2,240", "Stored: 9,865/20.1k", "Stored: 0/2.56M");
    static final TextPattern GEM_NAME = TextPattern.anchored("menu.sacks.gem_name", "Gemstone",
            "(?<gem>[A-Za-z]+) Gemstones?", "Amber Gemstones", "Jade Gemstone");
    static final TextPattern GEM_ROW = TextPattern.of("menu.sacks.gem_row",
            "(?<quality>Rough|Flawed|Fine|Flawless|Perfect): (?<have>" + NUMBER + ")(?: \\([^)]+\\))?",
            "Fine: 23", "Rough: 2,603 (2.6k)");
    static final List<TextPattern> ALL = List.of(HUB, SACK, STORED, GEM_NAME, GEM_ROW);
}
