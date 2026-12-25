package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BestiaryPatterns {
    private static final String N = "(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:[.][0-9]+)?[kKmMbB]?";
    private static final String T = "(?:[0-9]+|[IVXLCDM]+)";
    private static final String P = "[0-9]+(?:[.][0-9]+)?%";

    /** Source: recording 2026-12-14 menus (not committed), SkyHanni BestiaryApi.kt; VERIFIED */
    static final TextPattern TITLE = TextPattern.of("menu.combat.bestiary_title",
            "(?:\\(\\d+/\\d+\\) )?(?<parent>Bestiary|[^➜]+(?= ➜ ))(?: ➜ (?<category>.+))?",
            "Bestiary",
            "Bestiary ➜ Your Island",
            "(1/2) Bestiary ➜ The Catacombs",
            "Bestiary ➜ Spider's Den",
            "Bestiary ➜ Dwarven Mines",
            "Bestiary ➜ Fishing",
            "Bestiary ➜ Critter Safari",
            "Fishing ➜ Spooky");

    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern SEARCH = TextPattern.of("menu.combat.bestiary_search",
            "Search Results",
            "Search Results");

    /** Source: recording 2026-12-14 menus (not committed), SkyHanni BestiaryApi.kt; VERIFIED */
    static final TextPattern FAMILY = TextPattern.of("menu.combat.bestiary_family",
            "(?<name>.+?)(?: (?<tier>" + T + "))?",
            "Creeper II",
            "Cave Spider",
            "Cave Spider IV",
            "Cave Spider 5",
            "Blobfish XIV");

    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern VARIANT = TextPattern.anchored("menu.combat.bestiary_variant", "[Lv",
            "\\[Lv[0-9]+\\] (?<name>.+)",
            "[Lv40] Endermite",
            "[Lv37] Endermite",
            "[Lv50] Nest Enderman");

    /** Source: recording 2026-12-14 menus (not committed), SkyHanni BestiaryApi.kt; VERIFIED */
    static final TextPattern NEXT = TextPattern.anchored("menu.combat.bestiary_next", "Progress to Tier ",
            "Progress to Tier (?<tier>" + T + "): " + P,
            "Progress to Tier III: 80%",
            "Progress to Tier 14: 26%",
            "Progress to Tier XV: 57.1%");

    /** Source: recording 2026-12-14 menus (not committed), SkyHanni BestiaryApi.kt; VERIFIED */
    static final TextPattern OVERALL = TextPattern.anchored("menu.combat.bestiary_overall", "Overall Progress: ",
            "Overall Progress: (?<percent>" + P + ")(?<max> \\(MAX!\\))?",
            "Overall Progress: 28%",
            "Overall Progress: 55.2%",
            "Overall Progress: 100% (MAX!)");

    /** Source: recording 2026-12-14 menus (not committed), SkyHanni BestiaryApi.kt; VERIFIED */
    static final TextPattern FRACTION = TextPattern.anchored("menu.combat.bestiary_fraction", "/",
            "(?<current>" + N + ")/(?<needed>" + N + ")",
            "14/50",
            "9/10",
            "6/6");

    /** Source: recording 2026-12-14 menus (not committed), SkyHanni BestiaryApi.kt; VERIFIED */
    static final TextPattern KILLS = TextPattern.anchored("menu.combat.bestiary_kills", "Kills: ",
            "Kills: (?<kills>" + N + ")",
            "Kills: 11,730",
            "Kills: 1,234",
            "Kills: 9,876,543");

    /** Source: recording 2026-12-14 menus (not committed), SkyHanni BestiaryApi.kt; VERIFIED */
    static final TextPattern LOCKED = TextPattern.anchored("menu.combat.bestiary_locked", "You haven't unlocked",
            "You haven't unlocked this Family yet!",
            "You haven't unlocked this Family yet!");

    // SkyHanni matches "Families Found.*" and reads the count from the progress bar line below,
    // so the value on this line is optional.
    /** Source: recording 2026-12-14 menus (not committed), SkyHanni BestiaryApi.kt; VERIFIED */
    static final TextPattern FAMILIES = TextPattern.anchored("menu.combat.bestiary_families", "Families ",
            "Families (?<kind>Found|Completed):?(?: (?:(?<count>" + N + "/" + N + ")(?: \\(?" + P + "\\)?)?|" + P + "))?",
            "Families Found: 87.8%",
            "Families Found 9/10",
            "Families Completed 6/10",
            "Families Completed: 100%");

    /** Source: SkyHanni BestiaryData.kt; OBSERVED */
    static final TextPattern HIDDEN = TextPattern.anchored("menu.combat.bestiary_hidden", "HIDDEN",
            "Overall Progress: HIDDEN",
            "Overall Progress: HIDDEN");

    /** Source: recording 2026-12-14 menus (not committed), SkyHanni BestiaryAchievement.kt; VERIFIED */
    static final TextPattern MILESTONE = TextPattern.anchored("menu.combat.bestiary_milestone", "Bestiary Milestone ",
            "Bestiary Milestone (?<milestone>" + T + ")",
            "Bestiary Milestone CCXCIII",
            "Bestiary Milestone CCCXX",
            "Bestiary Milestone 320");

    /** Source: recording 2026-12-14 menus (not committed); VERIFIED */
    static final TextPattern TIERS = TextPattern.anchored("menu.combat.bestiary_tiers", "Total Tiers Unlocked: ",
            "Total Tiers Unlocked: (?<tiers>[0-9]{1,3}(?:,[0-9]{3})?)",
            "Total Tiers Unlocked: 2,937");

    /** Source: recording 2026-12-14 menus (not committed), SBO BestiaryReader.kt; VERIFIED */
    static final TextPattern CAP = TextPattern.anchored("menu.combat.bestiary_cap", "Capped at Tier ",
            ".*?Capped at Tier (?<tier>" + T + ")\\b.*",
            "Capped at Tier V", "Capped at Tier 20");

    /** Source: recording 2026-12-14 menus (not committed), SBO BestiaryReader.kt; VERIFIED */
    // Menu lore arrives without its icon, which leaves two spaces.
    static final TextPattern MAGIC_FIND = TextPattern.anchored("menu.combat.bestiary_magic_find", "Magic Find",
            "\\+(?<amount>" + N + ") +(?:\\S +)?Magic Find",
            "+54 ★ Magic Find", "+6 \uE01A Magic Find", "+15  Magic Find");

    /** Source: SkyHanni GhostTracker.kt; OBSERVED */
    static final TextPattern TAB = TextPattern.anchored("tab.combat.bestiary_family", ": ",
            "\\s*(?<name>[^:]+?) (?<tier>" + T + "): (?:(?<kills>" + N + ")/(?<next>" + N + ")|(?<max>MAX))",
            " Ghost 21: 29,614/40,000",
            " Ghost 15: 12,449/12,500",
            " Ghost 25: MAX");

    static final List<TextPattern> ALL = List.of(TITLE, SEARCH, FAMILY, VARIANT, NEXT, OVERALL, FRACTION,
            KILLS, LOCKED, FAMILIES, HIDDEN, MILESTONE, TIERS, CAP, MAGIC_FIND, TAB);

    private BestiaryPatterns() {}
}
