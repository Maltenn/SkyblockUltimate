package io.github.maltenn.skyblockultimate.features.fishing;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.NameTag;
import io.github.maltenn.skyblockultimate.api.world.Vec3;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class PuddleRideTest {
    private final PuddleRide rides = new PuddleRide();
    private final List<PuddleRide.Warning> alerts = new ArrayList<>();
    private final NameTag hop = new NameTag(1, "RIBBIT", new Vec3(0, 70, 0));
    private final NameTag wait = new NameTag(1, "COME AND GET ME!", hop.position());

    private void read(long now, NameTag... tags) {
        rides.read(List.of(tags), now, alerts::add);
    }

    private void jumps(int count) {
        for (int i = 1; i <= count; i++) {
            read(i * 5000, hop);
            read(i * 5000 + 3000, new NameTag(2, hop.text(), hop.position()));
            assertTrue(alerts.isEmpty());
            read(i * 5000 + 4000, wait);
        }
    }

    @Test
    void fifthLandingWinsOnce() {
        rides.caught(0);
        jumps(5);
        rides.hooked(31_000, alerts::add);
        rides.tick(40_000, 40, alerts::add);
        assertEquals(5, rides.hops());
        assertEquals(List.of(new PuddleRide.Warning(29, "landing")), alerts);
    }

    @Test
    void timerAfterFour() {
        rides.caught(0);
        jumps(4);
        assertEquals(4, rides.hops());
        rides.tick(40_000, 40, alerts::add);
        read(40_500, hop);
        read(41_000, wait);
        assertEquals(List.of(new PuddleRide.Warning(40, "timer")), alerts);
    }

    @Test
    void repeatedHopWithinTwoSecondsIsIgnored() {
        rides.caught(0);
        read(0, hop);
        read(100, wait);
        read(1999, hop);
        assertEquals(1, rides.hops());
        read(1999, wait);
        read(2000, hop);
        assertEquals(2, rides.hops());
    }

    @Test
    void lastHookAndPerfect() {
        rides.caught(0);
        rides.hooked(10_000, alerts::add);
        rides.perfect();
        rides.caught(12_000);
        rides.perfect();
        rides.tick(55_000, 40, alerts::add);
        assertEquals(List.of(new PuddleRide.Warning(10, "landing")), alerts);
        assertFalse(rides.running());
    }

    @Test
    void distantTagsDisableCounting() {
        rides.caught(0);
        read(100, hop, new NameTag(2, wait.text(), hop.position().add(6.1, 0, 0)));
        jumps(5);
        assertEquals(0, rides.hops());
        rides.tick(40_000, 40, alerts::add);
        assertEquals(List.of(new PuddleRide.Warning(40, "timer")), alerts);
    }

    @Test
    void concurrentRidesUseSeparateTimers() {
        rides.caught(0);
        rides.caught(5000);
        jumps(5);
        assertEquals(0, rides.hops());
        rides.tick(40_000, 40, alerts::add);
        rides.tick(45_000, 40, alerts::add);
        assertEquals(2, alerts.size());
        rides.tick(60_000, 40, alerts::add);
        assertEquals(55, rides.seconds(60_000));
        rides.tick(65_000, 40, alerts::add);
        assertFalse(rides.running());
    }
}
