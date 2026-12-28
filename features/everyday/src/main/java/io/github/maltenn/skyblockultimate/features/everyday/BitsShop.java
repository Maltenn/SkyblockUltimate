package io.github.maltenn.skyblockultimate.features.everyday;

import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.TooltipLine;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.SaleFees;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import io.github.maltenn.skyblockultimate.api.skyblock.CookieBuff;
import io.github.maltenn.skyblockultimate.api.skyblock.EssencePatterns;
import io.github.maltenn.skyblockultimate.api.text.Format;
import java.util.List;
import java.util.regex.Matcher;

/** What a Bit is worth in the Bits shop, so the best thing to buy with Bits is easy to see. */
final class BitsShop {
    private BitsShop() {}

    /** What is left of the sale after tax and fees. Nothing on Ironman, where an item from the shop is not for sale. */
    static List<TooltipLine> coinsPerBit(SkyblockItem item, Prices prices, SaleFees fees) {
        if (prices.valuation() == Valuation.NPC) return List.of();
        List<String> lore = item.lore();
        for (int i = 0; i + 1 < lore.size(); i++) {
            if (!lore.get(i).contains("Cost") || !EssencePatterns.LABEL.compiled().matcher(lore.get(i).strip()).matches()) continue;
            Matcher cost = CookieBuff.BITS_COST.compiled().matcher(lore.get(i + 1).strip());
            if (!cost.matches()) return List.of();
            long bits = Long.parseLong(cost.group(1).replace(",", ""));
            double coins = sale(prices, fees, item);
            return bits <= 0 || !(coins > 0) ? List.of()
                    : List.of(new TooltipLine("Coins per Bit: " + Format.coins(coins / bits), TooltipLine.AQUA));
        }
        return List.of();
    }

    /** The whole stack. Without a market an NPC still buys it, without a fee. */
    private static double sale(Prices prices, SaleFees fees, SkyblockItem item) {
        int count = Math.max(1, item.count());
        String key = prices.priceKey(item);
        var bazaar = prices.bazaarSell(key);
        if (bazaar.isPresent()) return fees.afterBazaar(bazaar.getAsDouble() * count);
        double bin = prices.cleanBin(key).map(clean -> (double) clean.coins()).orElseGet(() -> usual(prices, key));
        return bin > 0 ? fees.afterBin(bin * count) : prices.value(item).orElse(0) * count;
    }

    /** The lowest BIN, but no more than it usually is: a single dear listing is nobody's price. */
    private static double usual(Prices prices, String key) {
        double lowest = prices.lowestBin(key).orElse(0);
        double median = prices.averageBin(key, 3).orElse(0);
        if (!(median > 0)) median = prices.averageBin(key, 1).orElse(0);
        return median > 0 ? Math.min(median, lowest) : lowest;
    }
}
