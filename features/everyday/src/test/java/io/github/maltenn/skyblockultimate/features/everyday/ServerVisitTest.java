package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;
import java.util.List;

class ServerVisitTest {
    private final ServerVisit visit = new ServerVisit();

    @Test void islandFirstNeedsFreshEvidence() {
        visit.change(0, "hub", "m1A");
        visit.sidebar(0, List.of("12/14/26 m1A"));
        assertNotNull(visit.settle(2000));
        visit.change(3000, "crystal_hollows", "m1A");
        visit.sidebar(4000, List.of("m1A"));
        assertNull(visit.settle(90000));
        visit.change(91000, "crystal_hollows", "m2A");
        visit.sidebar(91000, List.of("12/14/26 m2A"));
        assertNull(visit.settle(92999));
        assertEquals(new ServerBook.Key("crystal_hollows", "m2A"), visit.settle(93000));
        assertNull(visit.settle(94000));
    }

    @Test void idFirstThenIslandAndHubSwitch() {
        visit.change(0, "combat_3", "m1A");
        visit.sidebar(0, List.of("12/14/26 m1A"));
        visit.change(1000, "hub", "m1A");
        assertNull(visit.settle(4000));
        visit.sidebar(4100, List.of("12/14/26 m1A"));
        assertNotNull(visit.settle(4200));
        visit.change(5000, "hub", "m2A");
        visit.sidebar(5000, List.of("12/14/26 m2A"));
        assertFalse(visit.accepts(5999));
        assertTrue(visit.accepts(6000));
        assertNotNull(visit.settle(7000));
    }

    @Test void flickerAndExcluded() {
        visit.change(0, "hub", null);
        assertNull(visit.settle(5000));
        var last = new ServerBook.Entry(5000, 1000, 1, null);
        visit.change(6000, "hub", "m1A");
        visit.sidebar(6000, List.of("12/14/26 m1A"));
        assertNotNull(visit.settle(8000));
        assertTrue(ServerVisit.continues(visit.start(8000), last, 10));
        assertFalse(ServerVisit.continues(15000, last, 10));
        visit.change(9000, "garden", "m1A");
        visit.sidebar(9000, List.of("12/14/26 m1A"));
        assertNull(visit.settle(12000));
    }
}
