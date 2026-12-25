package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.StoragePatterns.*;

import java.util.List;
import org.junit.jupiter.api.Test;

class StoragePatternsTest {
    @Test
    void wholeTitlesAndNamedGroups() {
        for (var pattern : ALL) {
            for (String example : pattern.examples()) assertTrue(pattern.compiled().matcher(example).matches());
            for (String other : List.of("Rift Storage", "Storage (1/2)", "Ender Chest (0/9)", "Backpack",
                    "Jumbo Backpack (Slot #0)", "Your Bags", "Ender Chest (1/0)", "Big Backpack (Slot #100)")) {
                assertEquals(pattern == RIFT && other.equals("Rift Storage"),
                        pattern.compiled().matcher(other).matches(), other);
            }
        }
        var ender = ENDER.compiled().matcher("Ender Chest (4/5)");
        assertTrue(ender.matches());
        assertEquals("4", ender.group("page"));
        assertEquals("5", ender.group("pages"));
        assertTrue(ender.reset("Ender Chest").matches());
        assertNull(ender.group("page"));
        var pack = BACKPACK.compiled().matcher("Small Backpack (Slot #12)");
        assertTrue(pack.matches());
        assertEquals("12", pack.group("slot"));
    }

    @Test
    void titlesNameTheirPage() {
        assertEquals("Rift Storage 2", StorageLayout.page("Rift Storage (2/2)").orElseThrow().label());
        assertEquals("rift.1", StorageLayout.page("Rift Storage").orElseThrow().key());
        assertEquals("ender.4", StorageLayout.page("Ender Chest (4/5)").orElseThrow().key());
        assertEquals("backpack.18", StorageLayout.page("Jumbo Backpack (Slot #18)").orElseThrow().key());
        assertEquals("backpack.9", StorageLayout.page("Small Backpack ✦ (Slot #9)").orElseThrow().key());
        for (String none : List.of("Rift Storage (3/3)", "Jumbo Backpack (Slot #19)", "Storage", "Chest")) {
            assertTrue(StorageLayout.page(none).isEmpty(), none);
        }
    }

    @Test
    void onePlainCommandAPage() {
        assertEquals("backpack 18", StorageLayout.PageId.of("backpack.18").orElseThrow().open().orElseThrow().command());
        assertEquals("enderchest 9", StorageLayout.PageId.of("ender.9").orElseThrow().open().orElseThrow().command());
        assertTrue(StorageLayout.PageId.of("rift.1").orElseThrow().open().isEmpty());
        assertTrue(StorageLayout.PageId.of("ender.10").isEmpty());
    }
}
