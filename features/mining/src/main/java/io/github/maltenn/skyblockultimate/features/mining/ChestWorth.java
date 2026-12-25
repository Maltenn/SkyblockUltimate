package io.github.maltenn.skyblockultimate.features.mining;

import io.github.maltenn.skyblockultimate.api.price.Prices;
import io.github.maltenn.skyblockultimate.api.track.Tracker;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * What the items of one chest sell for, at the prices of the moment it was opened.
 *
 * @param known whether every item had a price
 */
record ChestWorth(List<CorpseLedger.Reward> items, long coins, boolean known) {
    static final String ITEM = "item.";
    static final String PARTIAL = "unpriced";

    static ChestWorth of(List<CorpseLoot.Item> loot, Prices prices) {
        var rewards = new ArrayList<CorpseLedger.Reward>();
        long coins = 0;
        boolean known = true;
        for (var item : loot) {
            double unit = CorpseLedger.priceId(prices, item.name()).map(id -> CorpseLedger.price(prices, id)).orElse(0.0);
            long value = Math.round(unit * item.count());
            rewards.add(new CorpseLedger.Reward(item.name(), item.count(), value, unit > 0));
            coins += value;
            known &= unit > 0;
        }
        rewards.sort(Comparator.comparingLong(CorpseLedger.Reward::value).reversed());
        return new ChestWorth(List.copyOf(rewards), coins, known);
    }

    void recordTo(Tracker tracker) {
        tracker.add("coins", coins);
        for (var item : items) {
            if (item.priced()) tracker.add(ITEM + item.name(), item.value());
            else tracker.add(PARTIAL, 1);
        }
    }

    String best() {
        return items.isEmpty() ? "" : items.getFirst().name();
    }
}
