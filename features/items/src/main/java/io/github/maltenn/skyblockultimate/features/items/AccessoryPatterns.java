package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Bag lore from the December 14 recording. Menu titles are already read by MenuTypes. */
final class AccessoryPatterns {
    private AccessoryPatterns() {}

    /** Source: recording 2026-12-14-menus; VERIFIED (bag button that shows the slot count) */
    static final TextPattern ROOM_BUTTON = TextPattern.of("menu.accessory_bag.room_button",
            "Need more room\\?", "Need more room?");

    /** Source: recording 2026-12-14-menus; VERIFIED (bag button that shows the sort order) */
    static final TextPattern SORT_BUTTON = TextPattern.of("menu.accessory_bag.sort_button", "Sort", "Sort");

    /** Source: recording 2026-12-14-menus; VERIFIED (page detail of the bag title, as MenuTypes splits it) */
    static final TextPattern PAGE = TextPattern.of("menu.accessory_bag.page",
            "(?<page>\\d{1,2})/(?<pages>\\d{1,2})", "1/1", "2/4", "10/10");

    /** Source: recording 2026-12-14-menus; VERIFIED */
    static final TextPattern POWER = TextPattern.of("menu.accessory_bag.item_power",
            "Accessory Power: \\+(?<mp>\\d{1,3}(?:,\\d{3})?)",
            "Accessory Power: +5", "Accessory Power: +12", "Accessory Power: +22", "Accessory Power: +19");

    /** Source: recording 2026-12-14-menus; VERIFIED */
    static final TextPattern SLOTS = TextPattern.of("menu.accessory_bag.slots",
            "Current Accessory Bag Slots: (?<used>\\d{1,3}(?:,\\d{3})?)/(?<total>\\d{1,3}(?:,\\d{3})?)",
            "Current Accessory Bag Slots: 129/142", "Current Accessory Bag Slots: 3/3");

    /** Source: recording 2026-12-14-menus; VERIFIED */
    static final TextPattern STAGE = TextPattern.of("menu.accessory_bag.stage",
            "(?<stage>Starter|Amateur|Intermediate|Skilled|Expert|Professional|Master) Game Stage",
            "Starter Game Stage", "Amateur Game Stage", "Intermediate Game Stage", "Skilled Game Stage",
            "Expert Game Stage", "Professional Game Stage", "Master Game Stage");

    /** The first of two lines, without its icon. Source: recording 2026-12-14_09-51-05 (28 accessories); VERIFIED */
    static final TextPattern ENRICHED = TextPattern.of("menu.accessory_bag.enriched",
            "This has been Enriched and will", "This has been Enriched and will");

    /** Source: recording 2026-12-14-menus; VERIFIED */
    static final TextPattern SPACER = TextPattern.of("menu.accessory_bag.spacer", "\\s{16,}", " ".repeat(34));

    /** Source: recording 2026-12-14-menus; VERIFIED */
    static final TextPattern CLICK = TextPattern.of("menu.accessory_bag.click",
            "(?:Shift )?(?:Left|Right)-click to [a-z ]{3,30}!",
            "Left-click to remove!", "Right-click to view recipes!", "Right-click to open!",
            "Right-click to toggle!", "Right-click to configure!", "Shift Right-click to view recipes!");

    /** Source: recording 2026-12-14-menus; VERIFIED */
    static final TextPattern SORT = TextPattern.of("menu.accessory_bag.sort",
            "▶ (?<sort>Rarity|Game Stage|Alphabetical|Upgrades First|Missing First|Configurable First)",
            "▶ Game Stage", "▶ Rarity", "▶ Missing First");
}
