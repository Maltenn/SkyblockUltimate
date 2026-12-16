package io.github.maltenn.skyblockultimate.api.item;

import io.github.maltenn.skyblockultimate.api.annotation.Experimental;
import io.github.maltenn.skyblockultimate.api.event.Event;
import java.util.Map;

/** SkyBlock stacks outside menus on inventory changes. Hotbar 0..8, main storage 9..35. */
@Experimental
public record InventorySnapshot(Map<Integer, SkyblockItem> slots) implements Event {
    public InventorySnapshot {
        slots = Map.copyOf(slots);
    }
}
