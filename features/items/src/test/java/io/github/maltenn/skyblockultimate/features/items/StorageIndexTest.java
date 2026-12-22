package io.github.maltenn.skyblockultimate.features.items;

import io.github.maltenn.skyblockultimate.api.Id;
import io.github.maltenn.skyblockultimate.domain.fact.Facts;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalDouble;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class StorageIndexTest extends StorageReplay {
    @Test void matchingAndMerging() {
        start();
        var slot = new StoragePage.Slot(0, "stone", Optional.of("GEM"), 2, "Pearl", List.of("Rare"));
        var pages = List.of(1, 2).stream().map(n -> new StoragePage(
                new StorageLayout.PageId(StorageLayout.Kind.ENDER, n), "Chest", 9, List.of(slot), 1)).toList();
        var box = game.services().menuSearch();
        var found = new StorageIndex(pages, 0, box.forQuery("rare -cake >1m"), id -> OptionalDouble.of(600001));
        assertEquals(2, found.hits);
        assertEquals(4, found.merged(null).getFirst().count());
        assertEquals(0, new StorageIndex(pages, 0, box.forQuery(">1m"), id -> OptionalDouble.empty()).hits);
        assertEquals(0, new StorageIndex(pages, 0, box.forQuery("-rare"), id -> OptionalDouble.empty()).hits);
        assertEquals(2, new StorageIndex(pages, 0, box.forQuery("gem"), id -> OptionalDouble.empty()).hits);
    }

    @Test void panelAndBaseline() {
        start();
        profile("Apple", 1);
        var events = new ArrayList<Map<String, Object>>();
        game.services().triggers().listen(Id.of("items.storage_search"), events::add);
        open("Storage", 54, icon(29, "chest"));
        assertFalse(panel().contains("Unseen"));
        open("Jumbo Backpack (Slot #3)", 54, diamonds(1));
        open("Ender Chest (2/9)", 54, diamonds(2));
        game.services().menuSearch().set("diamond");
        game.ticks(1);
        assertTrue(panel().contains("Backpack 3"), panel());
        assertFalse(panel().contains("Ender Chest 2"));
        assertEquals(2, stat("search_pages"));
        assertEquals(2, stat("search_hits"));
        assertEquals(2, tabs().size());
        assertTrue(events.isEmpty());
        now += 501;
        game.ticks(2);
        assertEquals(1, events.size());
        saved.clear();
        game.accept(new Facts.Location("mini2", "SKYBLOCK", null, "dynamic", null));
        profile("Apple", 1);
        open("Ender Chest (2/9)", 54, diamonds(2));
        now += 1000;
        game.ticks(2);
        assertTrue(saved.isEmpty());
        assertEquals(1, events.size());
        profile("Banana", 2);
        assertEquals(0, stat("search_hits"));
        assertFalse(panel().contains("Backpack 3"));
    }
}
