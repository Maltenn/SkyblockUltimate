package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class FillPatterns {
    private FillPatterns() {}

    private static final String NUMBER = "\\d[\\d,]*(?:\\.\\d+)?[km]?";
    /** Source: live recordings 2026-12-14 and 2026-12-17 (Create Buy Order and Create Sell Offer lore), Skyblocker BazaarOrderTracker.java; VERIFIED */
    static final TextPattern TOP = TextPattern.of("items.bazaar_top_order",
            "(?i)[•·–-]?\\s*(?<price>" + NUMBER + ")\\s+coins?(?:\\s+(?:each|per unit))?"
                    + "\\s*[|·–-]\\s*(?<amount>" + NUMBER + ")\\s*x\\s+(?:in|from)\\s+"
                    + "(?<orders>\\d[\\d,]*)\\s+(?:orders?|offers?)",
            "- 13,432,123.5 coins each | 1x in 1 order", "- 13,432,123.3 coins each | 31x in 2 orders",
            "- 13,535,048.2 coins each | 3x from 1 offer", "- 13,588,999.9 coins each | 130x from 5 offers");
}
