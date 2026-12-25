package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class AuctionBrowserPatterns {
    private AuctionBrowserPatterns() {}

    /** Source: SBU raw recording 2026-12-17 (not committed), Skyblocker AuctionBrowserScreen.java; VERIFIED */
    static final TextPattern CONTROL = TextPattern.of("menu.ah_browser.control",
            "Sort|Item Tier|BIN Filter|Reset Settings|Search",
            "Sort", "Item Tier", "BIN Filter", "Reset Settings", "Search");
    /** Source: SBU raw recording 2026-12-17 (not committed), Skyblocker AuctionBrowserScreen.java; VERIFIED */
    static final TextPattern SELECTED = TextPattern.of("menu.ah_browser.selected",
            "▶ (?<option>.+)", "▶ Highest Price", "▶ Lowest Price", "▶ No filter", "▶ BIN Only");
    /** Source: SBU raw recording 2026-12-17 (not committed), Skyblocker AuctionBrowserScreen.java; VERIFIED */
    static final TextPattern MORE = TextPattern.of("menu.ah_browser.more_options",
            "And (?<n>\\d+) more options?", "And 3 more options", "And 2 more options");
    /** Source: SBU raw recording 2026-12-17 (not committed), Skyblocker AuctionBrowserScreen.java; VERIFIED */
    static final TextPattern PAGE = TextPattern.of("menu.ah_browser.page",
            "\\((?<page>[\\d,]+)/(?<pages>[\\d,]+)\\)", "(1/743)", "(3/743)", "(1/735)");
    // Nonempty term example UNVERIFIED.
    /** Source: SBU raw recording 2026-12-17 (not committed), Skyblocker AuctionBrowserScreen.java; VERIFIED */
    static final TextPattern FILTERED = TextPattern.of("menu.ah_browser.filtered",
            "Filtered: ?(?<term>.*)", "Filtered: ", "Filtered:", "Filtered: bow");
    /** Source: SBU raw recording 2026-12-17 (not committed), Skyblocker AuctionBrowserScreen.java; VERIFIED */
    static final TextPattern CATEGORY = TextPattern.of("menu.ah_browser.category",
            "(?<active>Currently browsing!)|Click to view items!", "Currently browsing!", "Click to view items!");
    /** Source: SBU raw recording 2026-12-17 (not committed), Skyblocker AuctionBrowserScreen.java; VERIFIED */
    static final TextPattern SELLER = TextPattern.of("menu.ah_browser.seller",
            "Seller: (?:(?:\\[[^\\]]+\\] )?(?<name>\\w{1,16})|Refreshing\\.\\.\\.)",
            "Seller: [MVP++] Player1", "Seller: [VIP] Player2", "Seller: Player3",
            "Seller: Refreshing...", "Seller: [MVP+] Player4");
    /** Source: SBU raw recording 2026-12-17 (not committed), Skyblocker AuctionBrowserScreen.java; VERIFIED */
    static final TextPattern ENDS = TextPattern.of("menu.ah_browser.ends",
            "Ends in: (?=\\d)(?:(?<d>\\d{1,3})d *)?(?:(?<h>\\d{1,3})h *)?"
                    + "(?:(?<m>\\d{1,3})m *)?(?:(?<s>\\d{1,3})s)?",
            "Ends in: 7d", "Ends in: 01h 05m 11s", "Ends in: 06h 26m 28s", "Ends in: 10d");
    /** Source: Skyblocker AuctionViewScreen.java; OBSERVED in the view of one auction, UNVERIFIED on a browser page (no reference) */
    static final TextPattern BUY_IN = TextPattern.of("menu.ah_browser.buy_in",
            "Can buy in: (?<time>.+)", "Can buy in: 5s", "Can buy in: 1m");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern BIDS = TextPattern.of("menu.ah_browser.bids",
            "Bids: (?<n>[\\d,]+) bids?", "Bids: 1 bid", "Bids: 2,000 bids");

    static final List<TextPattern> ALL = List.of(CONTROL, SELECTED, MORE, PAGE, FILTERED, CATEGORY,
            SELLER, ENDS, BUY_IN, BIDS);
}
