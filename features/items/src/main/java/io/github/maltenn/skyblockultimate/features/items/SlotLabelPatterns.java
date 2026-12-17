package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Feature-local guesses until the corresponding menus and items have been recorded. */
final class SlotLabelPatterns {
    private SlotLabelPatterns() {
    }

    private static final String COUNT = "(?:[0-9]{1,9}|[0-9]{1,3}(?:,[0-9]{3}){1,2})";
    private static final String PAGE = "(?:\\([0-9]+/[0-9]+\\) )?";
    private static final String ROMAN = "(?=[IVXLC])C?(?:XC|XL|L?X{0,3})(?:IX|IV|V?I{0,3})";
    private static final String LEVEL = "(?:" + ROMAN + "|[0-9]{1,3})";

    static final TextPattern KUUDRA_KEY = TextPattern.anchored(
            "item.slot_label.kuudra_key", "Kuudra Key",
            "(?:(?<tier>Basic|Hot|Burning|Fiery|Infernal) )?Kuudra Key",
            "Kuudra Key", "Infernal Kuudra Key");
    static final TextPattern DUNGEON_POTION = TextPattern.anchored(
            "item.slot_label.dungeon_potion", "Dungeon ",
            "Dungeon (?<level>I{1,3}|IV|VI{0,2}) Potion",
            "Dungeon III Potion", "Dungeon VII Potion");
    static final TextPattern RANCHER_SPEED = TextPattern.anchored(
            "item.slot_label.rancher_speed", "Speed",
            "(?:Current )?(?:Speed Cap|Speed Limit|Max Speed|Speed): [+]?(?<speed>[0-9]{1,4})",
            "Speed Cap: 400", "Current Speed: 327");
    static final TextPattern EVOLVING_BONUS = TextPattern.anchored(
            "item.slot_label.evolving_bonus", "Current ",
            "Current (?:Bonus|(?:Intelligence|Strength|Health|Ferocity|Magic Find)(?: Bonus)?): "
                    + "[+]?(?<bonus>[0-9]{1,9}(?:[.][0-9]{1,4})?)%?",
            "Current Intelligence Bonus: +12.5%", "Current Bonus: 23");
    static final TextPattern EGG_DISTANCE = TextPattern.anchored(
            "item.slot_label.egg_distance", "Blocks Walked",
            "Blocks Walked: (?<blocks>" + COUNT + ")",
            "Blocks Walked: 950", "Blocks Walked: 4,200");
    static final TextPattern LARVA_HARVESTS = TextPattern.anchored(
            "item.slot_label.larva_harvests", "Harvests",
            "(?:Harvests (?:Left|Remaining): |Remaining Harvests: )(?<left>[0-9]{1,6})",
            "Harvests Left: 1", "Remaining Harvests: 4");
    static final TextPattern VACUUM_PESTS = TextPattern.anchored(
            "item.slot_label.vacuum_pests", "Pests",
            "(?:Pests (?:in (?:the |your )?Bag|Stored|Collected)|Bagged Pests|Pests): (?<pests>" + COUNT + ")",
            "Pests in Bag: 1,234", "Pests Stored: 39");
    static final TextPattern LISTED = TextPattern.of(
            "item.slot_label.listed",
            "(?:(?:Seller|Auctioneer|Starting bid|Top bid|Buy it now|Trading with|Offered by): .+|(?:In Trade|Click to inspect!))",
            "Seller: Alex", "Trading with: Sam");
    static final TextPattern SKYBLOCK_LEVEL = TextPattern.anchored(
            "menu.slot_label.skyblock_level", "SkyBlock Level",
            "(?:Your )?SkyBlock Level: (?=\\[[0-9]+\\]$|[0-9]+$)\\[?(?<level>[0-9]{1,4})\\]?",
            "SkyBlock Level: 42", "Your SkyBlock Level: [310]");
    static final TextPattern BESTIARY_FAMILY = TextPattern.anchored(
            "menu.slot_label.bestiary_family", "➜",
            PAGE + "(?:(?:Fishing )?Bestiary|Fishing) ➜ [^ ].*",
            "Bestiary ➜ Hub", "(1/2) Fishing Bestiary ➜ Sea Creatures");
    static final TextPattern BESTIARY_COMPLETE = TextPattern.anchored(
            "menu.slot_label.bestiary_complete", "100",
            "(?:Overall )?Progress: 100(?:[.]0+)?%",
            "Overall Progress: 100%", "Progress: 100.0%");
    static final TextPattern UPGRADE_MENU = TextPattern.anchored(
            "menu.slot_label.upgrade_menu", "Upgrades",
            "(?:Crop|Greenhouse) Upgrades",
            "Crop Upgrades", "Greenhouse Upgrades");
    static final TextPattern UPGRADE_TIER = TextPattern.anchored(
            "menu.slot_label.upgrade_tier", "Current Tier:",
            "Current Tier: (?<tier>[0-9]{1,3})/(?<max>[1-9][0-9]{0,2})",
            "Current Tier: 3/5", "Current Tier: 10/10");
    static final TextPattern TUNING_STAT = TextPattern.anchored(
            "menu.slot_label.tuning_stat", "Points",
            "(?:Points(?: (?:Assigned|Allocated))?|Assigned Points|Tuning Points): (?<points>" + COUNT + ")",
            "Points: 4", "Points Assigned: 35");
    static final TextPattern TUNING_UNASSIGNED = TextPattern.anchored(
            "menu.slot_label.tuning_unassigned", "Unassigned",
            "Unassigned (?:Tuning )?Points: (?<points>" + COUNT + ")",
            "Unassigned Points: 3", "Unassigned Tuning Points: 12");
    static final TextPattern GUIDE = TextPattern.anchored(
            "menu.slot_label.guide", "Guide",
            PAGE + "(?:(?:SkyBlock )?Guide ➜ [^ ].*|(?<stones>Power Stones Guide))",
            "Guide ➜ Farming", "Power Stones Guide");
    static final TextPattern GUIDE_MARK = TextPattern.of(
            "menu.slot_label.guide_mark",
            "(?<mark>[✔✓✖✗✘]) .+",
            "✔ Craft a Pickaxe", "✖ Reach Combat V");
    static final TextPattern STONE_LEARNED = TextPattern.anchored(
            "menu.slot_label.stone_learned", "Learned:",
            "Learned: (?:(?<yes>Yes)|Not Yet)",
            "Learned: Yes", "Learned: Not Yet");
    static final TextPattern UPGRADES_TAB = TextPattern.anchored(
            "menu.slot_label.upgrades_tab", "Account",
            "Account (?:&|and) Profile Upgrades",
            "Account & Profile Upgrades", "Account and Profile Upgrades");
    static final TextPattern UPGRADE_STATE = TextPattern.of(
            "menu.slot_label.upgrade_state",
            "(?i)(?:(?<maxed>maxed(?: out)?|maximum level reached)"
                    + "|(?<upgrading>upgrading(?:[.]{3}|: .+)?|in progress)"
                    + "|(?<claimable>claimable|click to claim(?: upgrade)?))!?",
            "MAXED!", "Upgrading...", "Click to claim!");
    static final TextPattern DUNGEON_MENU = TextPattern.of(
            "menu.slot_label.dungeon_menu",
            "(?:Dungeon Classes|(?:The )?Catacombs)",
            "Dungeon Classes", "The Catacombs");
    static final TextPattern CLASS_LEVEL = TextPattern.anchored(
            "menu.slot_label.class_level", "[Lvl ",
            "\\[Lvl (?<level>[0-9]{1,3})\\] (?:Mage|Healer|Berserk(?:er)?|Archer|Tank|(?:The )?Catacombs)",
            "[Lvl 30] Archer", "[Lvl 22] Mage");
    static final TextPattern CATACOMBS = TextPattern.anchored(
            "menu.slot_label.catacombs", "Catacombs",
            "(?:The )?Catacombs(?: Level:)? (?<level>" + LEVEL + ")",
            "Catacombs XXX", "The Catacombs Level: 24");
    static final TextPattern LEVEL_SUFFIX = TextPattern.anchored(
            "menu.slot_label.level_suffix", " ",
            ".+ (?<level>" + LEVEL + ")",
            "Zombie IX", "Sea Walker 12");
    static final TextPattern BAZAAR_BOOK = TextPattern.anchored(
            "menu.slot_label.bazaar_book", " ",
            "(?!(?:BUY|SELL) ).+ (?<level>" + ROMAN + ")",
            "Sharpness V", "Ultimate Wise IV");

    static final List<TextPattern> ALL = List.of(
            KUUDRA_KEY, DUNGEON_POTION, RANCHER_SPEED, EVOLVING_BONUS, EGG_DISTANCE, LARVA_HARVESTS,
            VACUUM_PESTS, LISTED, SKYBLOCK_LEVEL, BESTIARY_FAMILY, BESTIARY_COMPLETE, UPGRADE_MENU,
            UPGRADE_TIER, TUNING_STAT, TUNING_UNASSIGNED, GUIDE, GUIDE_MARK, STONE_LEARNED, UPGRADES_TAB,
            UPGRADE_STATE, DUNGEON_MENU, CLASS_LEVEL, CATACOMBS, LEVEL_SUFFIX,
            BAZAAR_BOOK);
}
