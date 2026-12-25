package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Bazaar buttons and book lists. Source: testkit recordings/live/2026-12-14-menus.jsonl.gz; VERIFIED. No reference mod reads them. */
final class BulkSalePatterns {
    private BulkSalePatterns() {}

    static final TextPattern BUTTON = TextPattern.of("menu.items.bulk_sell_button",
            "Sell (?<from>Inventory|Sacks) Now", "Sell Inventory Now", "Sell Sacks Now");
    /** Coins are before tax. A gemstone's icon glyph stands before its name. */
    static final TextPattern LINE = TextPattern.of("lore.items.bulk_sell_line",
            "\\s*(?<count>[0-9][0-9,]*)x\\s+(?<name>\\S.*?) for (?<coins>[0-9][0-9,]*(?:\\.[0-9]+)?) coins",
            " 1x Severed Hand for 7,611,697 coins", " 2x Smite VI for 0.4 coins", " 3,739x Wheat for 1,495.6 coins",
            " 196x  Fine Aquamarine Gemstone for 7,350,314 coins", " 830,097x Other items for 208,639,714 coins",
            " 833x Rabbit's Foot for 166.6 coins");
    /** After tax. */
    static final TextPattern EARN = TextPattern.of("lore.items.bulk_sell_earn",
            "You earn: (?<coins>[0-9][0-9,]*(?:\\.[0-9]+)?) coins",
            "You earn: 14,898,092 coins", "You earn: 8,213.6 coins");
    static final TextPattern REST = TextPattern.of("lore.items.bulk_sell_rest", "Other items", "Other items");
    /** One level on a book's icon: instant sell, then instant buy. Both can be missing. */
    static final TextPattern BOOK_LEVEL = TextPattern.of("lore.items.bazaar_book_level",
            "▶ (?<book>.+ [IVX]+)(?: [0-9][0-9.,]*[kMB]? \\| [0-9][0-9.,]*[kMB]?)?",
            "▶ Legion V 33.6M | 36.7M", "▶ Bobbin' Time IV 80M | 0", "▶ Turbo-Potato IV", "▶ Blast Protection VI 32 | 499");
}
