package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class BazaarLimitPatterns {
    private BazaarLimitPatterns() {}

    private static final String NUMBER = "[0-9][0-9,]*(?:\\.[0-9]+)?[kmb]?";

    /** Source: SkyHanni BazaarApi.kt (inventory.bazaar.transaction); OBSERVED */
    static final TextPattern INSTANT = TextPattern.anchored("chat.bazaar.instant", "[Bazaar]",
            "(?i)^\\[Bazaar] (?<kind>Bought|Sold) (?<amount>" + NUMBER + ")x (?<item>.+?) for "
                    + "(?<coins>" + NUMBER + ") coins?[!.]?$",
            "[Bazaar] Bought 1x Small Storage for 3,999.5 coins!", "[Bazaar] Sold 1x Coal for 4.2 coins!");
}
