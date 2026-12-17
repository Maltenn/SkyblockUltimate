package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import io.github.maltenn.skyblockultimate.api.item.InventorySnapshot;
import io.github.maltenn.skyblockultimate.api.item.ItemLost;
import io.github.maltenn.skyblockultimate.api.item.SkyblockItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class EquipCatchTest {
    static InventorySnapshot snapshot(String id, String name, String type) {
        return new InventorySnapshot(Map.of(3, new SkyblockItem(id, Optional.empty(), name, List.of(), 1,
                Optional.empty(), type, false, Optional.empty(), 0, 0, false, Map.of(), Map.of(), List.of(),
                Optional.empty(), Map.of())));
    }

    @Test
    void previousAndLostStacksExpire() {
        var items = new EquipCatch();
        items.snapshot(snapshot("CAPE", "Cape", "CLOAK"), 0);
        items.snapshot(new InventorySnapshot(Map.of()), 1);
        assertEquals("CAPE", items.find(" Cape ", 2).orElseThrow().id());
        items.lost(new ItemLost("CAPE", "CAPE", "Cape", 1), 2);
        items.snapshot(new InventorySnapshot(Map.of()), 3);
        assertEquals("CLOAK", items.find("Cape", 4002).orElseThrow().type());
        assertTrue(items.find("Cape", 6002).isEmpty());
    }

    @Test
    void exactNameNewestFirst() {
        var items = new EquipCatch();
        items.snapshot(snapshot("OLD", "Cape", "CLOAK"), 0);
        items.snapshot(snapshot("NEW", "Cape", "CLOAK"), 1);
        assertEquals("NEW", items.find("Cape", 2).orElseThrow().id());
        assertTrue(items.find("cape", 2).isEmpty());
    }
}
