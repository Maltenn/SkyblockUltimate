package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;

final class MinionPatterns {
    private MinionPatterns() {}

    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)";
    private static final String ROMAN = "(?<tier>XII|XI|IX|VIII|VII|VI|IV|III|II|I|V|X)";

    /** Source: SkyHanni MinionUpgradeHelper.kt; OBSERVED */
    static final TextPattern NEED_MORE = TextPattern.of("menu.minion.need_more",
            "\\s*You (?:still )?need (?<amount>" + NUMBER + ") more (?:of )?(?<item>\\S.*?)\\s*[.!]?\\s*",
            "You need 512 more Nether Quartz.", " You need 8 more Condensed Lily Pad.",
            "You need 64 more Enchanted Cobblestone.", "  You still need 1,024 more of Snow Block!");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ACTION_TIME = TextPattern.of("menu.minion.action_time",
            "\\s*Time Between Actions: *(?<seconds>\\d+(?:\\.\\d+)?)s\\s*",
            "Time Between Actions: 14s", "Time Between Actions: 12.5s");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern MAX_STORAGE = TextPattern.of("menu.minion.max_storage",
            "\\s*Max Storage: *(?<storage>" + NUMBER + ")\\s*", "Max Storage: 64", "Max Storage: 1,024");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern TIER = TextPattern.of("menu.crafted_minions.tier",
            "\\s*(?<mark>[✔✓✖✗✘])\\s*Tier +" + ROMAN + "\\s*", "✔ Tier I", "✖ Tier XI");
    /** Source: no reference; UNVERIFIED */
    static final TextPattern ENTRY = TextPattern.of("tab.minions.entry",
            "\\s*(?:(?<count>\\d+)x +)?(?<name>[\\w' -]+? Minion) +" + ROMAN
                    + "(?: +\\[(?<status>[^\\]]+)\\])?\\s*",
            "Cobblestone Minion XI", "Cobblestone Minion XI [ACTIVE]", "2x Snow Minion XI [BLOCKED]");

    static int tier(String text) {
        for (int i = 1; i <= 12; i++) if (Format.roman(i).equals(text) || Integer.toString(i).equals(text)) return i;
        return 0;
    }

    static long number(String text) {
        try {
            return Long.parseLong(text.replace(",", "").strip());
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }
}
