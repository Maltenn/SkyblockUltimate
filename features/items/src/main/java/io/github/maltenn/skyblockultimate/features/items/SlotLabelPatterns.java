package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class SlotLabelPatterns {
    private SlotLabelPatterns() {
    }

    private static final String COUNT = "(?:[0-9]{1,9}|[0-9]{1,3}(?:,[0-9]{3}){1,2})";
    private static final String PAGE = "(?:\\([0-9]+/[0-9]+\\) )?";
    private static final String ROMAN = "(?=[IVXLC])C?(?:XC|XL|L?X{0,3})(?:IX|IV|V?I{0,3})";
    private static final String LEVEL = "(?:" + ROMAN + "|[0-9]{1,3})";

    /** Source: Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern KUUDRA_KEY = TextPattern.anchored(
            "item.slot_label.kuudra_key", "Kuudra Key",
            "(?:(?<tier>Basic|Hot|Burning|Fiery|Infernal) )?Kuudra Key",
            "Kuudra Key", "Hot Kuudra Key", "Burning Kuudra Key", "Fiery Kuudra Key", "Infernal Kuudra Key");
    /** Source: SkyHanni ItemDisplayOverlayFeatures.kt; OBSERVED */
    static final TextPattern DUNGEON_POTION = TextPattern.anchored(
            "item.slot_label.dungeon_potion", "Dungeon ",
            "Dungeon (?<level>I{1,3}|IV|VI{0,2}) Potion(?: x1)?",
            "Dungeon VII Potion x1", "Dungeon III Potion", "Dungeon VII Potion");
    /**
     * Source: Skyblocker RancherBootsSpeedAdder.java (lore line, two numbers when the cap is set above the
     * player's real cap: the second wins); line also in the Skysoft item list; OBSERVED. Only this line: the
     * boots also carry a "Speed: +50" stat line, which must not be read as the cap.
     */
    static final TextPattern RANCHER_SPEED = TextPattern.anchored(
            "item.slot_label.rancher_speed", "Current Speed Cap: ",
            "Current Speed Cap: (?:[0-9]{1,4} )?(?<speed>[0-9]{1,4})",
            "Current Speed Cap: 400 500", "Current Speed Cap: 400", "Current Speed Cap: 327");
    /**
     * Source: Skyblocker EvolvingItemAdder.java (the three labels, the number first and the stat after it);
     * full lines from the Skysoft item list (Dark Cacao Truffle, Moby-Duck, Rosewater Flask, Training
     * Weights, Lost Bottle of Jyrre); OBSERVED. The stat icon is a font glyph (U+E0xx) or a symbol.
     */
    static final TextPattern EVOLVING_BONUS = TextPattern.anchored(
            "item.slot_label.evolving_bonus", ": ",
            "(?:Current Bonus|Strength Gain|Intelligence Bonus): [+]?(?<bonus>[0-9]{1,9}(?:[.][0-9]{1,4})?)(?:[^0-9.,].*)?",
            "Current Bonus: +0\ue051 Cocoa Beans Fortune", "Current Bonus: +0\u262f Fishing Wisdom",
            "Current Bonus: +0 Growth Stages", "Current Bonus: +0\ue003 Intelligence", "Strength Gain: +1\ue00d",
            "Intelligence Bonus: 0", "Current Bonus: +12.5\ue010 Health");
    /**
     * Source: no reference; UNVERIFIED. Only a fallback: the label reads the item's blocks_walked data first,
     * as Skyblocker PrehistoricEggAdder.java does; the lore line was never seen.
     */
    static final TextPattern EGG_DISTANCE = TextPattern.anchored(
            "item.slot_label.egg_distance", "Blocks Walked",
            "Blocks Walked: (?<blocks>" + COUNT + ")",
            "Blocks Walked: 950", "Blocks Walked: 4,200");
    /** Source: SkyHanni ItemDisplayOverlayFeatures.kt (harvest); line from the Skysoft item list; OBSERVED */
    static final TextPattern LARVA_HARVESTS = TextPattern.anchored(
            "item.slot_label.larva_harvests", "You may harvest ",
            "You may harvest (?<left>[0-9]{1,6}) .+",
            "You may harvest 8 larvas per hook.", "You may harvest 3 larvas per hook.");
    /** Source: SkyHanni ItemDisplayOverlayFeatures.kt and SkyHanni CurrencyApi.kt; OBSERVED */
    static final TextPattern VACUUM_PESTS = TextPattern.anchored(
            "item.slot_label.vacuum_pests", "Pest",
            "(?:Vacuum Bag(?=:.+ Pests?$)|Pests (?:in (?:the |your )?Bag|Stored|Collected)|Bagged Pests|Pests): (?<pests>" + COUNT + ")(?: [])?(?: Pests?)?",
            "Vacuum Bag: 2,161  Pests", "Vacuum Bag: 2,161  Pests",
            "Vacuum Bag: 1 Pest", "Vacuum Bag: 444 Pests", "Vacuum Bag: 1,652 Pests",
            "Pests in Bag: 1,234", "Pests Stored: 39");
    /** Source: live recording 2026-12-17 (Auctions Browser); VERIFIED. The trade lines have no reference */
    static final TextPattern LISTED = TextPattern.of(
            "item.slot_label.listed",
            "(?:(?:Seller|Auctioneer|Starting bid|Top bid|Buy it now|Trading with|Offered by): .+|(?:In Trade|Click to trade!|Click to inspect!?))",
            "Seller: Player1", "Buy it now: 2,000 coins", "Click to inspect!", "Trading with: Player2");
    /** Source: SkyHanni ItemDisplayOverlayFeatures.kt; OBSERVED */
    static final TextPattern SKYBLOCK_LEVEL = TextPattern.anchored(
            "menu.slot_label.skyblock_level", "SkyBlock Level",
            "(?:Your )?SkyBlock Level: (?=\\[[0-9]+\\]$|[0-9]+$)\\[?(?<level>[0-9]{1,4})\\]?",
            "Your SkyBlock Level: [287]", "Your SkyBlock Level: [156]", "Your SkyBlock Level: [399]", "SkyBlock Level: 42", "Your SkyBlock Level: [310]");
    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern BESTIARY_FAMILY = TextPattern.anchored(
            "menu.slot_label.bestiary_family", "➜",
            PAGE + "(?:(?:Fishing )?Bestiary|Fishing) ➜ [^ ].*",
            "(1/2) Bestiary ➜ The Catacombs", "Bestiary ➜ Dwarven Mines", "Fishing ➜ Spooky",
            "Bestiary ➜ Spider's Den", "Bestiary ➜ Fishing", "Bestiary ➜ Critter Safari",
            "Bestiary ➜ Hub", "(1/2) Fishing Bestiary ➜ Sea Creatures");
    /**
     * Source: SkyHanni BestiaryApi.kt (kills.line) and ItemDisplayOverlayFeatures.kt (a family icon has a
     * "Deaths: " line); OBSERVED. Tells a mob family from the category and navigation icons.
     */
    static final TextPattern BESTIARY_KILLS = TextPattern.of(
            "menu.slot_label.bestiary_kills",
            "(?:Kills|Deaths): [0-9][0-9,.]*",
            "Kills: 1,234", "Kills: 9,876,543", "Deaths: 3");
    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern BESTIARY_COMPLETE = TextPattern.anchored(
            "menu.slot_label.bestiary_complete", "100",
            "(?:Overall )?Progress: 100(?:[.]0+)?%(?: \\(MAX!\\))?",
            "Overall Progress: 100% (MAX!)", "Overall Progress: 100%", "Progress: 100.0%");
    /** Source: Skyblocker GardenUpgradesAdder.java; OBSERVED */
    static final TextPattern UPGRADE_MENU = TextPattern.anchored(
            "menu.slot_label.upgrade_menu", "Upgrades",
            "(?:Crop|Greenhouse) Upgrades",
            "Crop Upgrades", "Greenhouse Upgrades");
    /** Source: Skyblocker GardenUpgradesAdder.java; OBSERVED */
    static final TextPattern UPGRADE_TIER = TextPattern.anchored(
            "menu.slot_label.upgrade_tier", "Current Tier:",
            "Current Tier: (?<tier>[0-9]{1,3})/(?<max>[1-9][0-9]{0,2})",
            "Current Tier: 6/9", "Current Tier: 7/9", "Current Tier: 3/5", "Current Tier: 10/10");
    /** Source: SkyHanni StatsTuning.kt, Skyblocker StatsTuningAdder.java ("Stat has"); OBSERVED. The other labels have no reference */
    static final TextPattern TUNING_STAT = TextPattern.anchored(
            "menu.slot_label.tuning_stat", ": ",
            "(?:Stat has|Points(?: (?:Assigned|Allocated))?|Assigned Points|Tuning Points): (?<points>" + COUNT + ")(?: points?)?",
            "Stat has: 3 points", "Stat has: 1 point", "Points: 4", "Points Assigned: 35");
    /** Source: Skyblocker StatsTuningAdder.java; OBSERVED */
    static final TextPattern TUNING_UNASSIGNED = TextPattern.anchored(
            "menu.slot_label.tuning_unassigned", "Unassigned",
            "Unassigned (?:Tuning )?Points: (?<points>" + COUNT + ")(?:!!!)?",
            "Unassigned Points: 3!!!", "Unassigned Points: 3", "Unassigned Tuning Points: 12");
    /** Source: Skyblocker SkyblockGuideAdder.java; OBSERVED */
    static final TextPattern GUIDE = TextPattern.anchored(
            "menu.slot_label.guide", "Guide",
            PAGE + "(?:(?:SkyBlock )?Guide ➜ [^ ].*|(?<stones>Power Stones Guide))",
            "Guide ➜ Farming", "Power Stones Guide");
    /** Source: live recording 2026-12-14 (Guide ➜ Professional), Skyblocker SkyblockGuideAdder.java; VERIFIED */
    static final TextPattern GUIDE_MARK = TextPattern.of(
            "menu.slot_label.guide_mark",
            "(?<mark>[✔✓✖✗✘]) *.+",
            "✖ Donate Fossils", "✖ Dungeon Floors", "✔ Donate Fossils");
    /** Source: Skyblocker PowerStonesGuideAdder.java; OBSERVED */
    static final TextPattern STONE_LEARNED = TextPattern.anchored(
            "menu.slot_label.stone_learned", "Learned:",
            "Learned: (?:(?<yes>Yes)|Not Yet)(?: [✔✖])?",
            "Learned: Yes ✔", "Learned: Not Yet ✖", "Learned: Yes", "Learned: Not Yet");
    /** Source: Skyblocker CommunityShopAdder.java; OBSERVED */
    static final TextPattern UPGRADE_STATE = TextPattern.of(
            "menu.slot_label.upgrade_state",
            "(?i)(?:(?<maxed>maxed(?: out)?|maximum level reached)"
                    + "|(?<upgrading>currently upgrading|click to instantly upgrade|upgrading(?:[.]{3}|: .+)?|in progress)"
                    + "|(?<claimable>claimable|click to claim(?: upgrade)?))!?",
            "Currently upgrading!", "Click to instantly upgrade!", "Maxed out!", "MAXED!", "Upgrading...", "Click to claim!");
    /** Source: Skyblocker CatacombsLevelAdder.java (Dungeoneering, Dungeon Classes, Ready Up); VERIFIED
     * Dungeoneering in 2026-12-14_09-51-05.jsonl, OBSERVED the others */
    static final TextPattern DUNGEON_MENU = TextPattern.of(
            "menu.slot_label.dungeon_menu",
            "(?:Dungeoneering|Dungeon Classes|Ready Up|(?:The )?Catacombs)",
            "Dungeoneering", "Dungeon Classes", "Ready Up", "The Catacombs");
    /** Source: Skyblocker CatacombsLevelAdder.java (getBracketedLevelFromName, Dungeon Classes); OBSERVED */
    static final TextPattern CLASS_LEVEL = TextPattern.anchored(
            "menu.slot_label.class_level", "[Lvl ",
            "\\[Lvl (?<level>[0-9]{1,3})\\] (?:Mage|Healer|Berserk(?:er)?|Archer|Tank|(?:The )?Catacombs)",
            "[Lvl 30] Archer", "[Lvl 22] Mage");
    /** Source: Skyblocker CatacombsLevelAdder.java; VERIFIED "The Catacombs 24" in 2026-12-14_09-51-05.jsonl */
    static final TextPattern CATACOMBS = TextPattern.anchored(
            "menu.slot_label.catacombs", " ",
            "(?:(?:The )?Catacombs(?: Level:)?|Mage|Healer|Berserk(?:er)?|Archer|Tank) (?<level>" + LEVEL + ")(?: ✯)?",
            "Mage XX ✯", "Archer 23", "Catacombs XXX", "The Catacombs 24", "The Catacombs Level: 24");
    /** Source: SkyHanni BestiaryApi.kt; OBSERVED */
    static final TextPattern LEVEL_SUFFIX = TextPattern.anchored(
            "menu.slot_label.level_suffix", " ",
            ".+ (?<level>" + LEVEL + ")",
            "Cave Spider IV", "Cave Spider 5", "Blobfish XIV", "Zombie IX", "Sea Walker 12");
    /** Source: live recording 2026-12-14 (a book page writes the level as a number, "Angler 6"), Skyblocker EnchantmentLevelAdder.java (roman); VERIFIED */
    static final TextPattern BAZAAR_BOOK = TextPattern.anchored(
            "menu.slot_label.bazaar_book", " ",
            "(?!(?:BUY|SELL) ).+ (?<level>" + ROMAN + "|[1-9][0-9]?)",
            "Angler 6", "Fire Aspect 3", "Sharpness V", "Ultimate Wise IV");
    /** Source: Skyblocker ChipLevelAdder.java (title); OBSERVED */
    static final TextPattern CHIP_MENU = TextPattern.of(
            "menu.slot_label.chip_menu", PAGE + "Manage Chips", "Manage Chips", "(1/2) Manage Chips");
    /** Source: Skyblocker ChipLevelAdder.java (first lore line, the maximum is optional); OBSERVED */
    static final TextPattern CHIP_LEVEL = TextPattern.anchored(
            "menu.slot_label.chip_level", "Level ",
            "Level (?<level>[0-9]{1,3})(?:/(?<max>[0-9]{1,3})?)?",
            "Level 5/10", "Level 20/20", "Level 3");
    /** Source: Skyblocker YourEssenceAdder.java (titles); OBSERVED */
    static final TextPattern ESSENCE_MENU = TextPattern.anchored(
            "menu.slot_label.essence_menu", "Essence",
            "(?:Your Essence|Essence Guide)(?: .*)?",
            "Your Essence", "Essence Guide");
    /**
     * Source: Skyblocker YourEssenceAdder.java ("You currently own", the amount may be followed by more text);
     * OBSERVED. The amounts in the examples are made up. The guide's own line is EssencePatterns.HEADER.
     */
    static final TextPattern ESSENCE_OWNED = TextPattern.anchored(
            "menu.slot_label.essence_owned", "You currently own ",
            "You currently own (?<amount>" + COUNT + ")(?:[^0-9,].*)?",
            "You currently own 2,275", "You currently own 0", "You currently own 1,204 Wither Essence");
    /** Source: Skyblocker ChoosePetLevelAdder.java, SkyHanni ItemResolutionQuery.kt (title); OBSERVED */
    static final TextPattern CHOOSE_PET = TextPattern.anchored(
            "menu.slot_label.choose_pet", "Choose Pet",
            PAGE + "Choose Pet", "Choose Pet", "(1/3) Choose Pet");
    /** Source: Skyblocker ChoosePetLevelAdder.java (name, or the rule's "Equip: " line); OBSERVED */
    static final TextPattern PET_LEVEL = TextPattern.anchored(
            "menu.slot_label.pet_level", "[Lvl ",
            "(?<rule>Equip: )?\u2B50? ?\\[Lvl (?<level>[0-9]{1,3})\\] (?:\\[[0-9]+✦\\] )?(?<name>[^✦]*).*",
            "[Lvl 87] Black Cat", "[Lvl 200] [122✦] Golden Dragon", "\u2B50 [Lvl 100] Bee", "Equip: [Lvl 42] Tiger", "Equip: \u2B50 [Lvl 200] Golden Dragon");
    /** Source: Skyblocker ChoosePetLevelAdder.java (the "Equip: " line is then another pet's); OBSERVED */
    static final TextPattern PET_EXCEPTION = TextPattern.of(
            "menu.slot_label.pet_exception", "Except if:.*", "Except if:", "Except if: ");
    /** Source: SkyHanni ItemDisplayOverlayFeatures.kt (chest name); OBSERVED */
    static final TextPattern BINGO_CARD = TextPattern.of(
            "menu.slot_label.bingo_card", PAGE + "Bingo Card", "Bingo Card", "(1/2) Bingo Card");
    /** Source: SkyHanni ItemDisplayOverlayFeatures.kt (last lore line of a finished goal); OBSERVED */
    static final TextPattern BINGO_DONE = TextPattern.of(
            "menu.slot_label.bingo_done", "GOAL REACHED!?", "GOAL REACHED", "GOAL REACHED!");
    /** Source: SkyHanni ItemDisplayOverlayFeatures.kt (bingoGoalRankPattern; the ranks here are made up); OBSERVED */
    static final TextPattern BINGO_RANK = TextPattern.anchored(
            "menu.slot_label.bingo_rank", "You were the ",
            "You were the (?<rank>" + COUNT + ")(?:st|nd|rd|th) to(?: .*)?",
            "You were the 3rd to", "You were the 1,421st to reach this goal!");
    /** Source: Skyblocker HuntingToolkitIndicatorAdder.java (looks for the words anywhere in the lore); OBSERVED */
    static final TextPattern TOOLKIT = TextPattern.anchored(
            "item.slot_label.toolkit", "Part of a Toolkit!",
            ".*Part of a Toolkit!.*", "Part of a Toolkit!", "Part of a Toolkit! ");

    /**
     * Source: SkyHanni BrewingStandOverlay.kt (a name holding " or " is the instruction of an idle stand);
     * OBSERVED. SkyHanni gives no full name, so the examples are made up.
     */
    static final TextPattern BREW_IDLE = TextPattern.anchored(
            "menu.slot_label.brew_idle", " or ", ".* or .*",
            "Place a potion or ingredient", "Add bottles or an ingredient to start");
    /**
     * Source: no reference; UNVERIFIED. SkyHanni BrewingStandOverlay.kt draws the progress slot's name without
     * reading it. Only a time that is clearly what is left: a total ("Brewing Time: 20s") must not match.
     */
    static final TextPattern BREW_TIME = TextPattern.of(
            "menu.slot_label.brew_time",
            "(?i)(?:Brewing[ .:(]*|(?:Time )?(?:Left|Remaining): )?"
                    + "(?:(?:(?<minutes>[0-9]{1,2})m )?(?<seconds>[0-9]{1,2})(?:[.][0-9])? ?s(?:econds?)?"
                    + "|(?<clock>[0-9]{1,2}):(?<rest>[0-5][0-9]))\\)?(?: (?:left|remaining))?[.!]?",
            "12s", "Brewing... 12s", "Time Left: 1m 5s", "Time Remaining: 0:12", "8.5s remaining", "12 seconds left");

    /** Source: SkyHanni TabWidgetSettings.kt gui; OBSERVED */
    static final TextPattern TAB_MENU = TextPattern.anchored("menu.slot_label.tab_menu", "Widgets ",
            PAGE + "Widgets (?:in|on) [^ ].*",
            "Widgets on Private Island", "Widgets in Crystal Hollows", "(1/2) Widgets on Galatea");
    /** Source: SkyHanni TabWidgetSettings.kt show; OBSERVED. SkyHanni gives no title for the "Shown" half. */
    static final TextPattern TAB_PAGE = TextPattern.anchored("menu.slot_label.tab_page", " Setting",
            PAGE + "(?:Shown [^ ].* Setting.*|[^ ].* Widget Settings)",
            "Profile Widget Settings", "Shown Profile Settings");
    /** Source: SkyHanni TabWidgetSettings.kt main.colorless and is.enabled.colorless; OBSERVED */
    static final TextPattern TAB_STATE = TextPattern.anchored("menu.slot_label.tab_state", "Currently: ",
            "Currently: (?:(?<on>(?:ALWAYS )?ENABLED)|DISABLED)",
            "Currently: ALWAYS ENABLED", "Currently: ENABLED", "Currently: DISABLED");
    /** Source: SkyHanni TabWidgetSettings.kt click.disable.colorless; OBSERVED. The other half is its counterpart. */
    static final TextPattern TAB_CLICK = TextPattern.anchored("menu.slot_label.tab_click", "Click to ",
            "Click to (?:(?<on>disable)|enable)!", "Click to disable!", "Click to enable!");

    /**
     * What an accessory counts. Source: live recording 2026-12-14 (Accessory Bag): Blood God Crest, Runebook,
     * General's Medallion, Pulse Artifact, Soulflow Battery, Archaeologist's Compass, Stalwart Beastmaster Crest;
     * VERIFIED. "Counter: None yet!" (same recording) has nothing to show and does not match.
     */
    static final TextPattern ACCESSORY_COUNTER = TextPattern.anchored(
            "item.slot_label.accessory_counter", ": ",
            "(?:Counter|Charge|Internalized|Relics Found|Kills to next upgrade): (?<count>" + COUNT + ")"
                    + "(?:/(?<goal>" + COUNT + "))?(?: Thunder|\u2E0E Soulflow)?",
            "Counter: 123,456", "Counter: 500", "Charge: 200,000 Thunder", "Internalized: 12,345\u2E0E Soulflow",
            "Relics Found: 7/28", "Kills to next upgrade: 1,200/2,500");

    static final List<TextPattern> ALL = List.of(
            TAB_MENU, TAB_PAGE, TAB_STATE, TAB_CLICK,
            KUUDRA_KEY, DUNGEON_POTION, RANCHER_SPEED, EVOLVING_BONUS, EGG_DISTANCE, LARVA_HARVESTS,
            VACUUM_PESTS, LISTED, SKYBLOCK_LEVEL, BESTIARY_FAMILY, BESTIARY_KILLS, BESTIARY_COMPLETE, UPGRADE_MENU,
            UPGRADE_TIER, TUNING_STAT, TUNING_UNASSIGNED, GUIDE, GUIDE_MARK, STONE_LEARNED,
            UPGRADE_STATE, DUNGEON_MENU, CLASS_LEVEL, CATACOMBS, LEVEL_SUFFIX,
            BAZAAR_BOOK, CHIP_MENU, CHIP_LEVEL, ESSENCE_MENU, ESSENCE_OWNED, CHOOSE_PET, PET_LEVEL,
            PET_EXCEPTION, BINGO_CARD, BINGO_DONE, BINGO_RANK, TOOLKIT,
            BREW_IDLE, BREW_TIME, ACCESSORY_COUNTER);
}
