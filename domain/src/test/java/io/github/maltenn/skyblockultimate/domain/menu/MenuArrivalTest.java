package io.github.maltenn.skyblockultimate.domain.menu;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MenuArrivalTest {
    private final MenuArrival arrival = new MenuArrival();

    @Test
    void waitsForTheOtherHalf() {
        // Recorded 2026-12-14: "Your Skills" had 7 of 54 slots at the first look and all of them one tick later.
        arrival.opened(4, 54);
        for (int slot = 0; slot < 7; slot++) arrival.slot(4, slot);
        assertFalse(arrival.whole(7));
        assertTrue(arrival.whole(54));
    }

    @Test
    void aSlotOfTheOwnInventoryEndsAMenuWithGaps() {
        arrival.opened(5, 45);
        arrival.slot(5, 44);
        arrival.slot(0, 45);
        assertFalse(arrival.whole(20), "the slot of another container says nothing");
        arrival.slot(5, 45);
        assertTrue(arrival.whole(20));
    }

    @Test
    void allContentsAtOnceEndIt() {
        arrival.opened(6, 27);
        assertFalse(arrival.whole(0));
        arrival.contents(5);
        assertFalse(arrival.whole(0));
        arrival.contents(6);
        assertTrue(arrival.whole(0), "an empty chest");
        arrival.opened(7, 27);
        assertFalse(arrival.whole(0));
    }

    @Test
    void packetsBeforeTheScreenIsSeenCount() {
        arrival.opened(1, 54);
        arrival.contents(2);
        arrival.slot(0, 40);
        arrival.opened(2, 54);
        assertTrue(arrival.whole(20));
        arrival.slot(3, 53);
        arrival.opened(3, 54);
        assertFalse(arrival.whole(20));
        arrival.contents(4);
        arrival.opened(5, 54);
        assertFalse(arrival.whole(20), "another menu's packets");
    }

    @Test
    void neverWaitsLong() {
        arrival.opened(8, 54);
        for (int look = 0; look < 10; look++) assertFalse(arrival.whole(0));
        for (int look = 0; look < MenuArrival.PATIENCE; look++) assertFalse(arrival.whole(30));
        assertTrue(arrival.whole(30));
    }
}
