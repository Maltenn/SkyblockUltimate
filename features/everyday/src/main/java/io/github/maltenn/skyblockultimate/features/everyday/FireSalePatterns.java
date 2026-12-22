package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class FireSalePatterns {
    private FireSalePatterns() {}

    /** Source: live 2026-12-14, SkyHanni TabListRenderer.kt tablist.firesaletitle; VERIFIED */
    static final TextPattern HEADER = TextPattern.of("tab.fire_sale.header",
            "Fire Sales: \\((?<count>\\d+)\\)", "Fire Sales: (1)", "Fire Sales: (2)");

    /** Source: live 2026-12-14, Skyblocker FireSaleWidget.java; VERIFIED */
    static final TextPattern STOCK = TextPattern.of("tab.fire_sale.stock",
            "(?<item>.+): (?<left>(?:\\d+(?:,\\d{3})*)?)/(?<total>\\d+(?:\\.\\d+)?)(?<k>[kK]?)",
            "Sled Penguin: 1256/3k", "Sled Penguin: 1255/3k", "Penguin: /2.5k", "Hat: Red: 1,234/2000");

    /** Source: live 2026-12-17, Skyblocker FireSaleWidget.java; OBSERVED hours, other units UNVERIFIED (no reference). */
    static final TextPattern TIME = TextPattern.of("tab.fire_sale.time",
            "(?i)(?=\\d)(?:(?<days>\\d+)d)?(?: *(?<hours>\\d+)h)?(?: *(?<minutes>\\d+)m)?(?: *(?<seconds>\\d+)s)?",
            "45h", "2d 4h", "12m 30s");

    /** Source: live 2026-12-17, Skyblocker FireSaleWidget.java; VERIFIED for hours */
    static final TextPattern STARTS = TextPattern.of("tab.fire_sale.starts",
            "(?i)Start(?:s|ing) in: (?<time>" + TIME.regex() + ")",
            "Starts in: 45h", "Starts in: 43h", "Starting in: 44h");
}
