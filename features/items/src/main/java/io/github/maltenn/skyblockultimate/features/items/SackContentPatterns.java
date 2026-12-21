package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SackContentPatterns {
    private SackContentPatterns() {}

    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3}){1,4}|\\d{1,15})";
    private static final String VALUE = NUMBER + "(?:[.]\\d{1,6}(?=[kKmMbB]))?[kKmMbB]?";
    /** Source: Skyblocker radialMenu/menus/SackOfSacksMenu.java and SkyOcean Buttons.kt ("Sack of Sacks"); "Sacks" has no reference; OBSERVED */
    static final TextPattern HUB = TextPattern.anchored("menu.sacks.hub", "Sack",
            "Sacks|Sack of Sacks", "Sacks", "Sack of Sacks");
    /** Source: SkyHanni SackApi.kt; OBSERVED */
    static final TextPattern SACK = TextPattern.anchored("menu.sacks.sack", " Sack",
            "(?<sack>\\S.+? Sack)(?: \\((?<page>[1-9]\\d?)/(?<pages>[1-9]\\d?)\\))?",
            "Enchanted Agronomy Sack", "Fishing Sack", "Large Enchanted Agronomy Sack (2/3)");
    /** Source: SkyHanni SackDisplay.kt; OBSERVED */
    static final TextPattern STORED = TextPattern.anchored("menu.sacks.stored", "Stored:",
            "Stored: (?<have>" + VALUE + ")/(?<cap>" + VALUE + ")",
            "Stored: 60.5k/60.5k", "Stored: 28,183/60.5k", "Stored: 0/60.5k",
            "Stored: 17/2,240", "Stored: 9,865/20.1k", "Stored: 0/2.56M");
    /** Source: SkyHanni SackApi.kt; OBSERVED */
    static final TextPattern GEM_NAME = TextPattern.anchored("menu.sacks.gem_name", "Gemstone",
            "(?:. )?(?:(?<grade>Rough|Flawed|Fine|Flawless|Perfect) )?(?<gem>[A-Za-z]+) Gemstones?",
            "Topaz Gemstones", " Rough Jade Gemstone", " Rough Amber Gemstone", " Rough Topaz Gemstone",
            " Rough Sapphire Gemstone", " Rough Amethyst Gemstone", " Rough Jasper Gemstone",
            " Rough Ruby Gemstone", " Rough Opal Gemstone", " Rough Onyx Gemstone", " Rough Aquamarine Gemstone",
            " Flawed Citrine Gemstone", " Fine Peridot Gemstone", "Amber Gemstones", "Jade Gemstone");
    /** Source: SkyHanni SackApi.kt (gemstone.count.colorless, which also takes k/M counts); OBSERVED */
    static final TextPattern GEM_ROW = TextPattern.of("menu.sacks.gem_row",
            " *(?:(?<quality>Rough|Flawed|Fine|Flawless|Perfect)|Amount): (?<have>" + VALUE + ")(?: \\([^)]+\\))?",
            " Rough: 78,999 (78,999)", " Flawed: 604 (48,320)", " Fine: 35 (224,000)", " Amount: 5,968",
            "Fine: 23", "Rough: 2,603 (2.6k)");
    static final List<TextPattern> ALL = List.of(HUB, SACK, STORED, GEM_NAME, GEM_ROW);
}
