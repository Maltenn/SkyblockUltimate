package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class BestiaryPatterns {
    private static final String N = "(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)(?:[.][0-9]+)?[kKmMbB]?";
    private static final String T = "(?:[0-9]+|[IVXLCDM]+)";
    private static final String P = "[0-9]+(?:[.][0-9]+)?%";

    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern TITLE = TextPattern.of("menu.combat.bestiary_title",
            "(?:\\(\\d+/\\d+\\) )?(?<parent>Bestiary|[^➜]+(?= ➜ ))(?: ➜ (?<category>.+))?",
            "Bestiary",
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

    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern FAMILY = TextPattern.of("menu.combat.bestiary_family",
            "(?<name>.+?)(?: (?<tier>" + T + "))?",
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

    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern NEXT = TextPattern.anchored("menu.combat.bestiary_next", "Progress to Tier ",
            "Progress to Tier (?<tier>" + T + "): " + P,
            "Progress to Tier 14: 26%",
            "Progress to Tier XV: 57.1%");

    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern OVERALL = TextPattern.anchored("menu.combat.bestiary_overall", "Overall Progress: ",
            "Overall Progress: (?<percent>" + P + ")(?<max> \\(MAX!\\))?",
            "Overall Progress: 55.2%",
            "Overall Progress: 100% (MAX!)");

    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern FRACTION = TextPattern.anchored("menu.combat.bestiary_fraction", "/",
            "(?<current>" + N + ")/(?<needed>" + N + ")",
            "9/10",
            "6/6");

    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern KILLS = TextPattern.anchored("menu.combat.bestiary_kills", "Kills: ",
            "Kills: (?<kills>" + N + ")",
            "Kills: 1,234",
            "Kills: 9,876,543");

    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern LOCKED = TextPattern.anchored("menu.combat.bestiary_locked", "You haven't unlocked",
            "You haven't unlocked this Family yet!",
            "You haven't unlocked this Family yet!");

    // SkyHanni matches "Families Found.*" and reads the count from the progress bar line below,
    // so the value on this line is optional.
    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern FAMILIES = TextPattern.anchored("menu.combat.bestiary_families", "Families ",
            "Families (?<kind>Found|Completed):?(?: (?:(?<count>" + N + "/" + N + ")(?: \\(?" + P + "\\)?)?|" + P + "))?",
            "Families Found 9/10",
            "Families Completed 6/10",
            "Families Completed: 100%");

    /** Source: SkyHanni BestiaryData.kt; OBSERVED */
    static final TextPattern HIDDEN = TextPattern.anchored("menu.combat.bestiary_hidden", "HIDDEN",
            "Overall Progress: HIDDEN",
            "Overall Progress: HIDDEN");

    /** Source: SkyHanni BestiaryAchievement.kt; OBSERVED */
    static final TextPattern MILESTONE = TextPattern.anchored("menu.combat.bestiary_milestone", "Bestiary Milestone ",
            "Bestiary Milestone (?<milestone>" + T + ")",
            "Bestiary Milestone CCCXX",
            "Bestiary Milestone 320");

    /** Source: SBO BestiaryReader.kt; OBSERVED */
    static final TextPattern CAP = TextPattern.anchored("menu.combat.bestiary_cap", "Capped at Tier ",
            ".*?Capped at Tier (?<tier>" + T + ")\\b.*",
            "Capped at Tier 20");

    /** Source: SBO BestiaryReader.kt; OBSERVED */
    static final TextPattern MAGIC_FIND = TextPattern.anchored("menu.combat.bestiary_magic_find", "Magic Find",
            "\\+(?<amount>" + N + ") +\\S +Magic Find",
            "+54 ★ Magic Find");

    /** Source: SkyHanni GhostTracker.kt; OBSERVED */
    static final TextPattern TAB = TextPattern.anchored("tab.combat.bestiary_family", ": ",
            "\\s*(?<name>[^:]+?) (?<tier>" + T + "): (?:(?<kills>" + N + ")/(?<next>" + N + ")|(?<max>MAX))",
            " Ghost 21: 29,614/40,000",
            " Ghost 15: 12,449/12,500",
            " Ghost 25: MAX");

    static final List<TextPattern> ALL = List.of(TITLE, SEARCH, FAMILY, VARIANT, NEXT, OVERALL, FRACTION,
            KILLS, LOCKED, FAMILIES, HIDDEN, MILESTONE, CAP, MAGIC_FIND, TAB);

    private BestiaryPatterns() {}
}
