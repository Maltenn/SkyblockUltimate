package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.estimate.SocketedGem;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.price.BazaarTax;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.price.Valuation;
import java.util.Map;
import java.util.StringJoiner;

/** Proceeds from selling loose gems, independent of the estimated value of the upgraded item. */
record GemRemoval(long net, String names, boolean partial) {
    // docs/game/guides/item-upgrades.md, Taking a gem out. Slot unlocks stay on the item.
    private static final Map<String, Integer> FEES = Map.of(
            "ROUGH", 1, "FLAWED", 100, "FINE", 10_000, "FLAWLESS", 100_000, "PERFECT", 500_000);
    private static final GemRemoval NONE = new GemRemoval(0, "", false);

    static GemRemoval quote(SkyblockItem item, Prices prices, BazaarTax tax) {
        if (item.gems().isEmpty() || item.count() != 1 || prices.valuation() == Valuation.NPC) return NONE;
        double keep = 1 - tax.rate();
        double total = 0;
        boolean partial = false;
        StringJoiner names = new StringJoiner(", ");
        for (var entry : SocketedGem.counts(item).entrySet()) {
            SocketedGem gem = entry.getKey();
            Integer fee = FEES.get(gem.quality());
            if (fee == null) continue;
            var sell = prices.bazaarSell(gem.id());
            if (sell.isEmpty()) {
                partial = true;
                continue;
            }
            double gain = sell.getAsDouble() * keep - fee;
            if (gain <= 0) continue;
            total += gain * entry.getValue();
            names.add(entry.getValue() + " " + gem.name());
        }
        return new GemRemoval((long) total, names.toString(), partial);
    }
}
