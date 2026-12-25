package io.github.maltenn.skyblockultimate.features.garden;

import static org.junit.jupiter.api.Assertions.*;

import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class PestClockTest {
    private static final OptionalLong NOT_YET = OptionalLong.empty();
    private final PestClock clock = new PestClock();

    @Test void countsBetweenLateReadings() {
        clock.read("1m 58s", 0);
        assertEquals(118, clock.left(0).orElseThrow());
        clock.read("1m 58s", 4_000); // the same text a little later is lag, not more time
        assertEquals(114, clock.left(4_000).orElseThrow());
        clock.read("1m 48s", 6_000); // earlier than counted
        assertEquals(108, clock.left(6_000).orElseThrow());
        assertEquals(NOT_YET, clock.warn(10, 100_000));
        assertEquals(10, clock.warn(10, 104_000).orElseThrow());
        assertEquals(NOT_YET, clock.warn(10, 105_000));
        clock.read("READY", 115_000);
        assertEquals(NOT_YET, clock.warn(10, 115_000), "one per spawn");
    }

    @Test void wholeMinutesNeverWarnEarly() {
        clock.read("1m", 0); // rounded down: up to 1m 59s
        assertEquals(NOT_YET, clock.left(0));
        assertEquals(NOT_YET, clock.warn(60, 59_000));
        clock.read("58s", 61_000);
        assertEquals(58, clock.left(61_000).orElseThrow());
        clock.read("1m", 62_000); // a late minute reading does not blur what is known
        assertEquals(57, clock.left(62_000).orElseThrow());
    }

    @Test void changingGearIsNotANewSpawn() {
        clock.read("12s", 0);
        assertEquals(10, clock.warn(10, 2_000).orElseThrow());
        clock.read("READY", 3_000);
        clock.read("2m 40s", 8_000);
        assertEquals(NOT_YET, clock.warn(10, 160_000), "swapped back before the spawn");
        clock.spawned();
        clock.read("4m 59s", 170_000);
        assertEquals(9, clock.warn(10, 460_000).orElseThrow());
    }

    @Test void aMissedSpawnWarnsAgainAfterAMinute() {
        clock.read("5s", 0);
        assertTrue(clock.warn(10, 0).isPresent());
        clock.read("4m 30s", 70_000);
        assertTrue(clock.warn(10, 335_000).isPresent());
    }

    @Test void maxPestsAndReadyOnArrivalAreQuiet() {
        clock.read("30s", 0);
        clock.read("MAX PESTS", 5_000);
        assertEquals(NOT_YET, clock.left(5_000));
        clock.read("READY", 40_000);
        assertEquals(0, clock.left(40_000).orElseThrow());
        assertEquals(NOT_YET, clock.warn(10, 40_000));
        clock.read("30s", 50_000);
        clock.unknown(); // warp
        clock.read("READY", 90_000);
        clock.arrived(90_000);
        assertEquals(NOT_YET, clock.warn(10, 90_000));
        clock.read("something new", 91_000);
        assertEquals(NOT_YET, clock.left(91_000));
    }
}
