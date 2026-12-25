package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.OptionalLong;

final class MinionPatterns {
    private MinionPatterns() {}

    private static final String NUMBER = "(?:\\d{1,3}(?:,\\d{3})+|\\d+)";
    private static final String ROMAN = "(?<tier>XII|XI|IX|VIII|VII|VI|IV|III|II|I|V|X)";

    /** Source: SkyHanni MinionUpgradeHelper.kt; OBSERVED */
    static final TextPattern NEED_MORE = TextPattern.of("menu.minion.need_more",
            "\\s*You (?:still )?need (?<amount>" + NUMBER + ") more (?:of )?(?<item>\\S.*?)\\s*[.!]?\\s*",
            "You need 512 more Nether Quartz.", " You need 8 more Condensed Lily Pad.",
            "You need 64 more Enchanted Cobblestone.", "  You still need 1,024 more of Snow Block!");
    /** Source: Skysoft items.json (the lore of the minion item); UNVERIFIED in an opened minion's menu (no reference) */
    static final TextPattern ACTION_TIME = TextPattern.of("menu.minion.action_time",
            "\\s*Time Between Actions: *(?<seconds>" + NUMBER + "(?:\\.\\d+)?)s\\s*",
            "Time Between Actions: 14s", "Time Between Actions: 12.5s", "Time Between Actions: 1,013s");
    /** Source: Skysoft items.json (the lore of the minion item); UNVERIFIED in an opened minion's menu (no reference) */
    static final TextPattern MAX_STORAGE = TextPattern.of("menu.minion.max_storage",
            "\\s*Max Storage: *(?<storage>" + NUMBER + ")\\s*", "Max Storage: 64", "Max Storage: 1,024");
    /**
     * Source: Skyblocker profileviewer2/widgets/MinionWidget.java (rebuilds the Crafted Minions
     * lore line "✔ Tier I" / "✖ Tier II"), SkyOcean MinionStorage.kt (counts the ✔ lines of each
     * Crafted Minions head); OBSERVED
     */
    static final TextPattern TIER = TextPattern.of("menu.crafted_minions.tier",
            "\\s*(?<mark>[✔✓✖✗✘])\\s*Tier +" + ROMAN + "\\s*", "✔ Tier I", "✖ Tier XI", "✖ Tier II", "✔ Tier XII");
    /** Source: live recording 2026-12-14 (the head of Crafted Minions, on every page); VERIFIED */
    static final TextPattern CRAFTED = TextPattern.of("menu.crafted_minions.total",
            "Crafted minions: (?<crafted>\\d{1,3}(?:,\\d{3})*|\\d+)/(?<all>\\d{1,3}(?:,\\d{3})*|\\d+)",
            "Crafted minions: 668/798");
    /** Source: live recording 2026-12-14 (same icon; the sentence ends on the next line, "your 32nd slot."); VERIFIED */
    static final TextPattern MORE = TextPattern.of("menu.crafted_minions.more",
            "Craft (?<left>\\d{1,3}) more unique minions? to unlock", "Craft 32 more unique minions to unlock");
    /**
     * Tab list "Minions" widget rows. Live rows name the minion without the word "Minion"
     * ("1x Cobblestone XI [ACTIVE]"); the reader adds it back. A row without the "Nx" count must
     * still say "Minion", so stray lines such as "Tier III" never count. Source: Skyblocker
     * tabhud/widget/MinionWidget.java (MINION_PATTERN, icons keyed by the bare name), live recording
     * 2026-12-14 (also [FULL] and [SLOW]); VERIFIED
     */
    static final TextPattern ENTRY = TextPattern.of("tab.minions.entry",
            "\\s*(?:(?<count>\\d+)x +|(?=[\\w' -]+? Minion +[IVX]))(?<name>[\\w' -]+?(?: Minion)?) +" + ROMAN
                    + "(?: +\\[(?<status>[^\\]]+)\\])?\\s*",
            "14x Gold XI [ACTIVE]", "5x Slime XI [FULL]", "1x Lily Pad XI [SLOW]", "1x Cod XII [FULL]",
            "1x Cobblestone XI [ACTIVE]", "2x Snow XI [BLOCKED]", "1x Dark Oak IX [SLOW]",
            "1x Cave Spider XI [ACTIVE]", "Cobblestone Minion XI", "2x Snow Minion XI [BLOCKED]");

    /** Source: SkyHanni MinionFeatures.kt updateCoinsPerDay, Skyblocker ChestValue.java getChestValue; OBSERVED */
    static final TextPattern HELD_COINS = TextPattern.of("menu.minion.held_coins",
            "\\s*Held Coins: *(?<coins>" + NUMBER + "(?:\\.\\d+)?)\\s*", "Held Coins: 151,389", "Held Coins: 0");
    /** Source: SkyHanni MinionFeatures.kt minion.chat.coin-colorless; OBSERVED */
    static final TextPattern HOPPER_EMPTIED = TextPattern.anchored("chat.minion.hopper_emptied", "You received ",
            "You received (?<coins>" + NUMBER + "(?:\\.\\d+)?) coins!", "You received 3,520,690 coins!");
    /** Source: SkyHanni MinionFeatures.kt minion.chat.pickup; OBSERVED */
    static final TextPattern PICKED_UP = TextPattern.anchored("chat.minion.picked_up", "You picked up a minion!",
            "You picked up a minion!.*", "You picked up a minion!");

    private static final String[] TIERS = {"", "1", "2", "3", "4", "5", "6", "7", "8", "9", "10", "11", "12"};

    static int tier(String text) {
        for (int i = 1; i < TIERS.length; i++) if (Format.roman(i).equals(text) || TIERS[i].equals(text)) return i;
        return 0;
    }

    /** Whole coins of an amount that may have decimals. */
    static OptionalLong coins(String text) {
        long coins = number(text.contains(".") ? text.substring(0, text.indexOf('.')) : text);
        return coins < 0 ? OptionalLong.empty() : OptionalLong.of(coins);
    }

    static long number(String text) {
        try {
            return Long.parseLong(text.replace(",", "").strip());
        } catch (NumberFormatException invalid) {
            return -1;
        }
    }
}
