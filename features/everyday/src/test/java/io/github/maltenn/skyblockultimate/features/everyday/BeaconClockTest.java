package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;
import org.junit.jupiter.api.Test;

class BeaconClockTest {
    private final BeaconClock clock = new BeaconClock();

    @Test
    void thresholdsAndOff() {
        assertFalse(clock.known());
        clock.read(new BeaconPatterns.Reading(21601L, false, "Magic Find", 3), 1000);
        assertEquals("active", clock.state(1999));
        assertEquals(21600, clock.secondsLeft(2000));
        assertEquals("low", clock.state(2000));
        assertEquals("low", clock.state(clock.endsAt - 1));
        assertEquals("empty", clock.state(clock.endsAt));
        clock.lowSeconds = 0;
        assertEquals("active", clock.state(2000));
        clock.read(new BeaconPatterns.Reading(null, true, null, null), 3000);
        assertTrue(clock.known());
        assertEquals(0, clock.endsAt);
        assertEquals("empty", clock.state(3000));
        assertEquals("Magic Find", clock.stat);
        assertEquals(3, clock.tier);
    }

    @Test
    void deadlineToleranceAndPersistence() {
        var reading = new BeaconPatterns.Reading(100L, false, "+2, Strength", 2);
        clock.read(reading, 100000);
        clock.warnedFor = clock.endsAt;
        clock.expiredFor = clock.endsAt;
        clock.read(reading, 190000);
        BeaconClock copy = BeaconClock.load(clock.save());
        assertEquals(clock.save(), copy.save());
        assertEquals(copy.endsAt, copy.warnedFor);
        assertEquals(copy.endsAt, copy.expiredFor);
        copy.read(reading, 281000);
        assertNull(copy.warnedFor);
        assertNull(copy.expiredFor);
        clock.read(new BeaconPatterns.Reading(null, true, null, null), 300000);
        assertEquals(0L, BeaconClock.load(clock.save()).expiredFor);
    }

    @Test
    void invalidStorage() {
        for (String label : new String[]{"", "oops", "1,0,,,-1,", "1,0,,,6,", "-1,0,,,,", "0,-1,,,,",
                "10,1,-1,,,", "10,1,,7,,", "10,11,,,,", "10,1,,,x,"}) {
            assertFalse(BeaconClock.load(label).known(), label);
        }
    }
}
