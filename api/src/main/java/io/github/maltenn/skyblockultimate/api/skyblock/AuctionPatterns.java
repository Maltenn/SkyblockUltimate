package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Auction messages shared by the catalogue and the Everyday notices. */
@Experimental
public final class AuctionPatterns {
    private AuctionPatterns() {}

    private static final String RANK = "(?:\\[[A-Za-z][A-Za-z0-9+ -]*\\] )?";
    private static final String BUYER = RANK + "(?<buyer>\\w{1,16})";
    private static final String AMOUNT = "\\d{1,15}|\\d{1,3}(?:,\\d{3}){1,4}";
    private static final String COINS = "(?<coins>" + AMOUNT + ") coins?";

    public static final TextPattern OUTBID = TextPattern.anchored("chat.auction.outbid", "outbid you by",
            "\\[Auction\\] " + RANK + "(?<bidder>\\w{1,16}) outbid you by (?<by>" + AMOUNT
                    + ") coins? for (?<item>.+?)(?: CLICK)?",
            "[Auction] MrBaiacu outbid you by 59,083 coins for Firedust Dagger CLICK",
            "[Auction] Alex outbid you by 59,083 coins for Firedust Dagger CLICK",
            "[Auction] [MVP++] Alex outbid you by 50 coins for Hyperion CLICK");
    /** Source: no reference; UNVERIFIED */
    public static final TextPattern BID_PLACED = TextPattern.anchored("chat.auction.bid_placed", "Bid of ",
            "(?:\\[Auction\\] )?Bid of " + COINS + " placed for (?<item>.+)!",
            "Bid of 1,000,000 coins placed for Hyperion!");
    public static final TextPattern SOLD = TextPattern.anchored("chat.auction.sold", " bought ",
            "\\[Auction\\] " + BUYER + " bought (?<item>.+?) for " + COINS + "(?: CLICK)?",
            "[Auction] EuropaPlus bought Atmospheric Filter for 2,650,000 coins CLICK",
            "[Auction] Alex bought Atmospheric Filter for 2,650,000 coins CLICK",
            "[Auction] [VIP+] Alex bought Hyperion for 5 coins CLICK");
    public static final TextPattern COLLECTED = TextPattern.anchored("chat.auction.collected", "You collected ",
            "You collected " + COINS + " from selling (?<item>.+?) to " + BUYER + " in an auction!",
            "You collected 1,732,500 coins from selling [Lvl 18] Griffin to [VIP+] NottJeff in an auction!",
            "You collected 1,732,500 coins from selling [Lvl 18] Griffin to [VIP+] Alex in an auction!",
            "You collected 5 coins from selling Hyperion to Alex in an auction!");
}
