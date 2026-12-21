package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class FillPatterns {
    private FillPatterns() {}

    private static final String NUMBER = "\\d[\\d,]*(?:\\.\\d+)?[km]?";
    /** Source: Skyblocker BazaarOrderTracker.java (ORDER_PATTERN, "- " lines in the Create Buy Order and Create Sell Offer lore); OBSERVED */
    static final TextPattern TOP = TextPattern.of("items.bazaar_top_order",
            "(?i)[•·–-]?\\s*(?<price>" + NUMBER + ")\\s+coins?(?:\\s+(?:each|per unit))?"
                    + "\\s*[|·–-]\\s*(?<amount>" + NUMBER + ")\\s*x\\s+(?:in|from)\\s+"
                    + "(?<orders>\\d[\\d,]*)\\s+(?:orders?|offers?)",
            "• 1,023.4 coins each | 2,140x in 8 orders", "- 7.2 coins per unit · 96x from 1 offer",
            "- 1,023.4 coins each | 2,140x in 8 orders", "- 5.1 coins each | 64x from 1 offer");
}
