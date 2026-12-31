package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** What the player paid at the Bazaar and the Auction House, and coins that came back from an order. */
final class BuyPatterns {
    private static final String COINS = "(?<coins>\\d[\\d,]*(?:\\.\\d+)?[kKmMbB]?) coins?";

    /** Source: SBU raw recordings (not committed), SkyHanni BazaarApi.kt (inventory.bazaar.transaction); VERIFIED */
    static final TextPattern BAZAAR = TextPattern.anchored("chat.everyday.bazaar_paid", "[Bazaar]",
            "\\[Bazaar\\] (?:Bought|Buy Order Setup!) [\\d,.]+[kKmM]?x .+ for " + COINS + "[!.]?",
            "[Bazaar] Bought 1x Small Storage for 3,999.5 coins!",
            "[Bazaar] Buy Order Setup! 50x Enchanted Iron Ingot for 26,085 coins.");

    /** Source: SBU raw recordings (not committed), SkyHanni BazaarOrderApi.kt; VERIFIED */
    static final TextPattern REFUND = TextPattern.anchored("chat.everyday.bazaar_refund", "[Bazaar]",
            "\\[Bazaar\\] (?:Buy Order )?Cancelled! Refunded " + COINS + "(?: from cancelling Buy Order)?[!.]?",
            "[Bazaar] Cancelled! Refunded 12,345 coins from cancelling Buy Order!",
            "[Bazaar] Buy Order Cancelled! Refunded 320 coins!");

    /** Source: SkyHanni CakeTracker.kt cake.purchased, which reads one item only; OBSERVED for that one */
    static final TextPattern AUCTION = TextPattern.anchored("chat.everyday.auction_paid", "You purchased ",
            " *You purchased .+ for " + COINS + "! *",
            "You purchased New Year Cake (Year 143) for 2,000,000 coins!");

    private BuyPatterns() {}
}
