package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class ItemPatterns {
    private ItemPatterns() {}

    /** Source: SkyHanni ItemUtils.kt (isSoulbound, isCoopSoulbound); OBSERVED */
    static final TextPattern SOULBOUND = TextPattern.of("items.soulbound",
            "\\* (?:Co-op )?Soulbound \\*", "* Soulbound *", "* Co-op Soulbound *");

    /** Source: SkyHanni MinionCraftHelper.kt; OBSERVED */
    static final TextPattern MINION_ID = TextPattern.of("items.minion_id",
            ".+_GENERATOR_([0-9]{1,3})", "COBBLESTONE_GENERATOR_1", "WHEAT_GENERATOR_12");
    /** Source: Skyblocker CollectionAdder.java; OBSERVED */
    static final TextPattern LEVELLED = TextPattern.of("menu.items.levelled",
            "[A-Za-z0-9_' -]+ (?<level>[IVXLCDM]+|[0-9]{1,3})", "Wheat IX", "Combat 50");
    /** Source: no reference; UNVERIFIED (broad fallback behind the menu type check) */
    static final TextPattern STORAGE_TITLE = TextPattern.of("menu.items.storage_title",
            "(?i).*\\b(?:chest|backpack|sack|vault|storage)\\b.*", "Personal Vault", "Ender Chest (1/9)");
    /** Source: Skyblocker ChestValue.java and SkyHanni InstanceChestAPI.kt; OBSERVED */
    static final TextPattern REWARD_CHEST_TITLE = TextPattern.of("menu.items.reward_chest_title",
            "(?:Wood|Gold|Diamond|Emerald|Obsidian|Bedrock)(?: Chest)?|(?<kuudra>Paid|Free) Chest(?: Chest)?",
            "Gold Chest", "Bedrock", "Paid Chest", "Free Chest Chest");
    /** Source: Skyblocker ChestValue.java; OBSERVED */
    static final TextPattern REWARD_CHEST_BUTTON = TextPattern.of("menu.items.reward_chest_button",
            "Open Reward Chest", "Open Reward Chest");
    /** Source: SkyOcean StoragePreview.kt, ItemHighlighter.kt (locked forms "Locked Page" and
     *  Skyblocker AbstractContainerScreenMixin "Locked Backpack Slot N" correctly stay unmatched); OBSERVED */
    static final TextPattern PAGE_NAME = TextPattern.of("menu.items.storage_icon",
            "(?i)(?:Ender Chest Page|Backpack Slot) [0-9]+.*", "Ender Chest Page 2", "Backpack Slot 3");
    /** Source: Skyblocker BitsHelper.java; OBSERVED */
    static final TextPattern BITS_COST = TextPattern.of("items.cookie.bits_cost",
            "([0-9][0-9,]{0,17}) Bits", "5,000 Bits", "10 Bits");
    private static final String AMOUNT = "((?:\\d{1,3}(?:,\\d{3})+|\\d+)(?:\\.\\d+)?[kKmMbB]?)";
    private static final String RATIO = ":\\s*" + AMOUNT + "\\s*/\\s*" + AMOUNT;
    /** Source: Skyblocker ItemUtils.java (FUEL_PREDICATE, lore line "Fuel: "); OBSERVED */
    static final TextPattern DRILL = TextPattern.of("items.fuel.drill", "(?i)Fuel" + RATIO,
            "Fuel: 5,395/10k", "Fuel: 3,000/3k", "Fuel: 1,234/3k", "Fuel: 0.75k / 1.5M");
    /** Source: no reference; UNVERIFIED (no reference, item data or recording shows this lore line;
     *  Skyblocker reads only the pickonimbus_durability item value) */
    static final TextPattern PICK = TextPattern.of("items.fuel.pick",
            "(?i)(?:Durability|Uses(?: Remaining)?)" + RATIO, "Durability: 490/2,500", "Uses Remaining: 490/3k");
    /** Source: Skyblocker WardrobeKeybinds.java, SkyHanni EquipmentWardrobeApi.kt; OBSERVED */
    static final TextPattern EQUIPMENT_SETS = TextPattern.of("menu.items.equipment_sets",
            "(?:\\(\\d+/\\d+\\) )?Equipment Sets(?: \\(\\d+/\\d+\\))?", "Equipment Sets", "(1/2) Equipment Sets", "(1/3) Equipment Sets");
    /** Source: SkyHanni OwnInventoryData.kt (item "Confirm" in "Confirm Purchase"); OBSERVED */
    static final TextPattern CONFIRM = TextPattern.of("menu.items.confirm_purchase_button", "Confirm", "Confirm");
    /** Source: SkyHanni TradeValue.kt; OBSERVED */
    static final TextPattern LUMP_SUM = TextPattern.of("menu.trade.lump_sum", "Lump-sum amount", "Lump-sum amount");
    /** Source: Skyblocker BazaarOrderTracker.java; OBSERVED */
    static final TextPattern CREATE_BUY = TextPattern.of("menu.items.create_buy", ".*Create Buy Order.*", "Create Buy Order");
    /** Source: Skyblocker BazaarOrderTracker.java; OBSERVED */
    static final TextPattern CREATE_SELL = TextPattern.of("menu.items.create_sell", ".*Create Sell Offer.*", "Create Sell Offer");
    /** Source: Skyblocker radialMenu/menus/WardrobeMenu.java; OBSERVED */
    static final TextPattern NAVIGATION = TextPattern.of("menu.items.navigation",
            "(?i)Go Back|Close|Next Page|Previous Page", "Go Back", "Close", "Next Page", "Previous Page");
    /** Source: live recordings 2026-12-14 to 2026-12-21 (an arrow in Pets, Accessory Bag, Auctions Browser and others); VERIFIED */
    static final TextPattern NEXT_PAGE = TextPattern.of("menu.page.next", "Next Page", "Next Page");
    /** Source: live recordings 2026-12-14 to 2026-12-21 (an arrow, as above); VERIFIED */
    static final TextPattern PREVIOUS_PAGE = TextPattern.of("menu.page.previous", "Previous Page", "Previous Page");
    /** Source: live recordings 2026-12-14 to 2026-12-21 (a head in Ender Chest and backpack pages); VERIFIED */
    static final TextPattern NEXT_STORAGE_PAGE = TextPattern.of("menu.page.next_storage", "Next Page →", "Next Page →");
    /** Source: live recordings 2026-12-14 to 2026-12-21 (a head, as above); VERIFIED */
    static final TextPattern PREVIOUS_STORAGE_PAGE = TextPattern.of("menu.page.previous_storage", "← Previous Page",
            "← Previous Page");
    /** Source: SkyHanni PageScrolling.kt (menus it never turns a page in); OBSERVED */
    static final TextPattern PLAIN_CHEST = TextPattern.of("menu.page.plain_chest", "(?:Large )?Chest", "Chest", "Large Chest");
    /** Source: Skyblocker EventCalendarLookup.java; OBSERVED */
    static final TextPattern BONUS = TextPattern.of("items.wiki.bonus", "Bonus (?<event>.+)", "Bonus Fishing Festival");
    /** Source: Skyblocker EventCalendarLookup.java; OBSERVED */
    static final TextPattern ELECTION = TextPattern.of("items.wiki.election",
            "Election Booth Opens|Election Over!", "Election Booth Opens", "Election Over!");
    /** Source: live recording 2026-12-17 (Instant Buy menu); VERIFIED */
    static final TextPattern INVENTORY = TextPattern.of("items.bazaar.fill_inventory",
            "(?i)(?=.*fill).*inventory.*", "Fill my inventory!");
    /** Source: live recording 2026-12-17 (Instant Buy menu); VERIFIED */
    static final TextPattern STACK = TextPattern.of("items.bazaar.stack", "(?i).*stack.*", "Buy a stack!");
    /** Source: 2026-12-14-menus.jsonl.gz (wardrobe loadout lore, "Helmet: ..." lines); VERIFIED */
    static final TextPattern LABEL = TextPattern.of("menu.loadout.label",
            "(?<field>Helmet|Pet): *(?<value>.+)", "Helmet: None", "Pet: [Lvl 1] Bee", "Helmet: Ancient Necron's Helmet ✪✪✪✪✪",
            "Helmet: Geometric Diamond Froggles");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern MINION_UPGRADE = TextPattern.of("menu.minion.upgrade",
            "(?i)next.*|.*(?:upgrade|quick craft).*", "Quick Craft", "Next Tier", "Upgrade");
    /** Source: SkyHanni TabWidget.kt (Minions: used/max), live recording 2026-12-14 ("Minions: 31/31"); VERIFIED.
     *  Matches the widget header value after "Minions:". */
    static final TextPattern MINION_SLOTS = TextPattern.of("tab.minions.slots",
            " *([0-9,]+) */ *([0-9,]+) *", "31/31", "1/25", "12 / 30", "668/798");
}
