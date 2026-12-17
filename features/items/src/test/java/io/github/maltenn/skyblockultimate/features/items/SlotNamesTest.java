package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

class SlotNamesTest {
    @Test
    void oneBasedWithinEachArea() {
        assertEquals("hotbar slot 1", SlotNames.describe(0));
        assertEquals("hotbar slot 9", SlotNames.describe(8));
        assertEquals("inventory slot 1", SlotNames.describe(9));
        assertEquals("inventory slot 27", SlotNames.describe(35));
    }
}
