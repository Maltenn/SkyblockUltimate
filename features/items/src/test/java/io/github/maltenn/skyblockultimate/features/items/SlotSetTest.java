package io.github.maltenn.skyblockultimate.features.items;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SlotSetTest {
    @Test
    void tolerantSortedSet() {
        var slots = SlotSet.parse("35, 9  2,9, junk -1 36 64 9999999999999,0");
        assertEquals("0,2,9,35", slots.format());
        assertEquals(4, slots.size());
        assertFalse(slots.contains(64));
        assertTrue(slots.toggle(1));
        assertFalse(slots.toggle(35));
        assertEquals("0,1,2,9", slots.format());
        assertEquals(4, slots.size());
    }
}
