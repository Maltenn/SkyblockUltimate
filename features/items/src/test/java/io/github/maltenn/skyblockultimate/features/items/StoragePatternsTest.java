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
                assertFalse(pattern.compiled().matcher(other).matches(), other);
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
}
