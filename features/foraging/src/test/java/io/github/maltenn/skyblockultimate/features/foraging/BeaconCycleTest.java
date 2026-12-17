package io.github.maltenn.skyblockultimate.features.foraging;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class BeaconCycleTest {
    @Test
    void wrapsBothWaysAndBreaksTiesForward() {
        var c = new BeaconCycle();
        assertEquals(1, c.steps("Red", "White"));
        assertEquals(-1, c.steps("White", "Red"));
        assertEquals(-2, c.steps("Magenta", "White"));
        assertEquals(2, BeaconCycle.distance(3, 1, 4));
        assertEquals(1, BeaconCycle.speed(5, 1));
        assertEquals(-2, BeaconCycle.speed(1, 4));
        assertEquals(-1, BeaconCycle.pitch("Low", "High"));
        assertEquals(1, BeaconCycle.pitch("High", "Low"));
    }

    @Test
    void learnsAdjacentPairsAndPersistsEvidence() {
        var c = new BeaconCycle();
        c.observe("White", "Magenta");
        assertEquals(1, c.steps("White", "Magenta"));
        assertTrue(c.learning());
        var copy = new BeaconCycle();
        copy.restore(c.saved());
        copy.restore("bad");
        assertEquals(c.saved(), copy.saved());
        String last = "Magenta";
        for (String next : "Orange,Light Blue,Yellow,Lime,Pink,Cyan,Purple,Blue,Brown,Green,Red,White".split(",")) {
            copy.observe(last, next);
            last = next;
        }
        assertFalse(copy.learning());
    }
}
