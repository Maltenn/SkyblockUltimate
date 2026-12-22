package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.api.event.Subscription;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import io.github.maltenn.skyblockultimate.api.item.SlotOverlays;
import io.github.maltenn.skyblockultimate.api.item.SlotSurface;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import io.github.maltenn.skyblockultimate.api.skyblock.SkyblockValues;
import io.github.maltenn.skyblockultimate.api.value.Values;
import io.github.maltenn.skyblockultimate.features.items.CraftPlanner.Stock;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;

/**
 * What the player holds of a shop's costs: inventory, sacks, purse, essence and Brass. The inventory
 * snapshot pauses while a menu is open, so the drawn player slots keep it current during a purchase.
 */
final class ShopStock {
    /** @param mark empty when exact, {@code ~} when the sack count is rounded, {@code ?} when the sacks are unknown */
    record Held(long amount, String mark) {
        String text() {
            return Essence.number(amount) + mark;
        }
    }

    private final Values values;
    private final Map<Integer, SkyblockItem> inventory = new HashMap<>();
    private Function<CraftPlanBook.Item, Stock> stock;
    private boolean read;
    private boolean changed;

    ShopStock(Values values) {
        this.values = values;
    }

    void snapshot(InventorySnapshot snapshot) {
        if (read && inventory.equals(snapshot.slots())) return;
        inventory.clear();
        inventory.putAll(snapshot.slots());
        read = true;
        invalidate();
    }

    /** Follows the inventory drawn below an open menu. A slot another feature answers for keeps its last content. */
    Subscription follow(SlotOverlays overlays, Id owner) {
        return overlays.addPlayerSlots(owner, (slot, item, surface) -> {
            if (surface == SlotSurface.INVENTORY && read) {
                SkyblockItem now = item.orElse(null);
                if (inventory.get(slot) != now && !Objects.equals(inventory.get(slot), now)) {
                    if (now == null) inventory.remove(slot);
                    else inventory.put(slot, now);
                    invalidate();
                }
            }
            return Optional.empty();
        });
    }

    void invalidate() {
        stock = null;
        changed = true;
    }

    /** Whether anything held changed since the last call. */
    boolean takeChanged() {
        boolean now = changed;
        changed = false;
        return now;
    }

    void reset() {
        inventory.clear();
        read = false;
        invalidate();
    }

    /** Empty for something whose balance no reader knows. */
    Optional<Held> held(ShopTrade.Cost cost) {
        return switch (cost) {
            case ShopTrade.Coins c -> values.get(SkyblockValues.PURSE).map(coins -> new Held(coins, ""));
            case ShopTrade.Material m -> held(m);
        };
    }

    private Optional<Held> held(ShopTrade.Material material) {
        if (material.name().equals("Brass")) return values.get(SkyblockValues.BRASS).map(count -> new Held(count, ""));
        String key = material.key().orElse("");
        if (key.startsWith("ESSENCE_")) {
            return values.get(Essence.BALANCES).map(all -> all.get(key.substring(8).toUpperCase(Locale.ROOT)))
                    .map(count -> new Held(count, ""));
        }
        if (key.isEmpty() || !read) return Optional.empty();
        if (stock == null) {
            stock = CraftPlanner.stock(new CraftPlanBook(), null, inventory,
                    values.get(SackStock.STOCK).orElse(null), 0, 0);
        }
        var found = stock.apply(new CraftPlanBook.Item(material.name(), material.key()));
        return Optional.of(new Held(found.amount(), found.mark()));
    }

    /** How often a trade can be paid right now; empty when a cost is unreadable or its balance unknown. */
    OptionalLong times(ShopTrade trade) {
        if (!trade.readable() || trade.costs().isEmpty()) return OptionalLong.empty();
        long times = Long.MAX_VALUE;
        for (var cost : trade.costs()) {
            var held = held(cost);
            if (held.isEmpty()) return OptionalLong.empty();
            double need = need(cost);
            if (need <= 0) continue;
            long now = (long) (held.get().amount() / need);
            // With unread sacks there may be more, so only a sufficient inventory proves anything.
            if (now == 0 && held.get().mark().equals("?")) return OptionalLong.empty();
            times = Math.min(times, now);
        }
        return times == Long.MAX_VALUE ? OptionalLong.empty() : OptionalLong.of(times);
    }

    static double need(ShopTrade.Cost cost) {
        return switch (cost) {
            case ShopTrade.Coins c -> c.coins();
            case ShopTrade.Material m -> m.amount();
        };
    }
}
