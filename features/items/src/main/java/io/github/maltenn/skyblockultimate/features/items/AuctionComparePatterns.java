package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Feature-local until the listing and purchase screens have been recorded. */
public final class AuctionComparePatterns {
    private AuctionComparePatterns() {}

    private static final String AMOUNT = "(?<coins>[0-9]{1,3}(?:,[0-9]{3}){1,5}|[0-9]{1,18}) coins?";
    public static final TextPattern BIN = TextPattern.of("menu.ah_compare.bin",
            "Buy it now: " + AMOUNT, "Buy it now: 750 coins", "Buy it now: 3,400,000 coins");
    public static final TextPattern BID = TextPattern.of("menu.ah_compare.bid",
            "(?<kind>Starting bid|Top bid): " + AMOUNT, "Starting bid: 500 coins", "Top bid: 12,500 coins");
    public static final TextPattern VIEW_PRICE = TextPattern.of("menu.ah_compare.view_price",
            "Price: " + AMOUNT, "Price: 100 coins", "Price: 45,000 coins");
    public static final TextPattern COST = TextPattern.of("menu.ah_compare.cost",
            "Cost: " + AMOUNT, "Cost: 9,000 coins", "Cost: 1,000,000 coins");
    public static final TextPattern SEARCH_TITLE = TextPattern.of("menu.ah_compare.search_title",
            "Auctions: \"(?<term>[^\"]+)\"?", "Auctions: \"bow\"", "Auctions: \"aspect of the dr");
    public static final TextPattern CONFIRM_TITLE = TextPattern.of("menu.ah_compare.confirm_title",
            "Confirm Purchase *", "Confirm Purchase", "Confirm Purchase ");
    public static final List<TextPattern> ALL = List.of(BIN, BID, VIEW_PRICE, COST, SEARCH_TITLE, CONFIRM_TITLE);
}
