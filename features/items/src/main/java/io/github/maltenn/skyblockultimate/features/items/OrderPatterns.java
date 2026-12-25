package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

/** Order menu and chat variants after colour removal. */
public final class OrderPatterns {
    private OrderPatterns() {}

    private static final String NUM = "[0-9][0-9,]*(?:\\.[0-9]+)?[kKmMbB]?";
    private static final String AMT = "(?<amount>" + NUM + ")x";
    private static final String GOODS = AMT + " (?<item>.+?)";
    private static final String COST = "(?<coins>" + NUM + ") coins?";
    private static final String UNIT = "(?<price>" + NUM + ")(?: coins?)? (?:each|per unit)";
    private static final String SIDE = "(?<side>Buy Order|Sell Offer)";

    /** Source: SkyHanni BazaarApi.kt; OBSERVED */
    static final TextPattern MENU = TextPattern.of("menu.items.bazaar_orders",
            "(?<kind>Your|Co-op|\\(Co-op\\)) Bazaar Orders",
            "Your Bazaar Orders", "Co-op Bazaar Orders", "(Co-op) Bazaar Orders");
    static final TitleMatch MENU_TITLE = new TitleMatch(MENU);
    /** Source: SkyHanni BazaarOrderApi.kt; OBSERVED */
    static final TextPattern NAME = TextPattern.of("items.bazaar_order_name",
            "(?<side>BUY|SELL) (?<product>.+)", "BUY Magma Slug Shard", "BUY Wither Essence", "BUY Wheat", "SELL Enchanted Clay");
    /** Source: SkyHanni BazaarOrderApi.kt; OBSERVED */
    static final TextPattern AMOUNT = TextPattern.of("items.bazaar_order_amount",
            "(?i)(?:Order|Offer) amount: " + AMT + "(?: .+)?",
            "Order amount: 50x", "Order amount: 2,000x", "Offer amount: 50x",
            "Order amount: 64x", "Offer amount: 1,520x Clay");
    /** Source: SkyHanni BazaarOrderApi.kt; OBSERVED */
    static final TextPattern FILLED = TextPattern.of("items.bazaar_order_filled",
            "Filled: (?<filled>" + NUM + ")\\s*/\\s*(?<total>" + NUM + ")"
                    + "(?:\\s*\\(?(?:(?<full>100(?:\\.0+)?)|\\d{1,2}(?:\\.\\d+)?)%\\)?)?!?",
            "Filled: 26/50 (52%)", "Filled: 59/59 100%!", "Filled: 4/1.5k (0.3%)",
            "Filled: 34/1.9k (1.8%)", "Filled: 1.9k/1.9k 100%!",
            "Filled: 24/64 (37.5%)", "Filled: 1.2k/1.5k (80%)", "Filled: 2.1M/2.1M 100%!", "Filled: 3/4");
    /** Source: SkyHanni BazaarOrderApi.kt; OBSERVED */
    static final TextPattern PRICE = TextPattern.of("items.bazaar_order_price",
            "Price per unit: (?<price>" + NUM + ") coins?",
            "Price per unit: 521.7 coins", "Price per unit: 2,082.3 coins", "Price per unit: 5.3 coins", "Price per unit: 1 coin");
    /** Source: SkyHanni BazaarOrderApi.kt; OBSERVED */
    static final TextPattern CLAIM = TextPattern.of("items.bazaar_order_claim",
            "(?i)(?:(?:To claim|Claimable|Items to claim|Coins to claim): |You have )?(?<claim>" + NUM
                    + ")(?<unit>x(?: .+?)?| items?| coins?)(?: (?:to claim|ready to claim)[!.]?)?",
            "You have 1 item to claim!", "You have 6 items to claim!", "You have 20 items to claim!",
            "To claim: 12x Wheat", "1,234.5 coins to claim!", "Claimable: 6 items");
    /** Source: SkyHanni BazaarOrderApi.kt (ownerPattern); OBSERVED */
    static final TextPattern OWNER = TextPattern.of("items.bazaar_order_owner",
            "(?:By|Owner|Placed by|Order by|Offer by): (?:\\[[^]]+] )?(?<owner>\\w{1,16})",
            "By: [MVP+] hannibal2", "By: hannibal2", "Owner: BlueJay", "Placed by: [VIP] Cloud9");
    /** Heads the list of players who traded with the order. Source: SkyHanni BazaarOrderTooltip.kt; OBSERVED.
     * "Vendors:" also in the live recordings of 2026-12, closed by " + 4 others". */
    static final TextPattern PARTNERS = TextPattern.of("items.bazaar_order_partners",
            "(?:Vendors|Single vendor|Customers|Single customer):",
            "Vendors:", "Single vendor:", "Customers:", "Single customer:");
    /** Source: Skyblocker BazaarHelper.java; OBSERVED */
    static final TextPattern EXPIRY = TextPattern.of("items.bazaar_order_expiry",
            "(?i)(?:(?:Order |Offer )?(?<expired>expired)|Expires(?: in)?:? "
                    + "(?=\\d)(?:(?<days>\\d+)d *)?(?:(?<hours>\\d+)h *)?"
                    + "(?:(?<minutes>\\d+)m *)?(?:(?<seconds>\\d+)s)?)[!.]?",
            "Expires in 6h 15m", "Expired!", "Order expired!", "Expires: 1d 2h 3m 4s");

