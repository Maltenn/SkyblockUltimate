package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Whole server confirmations on plain chat, distinct from auction and Bazaar notifications. */
@Experimental
public final class NpcSalePatterns {
    private NpcSalePatterns() {}

    private static final String NUMBER = "(?:[1-9]\\d{0,2}(?:,\\d{3}){1,3}|[1-9]\\d{0,9})";
    private static final String STACK = "(?<item>.+?) x(?<amount>" + NUMBER + ") for (?<coins>" + NUMBER + ") Coins!";

    public static final TextPattern SOLD = TextPattern.anchored("chat.npc.sold", "You sold ",
            "You sold " + STACK,
            "You sold Evergreen Chip x64 for 9,600,000 Coins!",
            "You sold Cicada Symphony Vinyl x1 for 50,000 Coins!",
            "You sold Cicada Symphony Vinyl x1 for 650,000 Coins!");
    public static final TextPattern BUYBACK = TextPattern.anchored("chat.npc.buyback", "You bought back ",
            "You bought back " + STACK,
            "You bought back Lucky Hoof x1 for 50,000 Coins!",
            "You bought back Lily Pad x64 for 640 Coins!");
}
