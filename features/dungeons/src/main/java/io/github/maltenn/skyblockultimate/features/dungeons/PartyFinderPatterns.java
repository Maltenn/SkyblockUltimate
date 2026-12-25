package io.github.maltenn.skyblockultimate.features.dungeons;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class PartyFinderPatterns {
    private static final String CLASSES = "Archer|Berserk|Healer|Mage|Tank";

    /** Source: SkyHanni DungeonFinderFeatures.kt check.if.party; OBSERVED */
    static final TextPattern PARTY = TextPattern.of("menu.dungeon.pf_party",
            "^(?<leader>\\w{1,16})'s Party$", "JohnRealNoob's Party");
    /** Source: SkyHanni DungeonFinderFeatures.kt floor.dungeon and floor.mastermode; OBSERVED */
    static final TextPattern DUNGEON = TextPattern.of("lore.dungeon.pf_dungeon",
            "^Dungeon: (?:(?<master>Master Mode|MM) )?The Catacombs$",
            "Dungeon: The Catacombs", "Dungeon: Master Mode The Catacombs", "Dungeon: MM The Catacombs");
    /** Source: SkyHanni DungeonFinderFeatures.kt floor.number and entrance.colorless; OBSERVED */
    static final TextPattern FLOOR = TextPattern.of("lore.dungeon.pf_floor",
            "^Floor(?:: (?:Floor )?| )(?:(?<floor>[1-7]|I{1,3}|IV|VI{0,2})|(?<entrance>Entrance))$",
            "Floor: Floor VII", "Floor: Floor 7", "Floor: Entrance", "Floor VII");
    /** Source: SkyHanni DungeonFinderFeatures.kt member.colorless; OBSERVED */
    static final TextPattern MEMBER = TextPattern.of("lore.dungeon.pf_member",
            "^ +(?<player>\\w{1,16}): (?<cls>" + CLASSES + ") \\((?<level>\\d{1,2})\\)$",
            " 4sn_: Archer (29)", " kaydo_odyak: Berserk (26)", " ItsKind: Berserk (38)",
            " sphxia: Tank (36)", " Skept1x: Mage (35)", " Mewlius: Archer (41)");
    /** Source: Skyblocker PartyEntry.java class level and dungeon level; OBSERVED */
    static final TextPattern REQUIREMENT = TextPattern.of("lore.dungeon.pf_requirement",
            "(?i)^(?!Note:)[^:]*?\\b(?<kind>Class|Dungeon) Level\\b[^\\d]*(?<level>\\d{1,2})$",
            "Dungeon Level Required: 24", "Class Level Required: 20", "Minimum Class Level: 25");
    /** Source: SkyHanni DungeonFinderFeatures.kt note; OBSERVED */
    static final TextPattern NOTE = TextPattern.of("lore.dungeon.pf_note", "^Note: *(?<note>.*)$",
            "Note: 3m comp carry", "Note: 250k comp carry", "Note: s+ clear first");
    /** Source: SkyHanni DungeonFinderFeatures.kt ineligible; OBSERVED */
    static final TextPattern BLOCKED = TextPattern.of("lore.dungeon.pf_blocked",
            "^(?:Requires .+|You don't meet the requirement!|Complete previous floor first!)$",
            "Requires a Class at Level 25!", "You don't meet the requirement!", "Complete previous floor first!");
    /** A red line about the player's own level, not a class. How it goes on is not known; UNVERIFIED (no reference) */
    static final TextPattern LEVEL_LOCK = TextPattern.of("lore.dungeon.pf_level_lock",
            "^Requires (?!.*\\bClass\\b).+$", "Requires Catacombs Level 36!");
    /** Source: SkyHanni DungeonFinderFeatures.kt ineligible; OBSERVED */
    static final TextPattern PREVIOUS = TextPattern.of("lore.dungeon.pf_previous",
            "^Complete previous floor first!$", "Complete previous floor first!");
    /** Source: SkyHanni DungeonFinderFeatures.kt carry; OBSERVED */
    static final TextPattern CARRY = TextPattern.of("lore.dungeon.pf_carry",
            "(?i)^.*\\b(?:carr?(?:y|ies)|comp|to cata \\d{2})\\b.*$",
            "3m comp carry", "250k comp carry", "CARY", "caries", "carries", "to cata 24");
    /** Source: SkyHanni DungeonFinderFeatures.kt price; OBSERVED */
    static final TextPattern PRICE = TextPattern.of("lore.dungeon.pf_price",
            "(?i)^.*\\b\\d+(?:\\.\\d+)? *(?:mil|[km])\\b.*$",
            "3m comp carry", "250k comp carry", "1.5M", "2 MIL");
    /** Source: SkyHanni DungeonFinderFeatures.kt nonpug; OBSERVED */
    static final TextPattern NONPUG = TextPattern.of("lore.dungeon.pf_nonpug",
            "(?i)^.*\\b(?:perm|vc|discord)\\b.*$", "perm vc", "DISCORD");
    /** Source: SkyHanni DungeonFinderFeatures.kt detect.dungeon.class; OBSERVED */
    static final TextPattern SELECTOR = TextPattern.of("lore.dungeon.class_selector",
            "^View and select a dungeon class\\.$", "View and select a dungeon class.");
    /** Source: Skyblocker CatacombsLevelAdder.java (Dungeoneering); OBSERVED */
    static final TextPattern LEVELS = TextPattern.of("menu.dungeon.dungeoneering", "^Dungeoneering.*$", "Dungeoneering");
    /**
     * Without a number the level is 0. Source: live recording 2026-12-14 (The Catacombs 24, Mage 20), Skyblocker
     * CatacombsLevelAdder.java (Dungeoneering, slot 12 and slots 29 to 33; Roman numerals, no number); OBSERVED
     */
    static final TextPattern OWN_LEVEL = TextPattern.of("menu.dungeon.own_level",
            "^(?:(?:The )?(?<cata>Catacombs)|(?<cls>" + CLASSES + "))(?: (?<level>\\d{1,2}|[IVXL]+))?(?: ✯)?$",
            "Catacombs XXX", "The Catacombs 24", "The Catacombs", "Mage XX ✯", "Archer 23");
    /** Source: SkyHanni DungeonFinderFeatures.kt get.dungeon.class; OBSERVED */
    static final TextPattern SELECTED = TextPattern.of("lore.dungeon.selected_class",
            "^Currently Selected: (?<cls>" + CLASSES + ")$", "Currently Selected: Mage");
}