    /** Source: SBU raw recordings (not committed), SkyHanni BazaarApi.kt; VERIFIED for Buy Order, OBSERVED for Sell Offer */
    static final TextPattern SETUP = chat("setup", SIDE + " Setup! " + GOODS + " for " + COST + "[!.]?",
            "Buy Order Setup! 1x Coal for 4.4 coins.", "Buy Order Setup! 50x Enchanted Iron Ingot for 26,085 coins.",
            "Sell Offer Setup! 447,199x Spider Essence for 486,999,711 coins.",
            "Sell Offer Setup! 5x Enchanted Melon Block for 250,303 coins.",
            "Buy Order Setup! 64x Wheat for 320 coins!", "Sell Offer Setup! 8x Red Sand for 1,012.8 coins.");
    /** Source: Skysoft BazaarTrackerChat.kt (filled notice); OBSERVED */
    static final TextPattern NOTICE = chat("filled", "(?:Your )?" + SIDE + " for " + GOODS
                    + " (?:was|has been) filled[!.]?",
            "Your Buy Order for 64x Wheat was filled!", "Your Sell Offer for 8x Red Sand has been filled!");
    /** Source: SBU raw recordings (not committed), SkyHanni BazaarOrderApi.kt, Feesh InventoryItemPickupPublisher.kt; VERIFIED */
    static final TextPattern BUY_CLAIM = chat("claimed_buy", "Claimed " + GOODS
                    + " worth " + COST + " (?:bought (?:at|for) |at |\\()" + UNIT + "\\)?[!.]?",
            "Claimed 24x Nessie Shard worth 4.8M coins bought for 202k each!",
            "Claimed 640x Raw Cod worth 193,088 coins bought for 301.7 each!",
            "Claimed 64x Carrot worth 38.4 coins bought for 0.6 each!",
            "Claimed 64x Wheat worth 320 coins bought at 5 coins each!",
            "Claimed 3x Coal worth 33.6 coins (11.2 coins per unit).");
    /** Source: Skysoft BazaarTrackerChat.kt (sell claim); OBSERVED */
    static final TextPattern SELL_CLAIM = chat("claimed_sell", "Claimed " + COST
                    + " from selling " + GOODS + " (?:at |\\()" + UNIT + "\\)?[!.]?",
            "Claimed 150 coins from selling 5x Clay at 30 each!",
            "Claimed 1,234,567.8 coins from selling 2,048x Enchanted Coal at 610.5 each!",
            "Claimed 150 coins from selling 5x Clay at 30 coins each!",
            "Claimed 8.4 coins from selling 2x Wheat (4.2 coins per unit).");
    /** Source: SBU raw recordings (not committed), SkyHanni BazaarOrderApi.kt; VERIFIED */
    static final TextPattern BUY_CANCEL = chat("cancelled_buy",
            "(?=Buy Order |.* from cancelling Buy Order[!.]?$)(?:Buy Order )?Cancelled! Refunded " + COST
                    + "(?: from cancelling Buy Order)?[!.]?",
            "Cancelled! Refunded 12,345 coins from cancelling Buy Order!",
            "Buy Order Cancelled! Refunded 320 coins!", "Buy Order Cancelled! Refunded 1,230.8 coins.");
    /** Source: SkyHanni ChatFilter.kt, Feesh InventoryItemPickupPublisher.kt; OBSERVED */
    static final TextPattern SELL_CANCEL = chat("cancelled_sell",
            "(?=Sell Offer |.* from cancelling Sell Offer[!.]?$)(?:Sell Offer )?Cancelled! Refunded " + GOODS
                    + "(?: from cancelling Sell Offer)?[!.]?",
            "Cancelled! Refunded 26x Titanoboa Shard from cancelling Sell Offer!",
            "Cancelled! Refunded 1x Prosperity I from cancelling Sell Offer!",
            "Cancelled! Refunded 12x Wheat from cancelling sell offer!",
            "Sell Offer Cancelled! Refunded 6x Wheat!", "Sell Offer Cancelled! Refunded 21x Enchanted Sand.");
    /** Source: SkyHanni BazaarApi.kt; OBSERVED */
    static final TextPattern FLIP = chat("flipped", "(?:Order Flipped! |Flipped )" + GOODS
                    + " (?:for (?:an expected profit of )?|\\(Expected profit: )(?<profit>" + NUM + ") coins?(?: of total expected profit)?\\)?[!.]?",
            "Order Flipped! 5x Coal for 13.0 coins of total expected profit.",
            "Flipped 64x Wheat for an expected profit of 12.8 coins!",
            "Order Flipped! 20x Gold Ingot (Expected profit: 140 coins)");

