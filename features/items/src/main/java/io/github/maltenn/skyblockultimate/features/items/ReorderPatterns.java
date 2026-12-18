package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ReorderPatterns {
    private ReorderPatterns() {}

    private static final String COUNT = "(?:.* )?(?<amount>[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)x ";
    /** Source: SkyHanni BazaarCancelledBuyOrderClipboard.kt and BazaarApi.kt, Skyblocker ReorderHelper.java; OBSERVED */
    static final TextPattern OPTIONS = TextPattern.of("menu.items.bazaar_order_options", "Order options", "Order options");
    /** Source: SkyHanni BazaarCancelledBuyOrderClipboard.kt; OBSERVED */
    static final TextPattern BUTTON = TextPattern.of("items.bazaar_cancel_button", "(?i).*Cancel Order.*", "Cancel Order");
    /** Source: SkyHanni BazaarCancelledBuyOrderClipboard.kt; OBSERVED */
    static final TextPattern MISSING = TextPattern.of("items.bazaar_cancel_missing", COUNT + "missing items[.]",
            "from 50x missing items.", "22x missing items.", "coins from 2,000x missing items.");
    /** Source: Skyblocker ReorderHelper.java (examples inferred from regex); OBSERVED */
    static final TextPattern ITEMS = TextPattern.of("items.bazaar_cancel_items", COUNT + "items[.]",
            "64x items.", "1,520x items.");
    /** Source: SkyHanni BazaarCancelledBuyOrderClipboard.kt; OBSERVED */
    static final TextPattern BLOCKED = TextPattern.of("items.bazaar_cancel_blocked",
            "Cannot cancel order while there are", "Cannot cancel order while there are");
    /** Source: SkyHanni BazaarApi.kt; OBSERVED */
    static final TextPattern OFFER = TextPattern.of("menu.items.bazaar_offer_price",
            "At what price are you selling[?]", "At what price are you selling?");
    /** Source: SkyHanni SignUtils.kt isBazaarSign; OBSERVED */
    static final TextPattern AMOUNT = TextPattern.of("items.bazaar_sign_amount", "Enter amount", "Enter amount");
    /** Source: SkyHanni SignUtils.kt isBazaarSign; OBSERVED */
    static final TextPattern SIDE = TextPattern.of("items.bazaar_sign_side", "to (?<side>order|sell)", "to order", "to sell");

    static final List<TextPattern> ALL = List.of(OPTIONS, BUTTON, MISSING, ITEMS, BLOCKED, OFFER, AMOUNT, SIDE);
}
