package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Recording 2026-12-14. Numeric Farming and the title and pests of the Garden family page still need a capture. */
final class FarmWeightPatterns {
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed); VERIFIED for the Roman form. Digits: no reference. */
    static final TextPattern SKILL = TextPattern.of("menu.garden.weight_skill",
            "Farming (?<level>[IVXL]+|[0-9]{1,2})",
            "Farming LIV", "Farming L", "Farming LX", "Farming I", "Farming 54");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni CollectionApi.kt counter.new; VERIFIED. */
    static final TextPattern COUNTER = TextPattern.of("menu.garden.weight_counter",
            " *(?<have>[0-9][0-9,]*(?:[.][0-9]+)?[kKmMbB]?)/(?<need>[0-9][0-9,]*(?:[.][0-9]+)?[kKmMbB]?)",
            "                          3,511,280.1/5.5M", "43,649/50k", "155,082/250k");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni CollectionApi.kt singlecounter.new; VERIFIED. */
    static final TextPattern TOTAL = TextPattern.of("menu.garden.weight_total",
            "Total [Cc]ollected: (?<amount>[0-9][0-9,]*)",
            "Total Collected: 1,371,960", "Total collected: 277,252", "Total Collected: 2,012,418");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni CollectionApi.kt; VERIFIED. */
    static final TextPattern COOP = TextPattern.of("menu.garden.weight_coop",
            "Co-op Contributions:",
            "Co-op Contributions:");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyHanni CollectionApi.kt playercounter.new; VERIFIED (names replaced). */
    static final TextPattern MEMBER = TextPattern.of("menu.garden.weight_member",
            "(?:\\[[^]]+] )?(?<name>[A-Za-z0-9_]{1,16}): (?<amount>[0-9][0-9,]*(?:[.][0-9]+)?[kKmMbB]?)",
            "[MVP+] Steve: 1.4M", "[MVP+] Alex: 2.7k", "[YOUTUBE] Notch: 0", "Steve: 3", "[MVP+] Steve: 1.9M");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), SkyOcean MinionStorage.kt; VERIFIED. */
    static final TextPattern MINION = TextPattern.of("menu.garden.weight_minion",
            "(?<name>" + String.join("|", FarmWeightTable.MINIONS) + ") Minion",
            "Wheat Minion", "Cocoa Beans Minion", "Sugar Cane Minion", "Nether Wart Minion", "Flower Minion", "Sunflower Minion");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed), Skyblocker MinionWidget.java, SkyOcean MinionStorage.kt; VERIFIED. */
    static final TextPattern MINION_TIER = TextPattern.of("menu.garden.weight_minion_tier",
            "(?<mark>[✔✖]) Tier (?<tier>[IVX]+)",
            "✔ Tier XII", "✖ Tier XII", "✔ Tier I", "✖ Tier XI");
    /**
     * What follows the arrow in the family page's title. Source: no reference; UNVERIFIED. The recording has the
     * Bestiary item "The Garden", and pages are called like their item ("Bestiary ➜ Your Island").
     */
    static final TextPattern FAMILY = TextPattern.of("menu.garden.weight_family",
            "(?:The )?Garden",
            "The Garden", "Garden");
    /** Source: SkyHanni BestiaryApi.kt, PestType.kt; OBSERVED. */
    static final TextPattern PEST = TextPattern.of("menu.garden.weight_pest",
            "(?<name>Beetle|Cricket|Earthworm|Field Mouse|Fly|Locust|Lunar Moth|Mite|Mosquito|Moth|Rat|Slug|Praying Mantis|Firefly|Dragonfly)(?: [IVXLC0-9]+)?",
            "Beetle", "Beetle VII", "Earthworm 12", "Mosquito", "Praying Mantis III", "Field Mouse");
    /** Source: SBU raw recording 2026-12-14_09-51-05 (not committed) (other families), SkyHanni BestiaryApi.kt; VERIFIED. */
    static final TextPattern KILLS = TextPattern.of("menu.garden.weight_kills",
            "Kills: (?<kills>[0-9][0-9,]*)",
            "Kills: 1,234", "Kills: 86", "Kills: 9,876,543");
    static final List<TextPattern> ALL = List.of(SKILL, COUNTER, TOTAL, COOP, MEMBER, MINION, MINION_TIER, FAMILY, PEST, KILLS);
}
