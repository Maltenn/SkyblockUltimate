package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.skyblock.HoppityEggPatterns;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class HoppityCollectionPatterns {
    private HoppityCollectionPatterns() {}

    /** Source: SkyHanni HoppityEggsManager.kt rabbit.found; OBSERVED */
    static final TextPattern RABBIT = TextPattern.anchored("chat.everyday.hoppity_rabbit", "HOPPITY'S HUNT You found ",
            "^HOPPITY'S HUNT You found (?<name>.+) \\((?<rarity>COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL)\\)!$",
            "HOPPITY'S HUNT You found Arnie (COMMON)!",
            "HOPPITY'S HUNT You found Penelope (UNCOMMON)!",
            "HOPPITY'S HUNT You found Solomon (LEGENDARY)!",
            "HOPPITY'S HUNT You found Fish the Rabbit (RARE)!",
            "HOPPITY'S HUNT You found El Dorado (EPIC)!",
            "HOPPITY'S HUNT You found Moon-Bun (MYTHIC)!",
            "HOPPITY'S HUNT You found Test (DIVINE)!");

    /** Source: SkyHanni HoppityEggsManager.kt rabbit.found.new; OBSERVED */
    static final TextPattern NEW = TextPattern.anchored("chat.everyday.hoppity_new", "NEW RABBIT!",
            "^NEW RABBIT! (?:(?:\\+(?<chocolate>[0-9][0-9,]*) (?:\\p{Co} *)?Chocolate and )?\\+(?<multiplier>[0-9]+(?:\\.[0-9]+)?)x (?:\\p{Co} *)?Chocolate per second!|(?<other>.+))$",
            "NEW RABBIT! +2 Chocolate and +0.003x Chocolate per second!",
            "NEW RABBIT! +0.02x Chocolate per second!",
            "NEW RABBIT! Your Time Tower charge time is now 7h!");

    /** Source: SkyHanni HoppityEggsManager.kt rabbit.duplicate; OBSERVED */
    static final TextPattern DUPLICATE = TextPattern.anchored("chat.everyday.hoppity_duplicate", "DUPLICATE RABBIT!",
            "^DUPLICATE RABBIT! \\+(?<amount>[0-9][0-9,]*) (?:\\p{Co} *)?Chocolate$",
            "DUPLICATE RABBIT! +6,759,912 Chocolate",
            "DUPLICATE RABBIT! +512 Chocolate");

    /** Source: SkyHanni CFBarnManager.kt rabbit.crushed; OBSERVED */
    static final TextPattern CRUSHED = TextPattern.anchored("chat.everyday.hoppity_crushed", "BARN FULL!",
            "^BARN FULL! (?<name>.+) got crushed! \\+(?<amount>[0-9][0-9,]*) (?:\\p{Co} *)?Chocolate$",
            "BARN FULL! Arnie got crushed! +1,234 Chocolate",
            "BARN FULL! Olivette got crushed! +290,241 Chocolate");

    /** Source: SkyHanni HoppityEggsManager.kt egg.found; OBSERVED */
    static final TextPattern EGG = TextPattern.anchored("chat.everyday.hoppity_egg", "HOPPITY'S HUNT You found ",
            "^HOPPITY'S HUNT You found a (?:\\p{Co} *)?Chocolate (?<meal>Breakfast|Brunch|Lunch|Dinner|Supper|Déjeuner?) Egg .+!$",
            "HOPPITY'S HUNT You found a Chocolate Lunch Egg near the Diamond Essence Shop!",
            "HOPPITY'S HUNT You found a Chocolate Lunch Egg on a ledge next to the stairs up!",
            "HOPPITY'S HUNT You found a Chocolate Brunch Egg on a lower platform!",
            "HOPPITY'S HUNT You found a Chocolate Déjeuner Egg on the arms of the Amethyst statue!",
            "HOPPITY'S HUNT You found a Chocolate Supper Egg underneath the stairwell!",
            "HOPPITY'S HUNT You found a Chocolate Breakfast Egg on a ledge next to the stairs up!",
            "HOPPITY'S HUNT You found a Chocolate Dinner Egg behind Emissary Sisko!",
            "HOPPITY'S HUNT You found a Chocolate Déjeune Egg underneath the stairwell!");

    /** Source: SkyHanni HoppityEggsManager.kt egg.found.hitman; OBSERVED */
    static final TextPattern HITMAN = TextPattern.anchored("chat.everyday.hoppity_hitman", "HOPPITY'S HUNT You found ",
            "^HOPPITY'S HUNT You found a Hitman Egg!$",
            "HOPPITY'S HUNT You found a Hitman Egg!");

    /** Source: SkyHanni HoppityEggsManager.kt egg.bought; OBSERVED */
    static final TextPattern BOUGHT = TextPattern.anchored("chat.everyday.hoppity_bought", "You bought ",
            "^You bought (?<name>.+?)(?: for (?<coins>[0-9][0-9,]*) Coins)?!$",
            "You bought Casanova for 970,000 Coins!",
            "You bought Heidie for 194,000 Coins!",
            "You bought Bubbles!");

    static final TextPattern VISITOR = HoppityEggPatterns.VISITOR;

    /** Source: SkyHanni HoppityCollectionStats.kt page.current; OBSERVED */
    static final TextPattern COLLECTION_TITLE = TextPattern.of("menu.everyday.hoppity_collection_title",
            "^(?:\\((?<page>\\d+)/(?<pages>\\d+)\\) )?Hoppity's Collection$",
            "(1/17) Hoppity's Collection",
            "(12/17) Hoppity's Collection",
            "Hoppity's Collection");

    /** Source: SkyHanni HoppityCollectionStats.kt duplicates.found; OBSERVED */
    static final TextPattern DUPLICATES = TextPattern.of("menu.everyday.hoppity_duplicates",
            "^Duplicates Found: (?<count>[0-9][0-9,]*)$",
            "Duplicates Found: 9",
            "Duplicates Found: 0",
            "Duplicates Found: 1,024");

    /** Source: SkyHanni HoppityCollectionStats.kt rabbit.notfound; OBSERVED */
    static final TextPattern NOT_FOUND = TextPattern.of("menu.everyday.hoppity_not_found",
            "^You (?:have not found this rabbit yet!|cannot find this rabbit until you)$",
            "You have not found this rabbit yet!",
            "You cannot find this rabbit until you");

    /** Source: Recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern PROGRESS = TextPattern.of("menu.everyday.hoppity_progress",
            "^ *(?<found>[0-9][0-9,]*)/(?<total>[0-9][0-9,]*) *$",
            "                          386/577",
            "                          395/457");

    /** Source: Recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern FOUND_PERCENT = TextPattern.of("menu.everyday.hoppity_found_percent",
            "^Rabbits Found: (?<percent>\\d+(?:\\.\\d+)?)%$",
            "Rabbits Found: 66.9%");

    /** Source: Recording 2026-12-14_09-51-05; VERIFIED */
    static final TextPattern BOOST = TextPattern.of("menu.everyday.hoppity_boost",
            "^\\+(?:(?<rate>[0-9][0-9,]*) (?:\\p{Co} *)?Chocolate per second|(?<factor>\\d+(?:\\.\\d+)?)x (?:\\p{Co} *)?Chocolate Multiplier)$",
            "+854 Chocolate per second",
            "+1.249x Chocolate Multiplier");

    /** Source: no reference; UNVERIFIED */
    static final TextPattern RARITY = TextPattern.of("menu.everyday.hoppity_rarity",
            "^(?<rarity>COMMON|UNCOMMON|RARE|EPIC|LEGENDARY|MYTHIC|DIVINE|SPECIAL) RABBIT$",
            "COMMON RABBIT",
            "LEGENDARY RABBIT");

    /** Source: SkyHanni HoppityApi.kt inventory.misc; OBSERVED */
    static final TextPattern MILESTONES = TextPattern.of("menu.everyday.hoppity_milestones",
            "^Chocolate (?:Factory|Shop) Milestones$",
            "Chocolate Factory Milestones",
            "Chocolate Shop Milestones");

    /** Source: SkyHanni HoppityCollectionStats.kt rabbit.requirement.notmet.amount; OBSERVED */
    static final TextPattern REQUIREMENT = TextPattern.of("menu.everyday.hoppity_requirement",
            "^✖ Requirement (?<found>[0-9][0-9,]*)/(?<needed>[0-9][0-9,]*)$",
            "✖ Requirement 0/15",
            "✖ Requirement 6/20",
            "✖ Requirement 651/1,000");

    /** Source: SkyHanni HoppityCollectionStats.kt rabbit.requirement.location, its lines joined; OBSERVED */
    static final TextPattern EGG_LOCATIONS = TextPattern.of("menu.everyday.hoppity_egg_locations",
            "^Find [0-9]+ unique egg locations in (?:the )?(?<island>[^.]+)\\..*$",
            "Find 15 unique egg locations in the Deep Caverns.");

    /** Source: SkyHanni HoppityCollectionStats.kt rabbit.requirement.resident; OBSERVED */
    static final TextPattern RESIDENT = TextPattern.of("menu.everyday.hoppity_resident",
            "^(?<island>[A-Z][A-Za-z' ]+) Resident$",
            "Dwarven Mines Resident",
            "Crystal Hollows Resident",
            "The Farming Islands Resident",
            "Dungeon Hub Resident",
            "The End Resident",
            "Gold Mine Resident",
            "The Park Resident",
            "Spider's Den Resident",
            "Deep Caverns Resident",
            "Crimson Isle Resident",
            "Hub Resident");

    /** Source: SkyHanni HoppityCollectionStats.kt rabbit.hotspot; OBSERVED */
    static final TextPattern HOTSPOT = TextPattern.of("menu.everyday.hoppity_hotspot",
            "^Current Hotspot: (?<island>.+)$",
            "Current Hotspot: The End",
            "Current Hotspot: Dungeon Hub");

    static final List<TextPattern> ALL = List.of(RABBIT, NEW, DUPLICATE, CRUSHED, EGG, HITMAN, BOUGHT,
            VISITOR, COLLECTION_TITLE, DUPLICATES, NOT_FOUND, PROGRESS, FOUND_PERCENT, BOOST, RARITY, MILESTONES,
            REQUIREMENT, EGG_LOCATIONS, RESIDENT, HOTSPOT);
}
