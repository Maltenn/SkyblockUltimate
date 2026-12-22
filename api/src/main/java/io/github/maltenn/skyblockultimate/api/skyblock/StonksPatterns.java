package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Richard's paper and server confirmations. Shared with the domain pattern catalogue. */
@Experimental
public final class StonksPatterns {
    private StonksPatterns() {}

    private static final String NUMBER = "(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)";
    private static final String COINS = "(?<amount>" + NUMBER + ") Coins";
    private static final String STOCK = " - (?:Stock of Stonks x(?<after>[0-9]+)|(?<before>[0-9]+)x Stock of Stonks"
            + "|Stock of Stonks (?<suffix>[0-9]+)x)";

    public static final TextPattern TITLE = TextPattern.of("menu.stonks.title", "Stonks Auction", "Stonks Auction");
    public static final TextPattern RANK = TextPattern.of("lore.stonks.rank", "\\S TOP (?<rank>" + NUMBER + ")" + STOCK,
            "▶ TOP 5,000 - Stock of Stonks x2", "▶ TOP 100 - Stock of Stonks x25");
    public static final TextPattern EVERYONE = TextPattern.of("lore.stonks.everyone", "\\S EVERYONE ELSE" + STOCK,
            "▶ EVERYONE ELSE - Stock of Stonks x1");
    public static final TextPattern MINIMUM = TextPattern.of("lore.stonks.minimum", " *Minimum Bid: " + COINS,
            "   Minimum Bid: 2,400,002 Coins");
    public static final TextPattern BID = TextPattern.of("lore.stonks.bid", "Your current bid: (?:None|" + COINS + ")",
            "Your current bid: None", "Your current bid: 2,500,500 Coins");
    public static final TextPattern POSITION = TextPattern.of("lore.stonks.position",
            "Your current position: (?:None|#?(?<position>" + NUMBER + "))", "Your current position: None");
    public static final TextPattern ENDS = TextPattern.of("lore.stonks.ends",
            "Auction ends in (?<duration>(?:[0-9]+[dhms] ?){1,4})", "Auction ends in 4h 32m", "Auction ends in 00m 0s");
    public static final TextPattern PLACED = TextPattern.anchored("chat.stonks.placed", "placed your Stonk bid",
            "Successfully placed your Stonk bid of " + COINS + "!", "Successfully placed your Stonk bid of 2,000,002 Coins!");
    public static final TextPattern RAISED = TextPattern.anchored("chat.stonks.raised", "increased your Stonk bid",
            "Successfully increased your Stonk bid by " + COINS + "!",
            "Successfully increased your Stonk bid by 200,000 Coins!");

    public static final List<TextPattern> ALL = List.of(TITLE, RANK, EVERYONE, MINIMUM, BID, POSITION, ENDS, PLACED, RAISED);
}
