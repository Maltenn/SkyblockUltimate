package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class NetWorthPatterns {
    /** Source: Recording 2026-12-14_09-51-05, SkyHanni ItemUtils.kt; same text as items.soulbound; VERIFIED */
    static final TextPattern SOULBOUND = TextPattern.anchored("everyday.networth.soulbound",
            "Soulbound", "[*] (?:Co-op )?Soulbound [*]", "* Soulbound *", "* Co-op Soulbound *");

    /**
     * The bags without a menu type of their own. Source: live recording 2026-12-14 (Potion Bag), Feesh BaitUtils.kt
     * (Fishing Bag); OBSERVED. "Bait Bag" as a title and page numbers as on the other bags; UNVERIFIED, no reference.
     */
    static final TextPattern BAG = TextPattern.of("everyday.networth.bag",
            "(?:\\((?<page>\\d{1,2})/(?<count>\\d{1,2})\\) )?(?<bag>Fishing Bag|Bait Bag|Potion Bag)"
                    + "(?: \\((?<lastpage>\\d{1,2})/(?<lastcount>\\d{1,2})\\))?",
            "Fishing Bag", "Bait Bag", "Potion Bag", "(1/2) Potion Bag", "Fishing Bag (2/2)");

    static boolean bound(SkyblockItem item) {
        if (item.attributes().containsKey("donated_museum")) return true;
        var expression = SOULBOUND.compiled();
        // A corrected expression may have lost the literal, so it always runs.
        String literal = expression.pattern().equals(SOULBOUND.regex()) ? SOULBOUND.anchor().orElse("") : "";
        for (String line : item.lore()) {
            if (line.contains(literal) && expression.matcher(line).matches()) return true;
        }
        return false;
    }
}
