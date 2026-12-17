package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.time.Instant;
import java.util.OptionalLong;
import org.junit.jupiter.api.Test;

class TotemClockTest {
    private final TotemClock clock = new TotemClock();
    private final Vec3 origin = new Vec3(0, 64, 0);
    private final Instant now = Instant.EPOCH;

    private TotemScan.Seen seen(long seconds, String owner, double distance) {
        return new TotemScan.Seen(1, origin, distance, owner, OptionalLong.of(seconds));
    }

    @Test
    void repeatedReadKeepsDeadlineAndLargestDuration() {
        clock.observe(seen(90, "Me", 10), now, "me");
        assertTrue(clock.own());
        clock.observe(seen(90, "", 10), now.plusMillis(900), "me");
        assertEquals(89, clock.seconds(now.plusMillis(1200)));
        assertTrue(clock.own());
        clock.observe(seen(120, "Me", 10), now.plusSeconds(2), "Me");
        clock.observe(seen(60, "Me", 10), now.plusSeconds(3), "Me");
        assertEquals(.5f, clock.fraction(now.plusSeconds(3)));
        assertTrue(clock.expired(now.plusSeconds(63)));
        assertEquals(0, clock.seconds(now.plusSeconds(700)));
    }

    @Test
    void ownershipAndRangeUseDifferentDistances() {
        clock.observe(seen(120, "", 4), now, "Me");
        assertTrue(clock.own());
        assertTrue(clock.inRange(origin.add(16, 0, 0), 16));
        assertFalse(clock.inRange(origin.add(16, 0, .1), 16));
        clock.observe(seen(119, "Alex", 2), now, "Me");
        assertFalse(clock.own());
        var distant = new TotemClock();
        distant.observe(seen(120, "", 5), now, "Me");
        assertFalse(distant.own());
        var almostOver = new TotemClock(120);
        almostOver.observe(seen(10, "", 2), now, "Me");
        assertFalse(almostOver.own());
    }
}
