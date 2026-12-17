package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.skyblock.Menu;
import io.github.maltenn.skyblockultimate.api.skyblock.MenuItem;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;

class MinionStorageReadingTest {
    private MenuItem icon(int slot, String id, String name, String... lore) {
        return new MenuItem(slot, "minecraft:stone", Optional.ofNullable(id), 64, name, List.of(lore));
    }

    @Test
    void readsCurrentStatsAndOnlyStoredStacks() {
        var menu = new Menu("minion", "Cobblestone Minion V", Optional.of("Cobblestone Minion"), 54, List.of(
                icon(1, null, "Info", "Time Between Actions: 14s", "Max Storage: 1,024"),
                icon(10, "COAL", "Fuel"), icon(19, "UPGRADE", "Upgrade", "Max Storage: 2,048"),
                icon(21, "COBBLESTONE", "Cobblestone"), icon(30, "COBBLESTONE", "Cobblestone"),
                icon(22, "DUMMY", "Storage Slot Locked"), icon(23, "DUMMY", "Locked"), icon(24, null, "Pane")));
        var reading = MinionStorageReading.read(menu).orElseThrow();
        assertEquals("Cobblestone Minion", reading.name());
        assertEquals(5, reading.tier());
        assertEquals(14, reading.actionSeconds().orElseThrow());
        assertEquals(1024, reading.capacity().orElseThrow());
        assertEquals(Map.of("COBBLESTONE", 128L), reading.stored());
        assertEquals(128, reading.storedTotal());
        assertTrue(MinionStorageReading.read(new Menu("unknown", menu.title(), menu.titleDetail(), 54,
                menu.items())).isEmpty());
    }
}
