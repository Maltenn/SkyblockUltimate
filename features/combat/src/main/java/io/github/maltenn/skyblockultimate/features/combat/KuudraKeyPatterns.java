package io.github.maltenn.skyblockultimate.features.combat;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class KuudraKeyPatterns {
    private KuudraKeyPatterns() {}

    /** Source: Skyblocker Kuudra.java FACTION_SHOP_PATTERN; OBSERVED */
    static final TextPattern SHOP = TextPattern.anchored("menu.combat.emissary_shop", " Shop",
            "(?<faction>Barbarian|Mage) Shop", "Mage Shop", "Barbarian Shop");
    /** Source: Skyblocker Kuudra.java and ChestValue.java, SkyHanni InstanceChestProfit.kt; OBSERVED */
    static final TextPattern COINS = TextPattern.of("menu.combat.key_cost_coins",
            "(?<coins>\\d+(?:,\\d{3})*(?:\\.\\d+)?) Coins?",
            "500,000 Coins", "100,000 Coins", "1,000,000 Coins", "250,000 Coins");
    /** Source: SkyHanni LoreCostUtils.kt and UtilsPatterns.kt (generic line form only); OBSERVED */
    static final TextPattern ITEM = TextPattern.of("menu.combat.key_cost_item",
            "(?:(?=(?:.* x)?(?<amount>\\d[\\d,]*)(?:x |$)))?(?:[\\d,]+x )?(?<name>.+?)(?: x[\\d,]+)?",
            "Gold medal x2", "8x Enchanted Pork", "Enchanted Pork");
    /** Source: recording 2026-12-17 (Mage), SkyHanni TabWidget.kt REPUTATION; VERIFIED */
    static final TextPattern HEADER = TextPattern.anchored("tab.combat.reputation_header", " Reputation:",
            "(?<faction>Mage|Barbarian) Reputation:.*", "Barbarian Reputation:", "Mage Reputation:");
    /** Source: recording 2026-12-17, SkyHanni CrimsonIsleReputationApi.kt tablistreputation; VERIFIED */
    static final TextPattern COUNT = TextPattern.of("tab.combat.reputation_count",
            "\\s*(?<rep>\\d+(?:,\\d{3})*)\\s*", "19,130", "635");

    static final List<TextPattern> ALL = List.of(SHOP, COINS, ITEM, HEADER, COUNT);

    static Long reputation(List<String> lines) {
        for (String line : lines) {
            var match = COUNT.compiled().matcher(line);
            if (match.matches()) {
                try {
                    return Long.valueOf(match.group("rep").replace(",", ""));
                } catch (NumberFormatException ignored) {
                    return null;
                }
            }
        }
        return null;
    }
}
