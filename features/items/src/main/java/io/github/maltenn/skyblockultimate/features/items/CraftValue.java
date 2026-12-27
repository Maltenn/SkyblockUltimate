package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.price.BazaarBook;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.Map;

/** Whether a craft is worth more than its materials, in coins that reach the purse. */
final class CraftValue {
    private CraftValue() {}

    /**
     * What a pile of materials brings at once: the buy orders that are there, after tax, or an NPC. Orders beyond
     * the known ones count nothing, and neither does an item only the Auction House takes. Zero without a price.
     */
    static double materials(Prices prices, long tax, Map<String, Long> parts, long crafts) {
        double sum = 0;
        for (var part : parts.entrySet()) sum += now(prices, tax, part.getKey(), (double) part.getValue() * crafts);
        return sum;
    }

    private static double now(Prices prices, long tax, String key, double count) {
        double npc = prices.npcSell(key).orElse(0) * count;
        if (prices.valuation() == Valuation.NPC) return npc;
        double market = 0;
        var orders = prices.bazaarBook(key).map(BazaarBook::buyOrders).orElse(java.util.List.of());
        if (orders.isEmpty()) {
            market = prices.bazaarSell(key).orElse(0) * count;
        } else {
            double left = count;
            for (var level : orders) {
                double taken = Math.min(left, level.amount());
                market += taken * level.pricePerUnit();
                left -= taken;
                if (left <= 0) break;
            }
        }
        return Math.max(npc, market * (1 - tax / 10_000.0));
    }

    /** The best the result can bring in any way, also with patience. Zero without a price. */
    static double best(Prices prices, long tax, double claim, String key, double count) {
        double npc = prices.npcSell(key).orElse(0);
        if (prices.valuation() == Valuation.NPC) return npc * count;
        double offer = prices.bazaarBuy(key).orElse(0) * (1 - tax / 10_000.0);
        return count * Math.max(npc, Math.max(offer, CraftCost.sale(prices, tax, claim, key, 1)));
    }
}
