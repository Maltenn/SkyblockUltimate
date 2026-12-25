package io.github.maltenn.skyblockultimate.features.foraging;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class CouponPatterns {
    private CouponPatterns() {}

    private static final String PREFIX = "menu.foraging.coupon_";
    private static final String NUMBER = "(?:[0-9]{1,3}(?:,[0-9]{3})+|[0-9]+)";
    private static final String BEFORE = "(?:(?<before>" + NUMBER + ")x? )?";
    private static final String AFTER = "(?: x(?<after>" + NUMBER + "))?";

    /** Source: SkyHanni StarlynSisterType.kt; OBSERVED */
    static final TextPattern SHOP = TextPattern.of(PREFIX + "shop", "(?<shop>Agatha|Miria)'s Shop",
            "Agatha's Shop", "Miria's Shop");
    /** Source: no reference; UNVERIFIED. Quantity forms from SkyHanni LoreCostUtils.kt. */
    static final TextPattern COST = TextPattern.of(PREFIX + "cost", BEFORE + "(?<shop>Agatha|Miria)'s Coupon" + AFTER,
            "Agatha's Coupon x20", "20x Agatha's Coupon", "20 Agatha's Coupon", "Miria's Coupon x1,250", "Agatha's Coupon");
    /** Source: no reference; UNVERIFIED. Quantity forms from SkyHanni LoreCostUtils.kt. */
    static final TextPattern MATERIAL = TextPattern.of(PREFIX + "material",
            BEFORE + "(?<name>[\\p{L}][\\p{L}0-9 '’.-]{0,79}?)" + AFTER,
            "Moonglade Talisman", "Moonglade Talisman x1", "1x Moonglade Talisman", "Starlyn Prize x2",
            "50 Safari Essence", "50,000 Undead Essence");
    /** Source: SkyHanni SkyblockCurrency.kt utils.currency.amount; OBSERVED */
    static final TextPattern COINS = TextPattern.of(PREFIX + "coins",
            "(?<amount>" + NUMBER + "(?:\\.[0-9]+)?) (?i:(?:skyblock[ _])?coins?)",
            "250,000 Coins", "29.1 Coins", "1 Coin", "1,940,000 Coins");
    /** Source: SkyHanni LoreCostUtils.kt trade.click; OBSERVED */
    static final TextPattern CLICK = TextPattern.of(PREFIX + "click",
            "(?:Left )?Click to (?:trade|buy|unlock|level up|donate|bake)!|(?<blocked>You can't afford this upgrade!)",
            "Click to trade!", "Click to buy!", "Click to unlock!", "Click to level up!", "Left Click to unlock!",
            "Click to donate!", "Click to bake!", "You can't afford this upgrade!");
    /** Source: live recording 2026-12-14; SkyHanni ItemUtils.kt isAnySoulbound; VERIFIED */
    static final TextPattern BOUND = TextPattern.of(PREFIX + "bound", "\\* (?:Co-op )?Soulbound \\*",
            "* Soulbound *", "* Co-op Soulbound *");

    static final List<TextPattern> ALL = List.of(SHOP, COST, MATERIAL, COINS, CLICK, BOUND);
}
