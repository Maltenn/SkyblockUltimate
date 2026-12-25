package io.github.maltenn.skyblockultimate.api.skyblock;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

/** Sack counts and plain ShowText lines. Hover examples await a live recording. */
@Experimental
public final class SackPatterns {
    private static final String COUNT = "\\d[\\d,]{0,17}";
    /** Source: SBO Pickuplog.kt, Skyblocker SackMessagePrice.java, SkyHanni SackApi.kt; OBSERVED */
    public static final TextPattern SUMMARY = TextPattern.anchored("chat.sacks.summary", "[Sacks]",
            "\\[Sacks\\] (?=[+-])(?:\\+(?<added>" + COUNT + ") items?(?:, (?=-)|(?=\\.)))?"
                    + "(?:-(?<removed>" + COUNT + ") items?)?\\. \\(Last (?<seconds>\\d{1,4})s\\.\\)",
            "[Sacks] +1 item. (Last 20s.)", "[Sacks] +1,204 items. (Last 30s.)",
            "[Sacks] +12 items, -3 items. (Last 30s.)", "[Sacks] -5 items. (Last 30s.)",
            // Captured live on 2026-12-17.
            "[Sacks] +1 item, -1 item. (Last 7s.)", "[Sacks] +1,187 items, -1,280 items. (Last 17s.)",
            "[Sacks] +1 item. (Last 5s.)", "[Sacks] -64 items. (Last 5s.)", "[Sacks] +2,097 items. (Last 30s.)");
    /** Source: SkyHanni SackApi.kt; OBSERVED */
    public static final TextPattern ROW = TextPattern.of("chat.sacks.hover_row",
            "\\s*(?<delta>[+-]" + COUNT + ") +(?<item>.+?) \\((?<sacks>[^)]+)\\)\\s*",
            " -11 Fish Bait (Bait Sack)", "  -11 Fish Bait (Bait Sack)", "+1 Enchanted Book (Duplex I) (Combat Sack)",
            " +1,200 Enchanted Diamond (Mining Sack)", "-3 Coal (Mining Sack, Large Mining Sack)");
    /** Source: SkyHanni SackApi.kt ("other items"); OBSERVED */
    public static final TextPattern MORE = TextPattern.of("chat.sacks.hover_more",
            "\\s*and (?<count>" + COUNT + ") other items?\\s*", "and 2 other items", "and 1 other item");
    /** Source: Skyblocker SackMessagePrice.java, SkyHanni SackApi.kt (starts with Added/Removed); OBSERVED */
    // "Added items:" and "Removed items:" were captured live on 2026-12-17.
    public static final TextPattern HEADER = TextPattern.of("chat.sacks.hover_header",
            "\\s*(?<kind>Added|Removed) items:\\s*", "Added items:", "Removed items:");
    /** Source: SkyHanni SuperCraftFeatures.kt (inventory.supercrafting.craft.new), Skysoft SkyBlockSupercrafts.kt; OBSERVED */
    public static final TextPattern SUPERCRAFTED = TextPattern.anchored("chat.items.supercrafted", "You Supercrafted ",
            "You Supercrafted (?<item>\\S.*?)" + "(?: x(?<amount>[0-9][0-9,]*))?!",
            "You Supercrafted Enchanted Ender Pearl!", "You Supercrafted Enchanted Mithril x3!");

    private SackPatterns() {
    }
}
