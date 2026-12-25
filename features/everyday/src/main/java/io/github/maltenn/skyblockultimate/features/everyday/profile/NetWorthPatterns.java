package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class NetWorthPatterns {
    /** Source: Recording 2026-12-14_09-51-05, SkyHanni ItemUtils.kt; same text as items.soulbound; VERIFIED */
    static final TextPattern SOULBOUND = TextPattern.anchored("everyday.networth.soulbound",
            "Soulbound", "[*] (?:Co-op )?Soulbound [*]", "* Soulbound *", "* Co-op Soulbound *");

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
