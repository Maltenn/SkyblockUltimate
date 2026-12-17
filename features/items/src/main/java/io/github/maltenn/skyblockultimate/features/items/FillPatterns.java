package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Unverified examples until both product buttons have been recorded. */
final class FillPatterns {
    private FillPatterns() {}

    private static final String NUMBER = "\\d[\\d,]*(?:\\.\\d+)?[km]?";
    static final TextPattern TOP = TextPattern.of("items.bazaar_top_order",
            "(?i)[•·–-]?\\s*(?<price>" + NUMBER + ")\\s+coins?(?:\\s+(?:each|per unit))?"
                    + "\\s*[|·–-]\\s*(?<amount>" + NUMBER + ")\\s*x\\s+(?:in|from)\\s+"
                    + "(?<orders>\\d[\\d,]*)\\s+(?:orders?|offers?)",
            "• 1,023.4 coins each | 2,140x in 8 orders", "- 7.2 coins per unit · 96x from 1 offer");
}
