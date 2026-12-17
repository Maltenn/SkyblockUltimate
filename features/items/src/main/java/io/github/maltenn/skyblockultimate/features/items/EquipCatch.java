package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** ItemLost has no type. Recover the stack from the snapshots either side of the loss. */
final class EquipCatch {
    private record Lost(SkyblockItem item, long millis) {}

    private Map<Integer, SkyblockItem> current = Map.of();
    private Map<Integer, SkyblockItem> previous = Map.of();
    private long replacedAt;
    private final LinkedHashMap<String, Lost> recent = new LinkedHashMap<>();

    void snapshot(InventorySnapshot snapshot, long now) {
        previous = current;
        replacedAt = now;
        current = snapshot.slots();
    }

    void lost(ItemLost loss, long now) {
        while (!recent.isEmpty() && now - recent.firstEntry().getValue().millis() > 5000) {
            recent.pollFirstEntry();
        }
        String name = loss.name().strip();
        for (var slots : List.of(current, previous)) {
            for (var item : slots.values()) {
                if (item.id().equals(loss.id()) && item.name().strip().equals(name)) {
                    recent.putLast(name, new Lost(item, now));
                    return;
                }
            }
        }
    }

    Optional<SkyblockItem> find(String name, long now) {
        String key = name.strip();
        for (var item : current.values()) {
            if (item.name().strip().equals(key)) return Optional.of(item);
        }
        if (now - replacedAt <= 5000) {
            for (var item : previous.values()) {
                if (item.name().strip().equals(key)) return Optional.of(item);
            }
        }
        var loss = recent.get(key);
        if (loss != null && now - loss.millis() <= 5000) return Optional.of(loss.item());
        return Optional.empty();
    }
}
