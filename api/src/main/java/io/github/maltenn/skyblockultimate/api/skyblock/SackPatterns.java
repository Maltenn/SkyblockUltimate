package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Sack counts and plain ShowText lines. Hover examples await a live recording. */
@Experimental
public final class SackPatterns {
    private static final String COUNT = "\\d[\\d,]{0,17}";
    /** Source: SBO Pickuplog.kt; OBSERVED */
    public static final TextPattern SUMMARY = TextPattern.anchored("chat.sacks.summary", "[Sacks]",
            "\\[Sacks\\] (?=[+-])(?:\\+(?<added>" + COUNT + ") items?(?:, (?=-)|(?=\\.)))?"
                    + "(?:-(?<removed>" + COUNT + ") items?)?\\. \\(Last \\d+s\\.\\)",
            "[Sacks] +1 item. (Last 20s.)", "[Sacks] +1,204 items. (Last 30s.)",
            "[Sacks] +12 items, -3 items. (Last 30s.)", "[Sacks] -5 items. (Last 30s.)");
    /** Source: SkyHanni SackApi.kt; OBSERVED */
    public static final TextPattern ROW = TextPattern.of("chat.sacks.hover_row",
            "\\s*(?<delta>[+-]" + COUNT + ") +(?<item>.+?) \\((?<sacks>[^)]+)\\)\\s*",
            " -11 Fish Bait (Bait Sack)", "+1 Enchanted Book (Duplex I) (Combat Sack)",
            " +1,200 Enchanted Diamond (Mining Sack)", "-3 Coal (Mining Sack, Large Mining Sack)");
    public static final TextPattern MORE = TextPattern.of("chat.sacks.hover_more",
            "\\s*and (?<count>" + COUNT + ") other items?\\s*", "and 2 other items", "and 1 other item");
    public static final TextPattern HEADER = TextPattern.of("chat.sacks.hover_header",
            "\\s*(?<kind>Added|Removed) items:\\s*", "Added items:", "Removed items:");

    private SackPatterns() {
    }
}
