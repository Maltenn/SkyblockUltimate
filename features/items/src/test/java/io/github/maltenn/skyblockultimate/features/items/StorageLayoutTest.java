package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.*;
import static io.github.maltenn.skyblockultimate.features.items.StorageLayout.*;

import org.junit.jupiter.api.Test;

class StorageLayoutTest {
    @Test
    void onlyPageRowsMapToStorage() {
        assertEquals(new PageId(Kind.ENDER, 1), pageAt(9).orElseThrow());
        assertEquals(new PageId(Kind.ENDER, 9), pageAt(17).orElseThrow());
        assertEquals(new PageId(Kind.BACKPACK, 1), pageAt(27).orElseThrow());
        assertEquals(new PageId(Kind.BACKPACK, 18), pageAt(44).orElseThrow());
        for (int slot : new int[]{8, 18, 26, 45}) assertTrue(pageAt(slot).isEmpty());
    }
}
