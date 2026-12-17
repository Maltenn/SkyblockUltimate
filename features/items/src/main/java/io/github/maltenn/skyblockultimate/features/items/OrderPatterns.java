package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Provisional plain-text readings until solo and co-op recordings are available. */
public final class OrderPatterns {
    private OrderPatterns() {}

    private static final String NUM = "[0-9][0-9,]*(?:\\.[0-9]+)?[kKmM]?";
    private static final String AMT = "(?<amount>" + NUM + ")x";
    private static final String GOODS = AMT + " (?<item>.+?)";
    private static final String COST = "(?<coins>" + NUM + ") coins?";
    private static final String UNIT = "(?<price>" + NUM + ") coins? (?:each|per unit)";
    private static final String SIDE = "(?<side>Buy Order|Sell Offer)";

    static final TextPattern MENU = TextPattern.of("menu.items.bazaar_orders",
            "(?<kind>Your|Co-op|\\(Co-op\\)) Bazaar Orders",
            "Your Bazaar Orders", "Co-op Bazaar Orders", "(Co-op) Bazaar Orders");
    static final TextPattern NAME = TextPattern.of("items.bazaar_order_name",
            "(?<side>BUY|SELL) (?<product>.+)", "BUY Wheat", "SELL Enchanted Clay");
    static final TextPattern AMOUNT = TextPattern.of("items.bazaar_order_amount",
            "(?i)(?:Order|Offer) amount: " + AMT + "(?: .+)?",
            "Order amount: 64x", "Offer amount: 1,520x Clay");
    static final TextPattern FILLED = TextPattern.of("items.bazaar_order_filled",
            "Filled: (?<filled>" + NUM + ")\\s*/\\s*(?<total>" + NUM + ")"
                    + "(?:\\s*\\(?(?:(?<full>100(?:\\.0+)?)|\\d{1,2}(?:\\.\\d+)?)%\\)?)?!?",
            "Filled: 24/64 (37.5%)", "Filled: 1.2k/1.5k (80%)", "Filled: 2.1M/2.1M 100%!", "Filled: 3/4");
    static final TextPattern PRICE = TextPattern.of("items.bazaar_order_price",
            "Price per unit: (?<price>" + NUM + ") coins?", "Price per unit: 5.3 coins", "Price per unit: 1 coin");
    static final TextPattern CLAIM = TextPattern.of("items.bazaar_order_claim",
            "(?i)(?:(?:To claim|Claimable|Items to claim|Coins to claim): )?(?<claim>" + NUM
                    + ")(?<unit>x(?: .+?)?| items?| coins?)(?: (?:to claim|ready to claim)[!.]?)?",
            "To claim: 12x Wheat", "1,234.5 coins to claim!", "Claimable: 6 items");
    static final TextPattern OWNER = TextPattern.of("items.bazaar_order_owner",
            "(?:Owner|Placed by|Order by|Offer by): (?:\\[[^]]+] )?(?<owner>\\w{1,16})",
            "Owner: BlueJay", "Placed by: [VIP] Cloud9");
    static final TextPattern EXPIRY = TextPattern.of("items.bazaar_order_expiry",
            "(?i)(?:(?:Order |Offer )?(?<expired>expired)|Expires(?: in)?:? "
                    + "(?=\\d)(?:(?<days>\\d+)d *)?(?:(?<hours>\\d+)h *)?"
                    + "(?:(?<minutes>\\d+)m *)?(?:(?<seconds>\\d+)s)?)[!.]?",
            "Expires in 6h 15m", "Order expired!", "Expires: 1d 2h 3m 4s");

    static final TextPattern SETUP = chat("setup", SIDE + " Setup! " + GOODS + " for " + COST + "[!.]?",
            "Buy Order Setup! 64x Wheat for 320 coins!", "Sell Offer Setup! 8x Red Sand for 1,012.8 coins.");
    static final TextPattern NOTICE = chat("filled", "(?:Your )?" + SIDE + " for " + GOODS
                    + " (?:was|has been) filled[!.]?",
            "Your Buy Order for 64x Wheat was filled!", "Your Sell Offer for 8x Red Sand has been filled!");
    static final TextPattern BUY_CLAIM = chat("claimed_buy", "Claimed " + GOODS
                    + " worth " + COST + " (?:bought at |at |\\()" + UNIT + "\\)?[!.]?",
            "Claimed 64x Wheat worth 320 coins bought at 5 coins each!",
            "Claimed 3x Coal worth 33.6 coins (11.2 coins per unit).");
    static final TextPattern SELL_CLAIM = chat("claimed_sell", "Claimed " + COST
                    + " from selling " + GOODS + " (?:at |\\()" + UNIT + "\\)?[!.]?",
            "Claimed 150 coins from selling 5x Clay at 30 coins each!",
            "Claimed 8.4 coins from selling 2x Wheat (4.2 coins per unit).");
    static final TextPattern BUY_CANCEL = chat("cancelled_buy", "Buy Order Cancelled! Refunded " + COST + "[!.]?",
            "Buy Order Cancelled! Refunded 320 coins!", "Buy Order Cancelled! Refunded 1,230.8 coins.");
    static final TextPattern SELL_CANCEL = chat("cancelled_sell", "Sell Offer Cancelled! Refunded " + GOODS + "[!.]?",
            "Sell Offer Cancelled! Refunded 6x Wheat!", "Sell Offer Cancelled! Refunded 21x Enchanted Sand.");
    static final TextPattern FLIP = chat("flipped", "(?:Order Flipped! |Flipped )" + GOODS
                    + " (?:for an expected profit of |\\(Expected profit: )(?<profit>" + NUM + ") coins?\\)?[!.]?",
            "Flipped 64x Wheat for an expected profit of 12.8 coins!",
            "Order Flipped! 20x Gold Ingot (Expected profit: 140 coins)");

    static final List<TextPattern> CHAT = List.of(SETUP, NOTICE, BUY_CLAIM, SELL_CLAIM, BUY_CANCEL, SELL_CANCEL, FLIP);
    public static final List<TextPattern> ALL = List.of(MENU, NAME, AMOUNT, FILLED, PRICE, CLAIM, OWNER, EXPIRY,
            SETUP, NOTICE, BUY_CLAIM, SELL_CLAIM, BUY_CANCEL, SELL_CANCEL, FLIP);

    private static TextPattern chat(String key, String regex, String first, String second) {
        return TextPattern.anchored("chat.bazaar." + key, "[Bazaar]", "(?i)\\[Bazaar] " + regex,
                "[Bazaar] " + first, "[Bazaar] " + second);
    }

    static double number(String text) {
        return text == null || text.isEmpty() ? 0 : abbreviated(text.replace(",", ""));
    }

    private static double abbreviated(String text) {
        if (text.isEmpty()) return 0;
        int multiplier = switch (Character.toLowerCase(text.charAt(text.length() - 1))) {
            case 'k' -> 1000;
            case 'm' -> 1000000;
            default -> 1;
        };
        try {
            double value = Double.parseDouble(multiplier == 1 ? text : text.substring(0, text.length() - 1)) * multiplier;
            return value >= 0 && value < Long.MAX_VALUE ? value : 0;
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }
}
