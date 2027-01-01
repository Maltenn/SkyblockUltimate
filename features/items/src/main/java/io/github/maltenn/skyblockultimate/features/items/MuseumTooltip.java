package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.ItemEstimate;
import io.github.maltenn.skyblockultimate.api.item.*;
import io.github.maltenn.skyblockultimate.api.price.*;
import java.util.List;

final class MuseumTooltip {
    static boolean donated(SkyblockItem item) {
        Object flag = item.attribute("donated_museum").orElse(null);
        return Boolean.TRUE.equals(flag) || flag instanceof Number number && number.intValue() == 1
                || "true".equals(flag) || "1".equals(flag);
    }

    static List<TooltipLine> lines(MuseumChains.Entry entry, boolean missing, boolean special, double resale) {
        if (entry.special() && special) return List.of(new TooltipLine("Museum: Special", TooltipLine.GRAY));
        if (entry.special() || !missing) return List.of();
        var line = new TooltipLine("Museum: not donated · +" + entry.xp() + " XP", TooltipLine.YELLOW);
        return resale <= 0 ? List.of(line) : List.of(line,
                new TooltipLine("Donating makes it soulbound · worth " + Format.coins(resale), TooltipLine.GRAY));
    }

    static boolean bound(SkyblockItem item) {
        return item.lore().stream().map(String::strip).anyMatch(ItemPatterns.SOULBOUND.compiled().asMatchPredicate());
    }

    /** What this copy would sell for, 0 when it cannot be sold or nobody prices it. */
    static double resale(SkyblockItem item, Prices prices, ItemUpgrades upgrades) {
        if (prices.valuation() == Valuation.NPC || bound(item) || upgrades.soulbound(item.id()).isPresent()) return 0;
        var market = prices.bazaarSell(prices.priceKey(item));
        if (market.isPresent()) return market.getAsDouble();
        return upgrades.auctionable(item.id()).orElse(true)
                ? ItemEstimate.of(item, prices, upgrades).map(ItemEstimate::total).orElse(0.0) : 0;
    }
}