    static final List<TextPattern> CHAT = List.of(SETUP, NOTICE, BUY_CLAIM, SELL_CLAIM, BUY_CANCEL, SELL_CANCEL, FLIP);
    public static final List<TextPattern> ALL = List.of(MENU, NAME, AMOUNT, FILLED, PRICE, CLAIM, OWNER, PARTNERS, EXPIRY,
            SETUP, NOTICE, BUY_CLAIM, SELL_CLAIM, BUY_CANCEL, SELL_CANCEL, FLIP);

    private static TextPattern chat(String key, String regex, String... examples) {
        return TextPattern.anchored("chat.bazaar." + key, "[Bazaar]", "(?i)\\[Bazaar] " + regex,
                java.util.Arrays.stream(examples).map(line -> "[Bazaar] " + line).toArray(String[]::new));
    }

    static double number(String text) {
        return text == null || text.isEmpty() ? 0 : abbreviated(text.replace(",", ""));
    }

    /** The size of the last digit shown of a shortened number: 1000 for "202k", 100,000 for "4.8M", 0 for a full one. */
    static double step(String text) {
        if (text == null || text.isEmpty() || Character.isDigit(text.charAt(text.length() - 1))) return 0;
        int dot = text.indexOf('.');
        return abbreviated("1" + text.charAt(text.length() - 1)) / Math.pow(10, dot < 0 ? 0 : text.length() - dot - 2);
    }

    private static double abbreviated(String text) {
        if (text.isEmpty()) return 0;
        int multiplier = switch (Character.toLowerCase(text.charAt(text.length() - 1))) {
            case 'k' -> 1000;
            case 'b' -> 1_000_000_000;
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
