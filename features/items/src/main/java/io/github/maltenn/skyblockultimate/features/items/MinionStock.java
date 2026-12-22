package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.InventoryQuery;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.price.Prices;
import java.util.AbstractMap;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** What the player holds, less what earlier upgrades in the same plan already use. */
final class MinionStock extends AbstractMap<String, Long> {
    private final Map<String, Long> held;
    private final Map<String, Long> named;
    private final Map<String, Long> used;
    private final Prices prices;

    private MinionStock(Map<String, Long> held, Map<String, Long> named, Map<String, Long> used, Prices prices) {
        this.held = held;
        this.named = named;
        this.used = used;
        this.prices = prices;
    }

    static MinionStock none(Prices prices) {
        return new MinionStock(Map.of(), Map.of(), new HashMap<>(), prices);
    }

    /** @param sacks or null when unknown, inventory or null to leave it out */
    static MinionStock of(Prices prices, SackStock sacks, InventoryQuery inventory) {
        var ids = new HashMap<String, Long>();
        var names = new HashMap<String, Long>();
        if (sacks != null) {
            for (var entry : sacks.entries()) {
                if (entry.amount() <= 0) continue;
                entry.itemId().ifPresentOrElse(id -> ids.merge(id, entry.amount(), Long::sum),
                        () -> names.put(entry.name().toLowerCase(Locale.ROOT), entry.amount()));
            }
        }
        if (inventory != null) {
            inventory.contains(item -> {
                ids.merge(prices.priceKey(item), (long) item.count(), Long::sum);
                return false; // visit every slot once
            });
        }
        return new MinionStock(ids, names, new HashMap<>(), prices);
    }

    @Override
    public Long get(Object key) {
        String id = (String) key;
        long amount = held.getOrDefault(id, 0L);
        if (!named.isEmpty()) {
            amount += named.getOrDefault(ShoppingListBook.name(prices, id).toLowerCase(Locale.ROOT), 0L);
        }
        return Math.max(0, amount - used.getOrDefault(id, 0L));
    }

    @Override
    public Long getOrDefault(Object key, Long absent) { return get(key); }

    void use(Map<String, Long> reserved) {
        reserved.forEach((key, count) -> used.merge(key, count, Long::sum));
    }

    void replace(MinionStock other) {
        if (other == this) return;
        used.clear();
        used.putAll(other.used);
    }

    MinionStock fork() { return new MinionStock(held, named, new HashMap<>(used), prices); }

    @Override
    public Set<Entry<String, Long>> entrySet() { return held.entrySet(); }
}
