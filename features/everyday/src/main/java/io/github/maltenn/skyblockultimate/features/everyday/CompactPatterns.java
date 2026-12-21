package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CompactPatterns {
    private static final String TIME = "(?<time>\\d{1,6}:[0-5]\\d(?::[0-5]\\d)?|\\d{1,6}[dhms](?: *\\d{1,6}[dhms]){0,3})";
    private static final String HINT = "(?: Press TAB or type /effects to view your active effects!)?";
    private static final String RANK = "(?:\\[[A-Za-z][A-Za-z0-9+ -]*\\] )?";
    private static final String AMOUNT = "(?<amount>\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?|\\d+(?:\\.\\d+)?)";

    /** Source: SkyHanni CompactSplashPotionMessage.kt (splash by a player, rank stripped by its cleanPlayerName); OBSERVED */
    static final TextPattern POTION_SPLASHED_BY = TextPattern.anchored("chat.everyday.potion_splashed_by", "splashed by",
            "BUFF! You were splashed by (?:\\[\\d{1,4}\\] )?(?:[^\\s\\[\\]A-Za-z0-9_] )?" + RANK + "(?<player>\\w{1,16}) with (?<name>[^!]+?)(?: for " + TIME + ")?!" + HINT,
            "BUFF! You were splashed by Alex with Poisoned Candy I!",
            "BUFF! You were splashed by Alex with Agility IV! Press TAB or type /effects to view your active effects!",
            "BUFF! You were splashed by [MVP+] Alex with Agility IV! Press TAB or type /effects to view your active effects!",
            "BUFF! You were splashed by [300] ⚡ [MVP+] Alex with Agility IV! Press TAB or type /effects to view your active effects!");
    /** Source: SkyHanni CompactBestiaryChatMessage.kt (title constant); OBSERVED */
    static final TextPattern BESTIARY_TITLE = TextPattern.anchored("chat.everyday.bestiary_title", "BESTIARY",
            " *BESTIARY *", " ".repeat(34) + "BESTIARY", "BESTIARY");
    /** Source: SkyHanni CompactBestiaryChatMessage.kt (border constant); OBSERVED
     * Skill level-ups share the border. It closes only an open bestiary block. */
    static final TextPattern BESTIARY_BORDER = TextPattern.anchored("chat.everyday.bestiary_border", "▬▬▬▬",
            " *▬{20,} *", "▬".repeat(64));
    /** Source: SkyHanni CompactBestiaryChatMessage.kt reads the shape (text, then from➡to) but gives no example; UNVERIFIED */
    static final TextPattern BESTIARY_MILESTONE = TextPattern.anchored("chat.everyday.bestiary_milestone", "➡",
            "(?<label>.*?\\S)? *(?<from>\\d{1,3})➡(?<to>\\d{1,3}) *", "  Milestone 13➡14", "Zombie 9➡10");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern PLAYER_LINE = TextPattern.anchored("chat.everyday.player_line", ": ",
            "(?:\\[|\\p{L}).*?: .*", "[MVP+] Alex: Hi", "Alex: Hello", "Party > Alex: Hi");

    /** Source: SkyHanni ShortenCoins.kt (REGEX-TEST); OBSERVED */
    static final TextPattern COINS_AUCTION_BOUGHT = TextPattern.anchored("chat.everyday.coins_auction_bought", "oins",
            "\\[Auction\\] " + RANK + "\\w{1,16} bought .+? for " + AMOUNT + " coins(?: CLICK)?",
            "[Auction] EuropaPlus bought Atmospheric Filter for 2,650,000 coins CLICK");
    /** Source: SkyHanni ShortenCoins.kt (REGEX-TEST); OBSERVED */
    static final TextPattern COINS_NPC_SOLD = TextPattern.anchored("chat.everyday.coins_npc_sold", "oins",
            "You sold .+? x\\d{1,4} for " + AMOUNT + " Coins!", "You sold Cicada Symphony Vinyl x1 for 650,000 Coins!");
    /** Source: SkyHanni ShortenCoins.kt (REGEX-TEST); OBSERVED */
    static final TextPattern COINS_ALLOWANCE = TextPattern.anchored("chat.everyday.coins_allowance", "oins",
            "ALLOWANCE! You earned " + AMOUNT + " coins!", "ALLOWANCE! You earned 50,000 coins!");
    /** Source: SkyHanni ShortenCoins.kt (REGEX-TEST); OBSERVED */
    static final TextPattern COINS_BAZAAR_SETUP = TextPattern.anchored("chat.everyday.coins_bazaar_setup", "oins",
            "\\[Bazaar\\] Sell Offer Setup! .+? for " + AMOUNT + " coins[.!]",
            "[Bazaar] Sell Offer Setup! 5x Enchanted Melon Block for 250,303 coins.");
    /** Source: SkyHanni ShortenCoins.kt (REGEX-TEST); OBSERVED */
    static final TextPattern COINS_DARK_AUCTION_BID = TextPattern.anchored("chat.everyday.coins_dark_auction_bid", "oins",
            "\\[NPC\\] Sirius: The highest bidder was \\w{1,16} with a bid of " + AMOUNT + " Coins!",
            "[NPC] Sirius: The highest bidder was LOMENJUICE with a bid of 8,620,000 Coins!");

    static final List<TextPattern> COINS = List.of(COINS_AUCTION_BOUGHT, COINS_NPC_SOLD, COINS_ALLOWANCE,
            COINS_BAZAAR_SETUP, COINS_DARK_AUCTION_BID);
    static final List<TextPattern> ALL = List.of(POTION_SPLASHED_BY, BESTIARY_TITLE, BESTIARY_BORDER,
            BESTIARY_MILESTONE, PLAYER_LINE, COINS_AUCTION_BOUGHT, COINS_NPC_SOLD, COINS_ALLOWANCE,
            COINS_BAZAAR_SETUP, COINS_DARK_AUCTION_BID);
}
