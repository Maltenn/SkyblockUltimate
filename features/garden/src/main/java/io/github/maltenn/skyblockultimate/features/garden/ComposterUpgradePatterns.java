package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.text.TextPattern;
import java.util.List;

final class ComposterUpgradePatterns {
    private ComposterUpgradePatterns() {}

    private static final String PREFIX = "menu.garden.composter_upgrade_";
    private static final String NUMBER = "(?:[0-9]+|[0-9]{1,3}(?:,[0-9]{3})+)";

    /** Source: SkyHanni GardenComposterInventoryFeatures.kt; OBSERVED */
    static final TextPattern COST = TextPattern.of(PREFIX + "cost", "Upgrade Cost:", "Upgrade Cost:");
    /** Source: SkyHanni GardenComposterInventoryFeatures.kt; OBSERVED */
    static final TextPattern READY = TextPattern.of(PREFIX + "ready", "Click to upgrade!", "Click to upgrade!");
    /** Source: SkyHanni GardenComposterInventoryFeatures.kt and SkyblockCurrency.kt, Brass from SBU sidebar; OBSERVED */
    static final TextPattern CURRENCY = TextPattern.of(PREFIX + "currency",
            "(?<amount>" + NUMBER + ") (?:Copper|Brass)", "250 Copper", "1,400 Copper", "250 Brass");
    /** Source: SkyHanni ItemUtils.readItemAmount, other menu examples from ItemUtilsTest.kt; OBSERVED */
    static final TextPattern ITEM = TextPattern.of(PREFIX + "item",
            "(?!(?:Copper|Brass)$)(?![0-9,]+x .* x[0-9,]+$)(?:(?<before>" + NUMBER + ")x )?"
                    + "(?<item>\\p{Lu}[\\p{L}'’\\-]*(?: (?!x[0-9,])[\\p{L}'’\\-]+)*)"
                    + "(?: x(?<after>" + NUMBER + "))?",
            "Jacob's Ticket x32", "1x Enchanted Sugar Cane", "Hoe of Greatest Tilling", "Enchanted Hay Bale x1,024");

    static final List<TextPattern> ALL = List.of(COST, READY, CURRENCY, ITEM);
}
