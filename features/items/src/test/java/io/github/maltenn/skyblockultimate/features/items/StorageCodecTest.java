package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.StorageLayout.*;

import io.github.maltenn.skyblockultimate.features.items.StoragePage.Slot;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class StorageCodecTest {
    private final PageId id = new PageId(Kind.BACKPACK, 4);

    private StoragePage page(String name) {
        return new StoragePage(id, "Jumbo Backpack (Slot #4)", 45, List.of(
                new Slot(0, "minecraft:stone", Optional.empty(), 1, ""),
                new Slot(44, "minecraft:player_head", Optional.of("GEM"), 32, name)), 1234);
    }

    @Test
    void roundTripAndClip() {
        var page = page("a|b\\p\n✪\râœª");
        assertEquals(page, StorageCodec.decode(id, StorageCodec.encode(page)).orElseThrow());
        var clipped = StorageCodec.decode(id, StorageCodec.encode(page("x".repeat(70)))).orElseThrow();
        assertEquals("x".repeat(64), clipped.slots().getLast().name());
    }

    @Test
    void keepsDetailsAndStillReadsTheFirstVersion() {
        var full = new StoragePage(id, "Jumbo Backpack (Slot #4)", 45, List.of(
                new Slot(3, "minecraft:bone", Optional.of("PET"), 1, "Bee", true,
                        Optional.of(new StoragePage.Details("BEE;4", Optional.of("abc")))),
                new Slot(5, "minecraft:bone", Optional.of("PET"), 1, "Cow", false,
                        Optional.of(new StoragePage.Details("COW;1", Optional.empty())))), 9);
        assertEquals(full, StorageCodec.decode(id, StorageCodec.encode(full)).orElseThrow());
        String first = "v1\nJumbo Backpack (Slot #4)|45|1234\n0|minecraft:stone||1|\n44|minecraft:player_head|GEM|32|Gem";
        assertEquals(page("Gem"), StorageCodec.decode(id, first).orElseThrow());
        assertTrue(StorageCodec.decode(id, first.replace("v1", "v2")).isEmpty());
        assertTrue(StorageCodec.decode(id, StorageCodec.encode(full).replace("|1|BEE", "|7|BEE")).isEmpty());
    }

    @Test
    void rejectsBrokenPagesAsAUnit() {
        String good = StorageCodec.encode(page("Gem"));
        for (String bad : List.of("", "garbage", good.replace("v2", "v9"), good + "\n1|stone",
                good + "\n0|stone||1|Duplicate|0||", good + "\n45|stone||1|Outside|0||", good + "\\",
                good.replace("|45|", "|46|"), good.replace("|32|", "|0|"), good + "\\x")) {
            assertTrue(StorageCodec.decode(id, bad).isEmpty(), bad);
        }
    }
}
