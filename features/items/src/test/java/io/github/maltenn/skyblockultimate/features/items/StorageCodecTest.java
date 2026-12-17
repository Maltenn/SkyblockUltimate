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
    void rejectsBrokenPagesAsAUnit() {
        String good = StorageCodec.encode(page("Gem"));
        for (String bad : List.of("", "garbage", good.replace("v1", "v9"), good + "\n1|stone",
                good + "\n0|stone||1|Duplicate", good + "\n45|stone||1|Outside", good + "\\",
                good.replace("|45|", "|46|"), good.replace("|32|", "|0|"), good + "\\x")) {
            assertTrue(StorageCodec.decode(id, bad).isEmpty(), bad);
        }
    }
}
