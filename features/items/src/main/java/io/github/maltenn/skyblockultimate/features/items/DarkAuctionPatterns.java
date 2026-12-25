package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class DarkAuctionPatterns {
    private DarkAuctionPatterns() {}

    private static final String NPC = "^\\[NPC] Sirius: ";
    private static final String COINS = "(?<coins>[1-9](?:,?[0-9]){0,17}) Coins!$";

    /** Source: SkyHanni DarkAuctionItemDisplay.kt chat.darkauction.itemdisplay.next-item; OBSERVED */
    static final TextPattern LOT = TextPattern.anchored("chat.items.dark_auction_item", "up we have",
            NPC + "(?<order>First|Next) up we have an? (?<item>[^,]+), the starting bid is " + COINS,
            "[NPC] Sirius: First up we have a Nether Artifact, the starting bid is 50,000 Coins!",
            "[NPC] Sirius: Next up we have a Protection VII Book, the starting bid is 100,000 Coins!",
            "[NPC] Sirius: Next up we have an Ender Artifact, the starting bid is 50,000 Coins!");

    /** Source: SkyHanni DarkAuctionItemDisplay.kt highest-bid and ShortenCoins.kt; OBSERVED */
    static final TextPattern SOLD = TextPattern.anchored("chat.items.dark_auction_sold", "highest bidder",
            NPC + "The highest bidder was \\w{1,16} with a bid of " + COINS,
            "[NPC] Sirius: The highest bidder was Player1 with a bid of 25,950,000 Coins!",
            "[NPC] Sirius: The highest bidder was Player2 with a bid of 8,620,000 Coins!");

    /** Source: SkyHanni DarkAuctionItemDisplay.kt highest-bid; OBSERVED */
    static final TextPattern UNSOLD = TextPattern.anchored("chat.items.dark_auction_unsold", "No one made",
            NPC + "No one made any bids!.*$",
            "[NPC] Sirius: No one made any bids!",
            "[NPC] Sirius: No one made any bids! Let's move on to the next item.");

    /** Source: SkyHanni 9.8.0 ScoreboardPattern.kt darkauction.currentitem and ScoreboardEventDarkAuction.kt (item on the next line); OBSERVED */
    static final TextPattern HEADER = TextPattern.anchored("sidebar.items.dark_auction_item", "Current Item:",
            "^Current Item:$", "Current Item:");

    static String sidebar(List<String> lines) {
        for (int i = 0; i + 1 < lines.size(); i++) {
            String line = lines.get(i).strip();
            if (line.contains(HEADER.anchor().orElseThrow()) && HEADER.compiled().matcher(line).matches()) {
                String item = lines.get(i + 1).strip();
                if (!item.isEmpty()) return item;
            }
        }
        return null;
    }

    static boolean result(String line) {
        return line.contains(SOLD.anchor().orElseThrow()) && SOLD.compiled().matcher(line).matches()
                || line.contains(UNSOLD.anchor().orElseThrow()) && UNSOLD.compiled().matcher(line).matches();
    }
}
