package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Feature-local until the listing and purchase screens have been recorded. */
public final class AuctionComparePatterns {
    private AuctionComparePatterns() {}

    private static final String AMOUNT = "(?<coins>[0-9]{1,3}(?:,[0-9]{3}){1,5}|[0-9]{1,18}) coins?";
    /** Source: SkyHanni AuctionsHighlighter.kt, AuctionHouseCopyUnderbidPrice.kt; OBSERVED */
    public static final TextPattern BIN = TextPattern.of("menu.ah_compare.bin",
            "Buy it now: " + AMOUNT,
            "Buy it now: 2,599,999,999 coins", "Buy it now: 1,000,000,000 coins", "Buy it now: 750 coins", "Buy it now: 3,400,000 coins");
    /** Source: SkyHanni AuctionsHighlighter.kt, AuctionHouseCopyUnderbidPrice.kt; OBSERVED */
    public static final TextPattern BID = TextPattern.of("menu.ah_compare.bid",
            "(?<kind>Starting bid|Top bid): " + AMOUNT,
            "Starting bid: 985,000,000 coins", "Starting bid: 200,000,000 coins", "Top bid: 67 coins",
            "Top bid: 220,000 coins", "Starting bid: 500 coins", "Top bid: 12,500 coins");
    // Skyblocker finds this line by "price:" and splits at the colon; it has no captured example.
    /** Source: Skyblocker AuctionViewScreen.java (getPriceFromTooltip); OBSERVED */
    public static final TextPattern VIEW_PRICE = TextPattern.of("menu.ah_compare.view_price",
            "Price: " + AMOUNT, "Price: 100 coins", "Price: 45,000 coins");
    /** Source: no reference (Confirm Purchase button lore); UNVERIFIED */
    public static final TextPattern COST = TextPattern.of("menu.ah_compare.cost",
            "Cost: " + AMOUNT, "Cost: 9,000 coins", "Cost: 1,000,000 coins");
    /** Source: SkyHanni MagicalPowerDisplay.kt, AuctionHouseOpenPriceWebsite.kt, AuctionHouseCopyUnderbidPrice.kt; OBSERVED */
    public static final TextPattern SEARCH_TITLE = TextPattern.of("menu.ah_compare.search_title",
            "Auctions: \"(?<term>.+?)\"?",
            "Auctions: \"ligma\"", "Auctions: \"\"sugoma\"\"", "Auctions: \"aaa\"", "Auctions: \"hyperion\"",
            "Auctions: \"Test\"", "Auctions: \"New Year Cake (Year", "Auctions: \"New Year C",
            "Auctions: \"bow\"", "Auctions: \"aspect of the dr");
    /** Source: SkyHanni OwnInventoryData.kt; OBSERVED */
    public static final TextPattern CONFIRM_TITLE = TextPattern.of("menu.ah_compare.confirm_title",
            "Confirm Purchase *", "Confirm Purchase", "Confirm Purchase ");
    public static final List<TextPattern> ALL = List.of(BIN, BID, VIEW_PRICE, COST, SEARCH_TITLE, CONFIRM_TITLE);
}
