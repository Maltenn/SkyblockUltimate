package io.github.maltenn.skyblockultimate.features.everyday.profile;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class NetWorthPatterns {
    /** Source: SkyHanni ItemUtils.kt (isSoulbound, isCoopSoulbound); same text as items.soulbound. OBSERVED */
    static final TextPattern SOULBOUND = TextPattern.of("everyday.networth.soulbound",
            "[*] (?:Co-op )?Soulbound [*]", "* Soulbound *", "* Co-op Soulbound *");

    static boolean bound(SkyblockItem item) {
        return item.attributes().containsKey("donated_museum")
                || item.lore().stream().anyMatch(SOULBOUND.compiled().asMatchPredicate());
    }
}
