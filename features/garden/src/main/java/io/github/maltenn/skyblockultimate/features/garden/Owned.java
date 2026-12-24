package io.github.maltenn.skyblockultimate.features.garden;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.SackStock;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;

/** What the player has of an item, in the inventory and in the sacks. */
final class Owned {
    private static final int SLOTS = 36;
    private Map<String, Long> inventory = Map.of();
    private SackStock sacks = new SackStock(List.of());

    /** @return whether an amount changed */
    boolean take(InventorySnapshot snapshot) {
        var next = new HashMap<String, Long>();
        for (int slot = 0; slot < SLOTS; slot++) {
            var item = snapshot.slots().get(slot);
            if (item != null && item.count() > 0 && !item.id().isBlank()) next.merge(item.id(), (long) item.count(), Long::sum);
        }
        if (next.equals(inventory)) return false;
        inventory = next;
        return true;
    }

    void take(SackStock stock) {
        sacks = stock == null ? new SackStock(List.of()) : stock;
    }

    /** Empty when nothing is known of the item: neither carried nor in a sack that was read. */
    OptionalLong of(String id) {
        var sack = sacks.forItem(id);
        Long carried = inventory.get(id);
        if (sack.isEmpty() && carried == null) return OptionalLong.empty();
        return OptionalLong.of((carried == null ? 0 : carried) + sack.map(e -> Math.max(0, e.amount())).orElse(0L));
    }
}
