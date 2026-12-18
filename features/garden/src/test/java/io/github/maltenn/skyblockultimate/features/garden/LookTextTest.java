package io.github.maltenn.skyblockultimate.features.garden;

import static io.github.maltenn.skyblockultimate.features.garden.LookText.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class LookTextTest {
    @Test
    void rounding() {
        assertEquals("-180.00", angle(179.996f, 2, true));
        assertEquals("-180.00", angle(-180, 2, true));
        assertEquals("0.00", angle(-0.004f, 2, true));
        assertEquals("46", angle(45.5f, 0, true));
        assertEquals("-46", angle(-45.5f, 0, true));
        assertEquals("0.1000", angle(0.1f, 4, true));
        assertEquals("0.1000", angle(0.1f, 7, true));
        assertEquals("1", angle(1.2f, -1, true));
        assertEquals("90.00", angle(90, 2, false));
        assertEquals("-90.00", angle(-90, 2, false));
        assertEquals("180.00", angle(179.996f, 2, false));
    }

    @Test
    void compass() {
        assertEquals("south", facing(0));
        assertEquals("west", facing(90));
        assertEquals("east", facing(-90));
        assertEquals("north", facing(-180));
        assertEquals("north", facing(179));
        assertEquals("south", facing(44));
        assertEquals("west", facing(46));
        assertEquals("west", facing(45));
        assertEquals(3f, axisOffset(3));
        assertEquals(-2f, axisOffset(88));
        assertEquals(44.5f, axisOffset(-135.5f));
    }

    @Test
    void location() {
        assertTrue(place("garden", false));
        assertFalse(place("hub", false));
        assertTrue(place("hub", true));
    }
}
