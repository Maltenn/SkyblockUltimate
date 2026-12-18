package io.github.maltenn.skyblockultimate.features.combat;

import static io.github.maltenn.skyblockultimate.features.combat.StackClock.Change.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class StackClockTest {
    @Test
    void tracksFullIntervalsAndLearnsLosses() {
        var clock = new StackClock(10, 4);
        assertEquals(GAINED, clock.accept(7, 0));
        assertEquals(FULL, clock.accept(10, 1000));
        assertEquals(NONE, clock.accept(10, 2000));
        assertEquals(3000, clock.nextLossMillis(2000));
        assertEquals(LOST, clock.accept(9, 5000));
        assertEquals(4000, clock.millisAtMax(5500));
        assertEquals(LOST, clock.accept(8, 6000));
        assertEquals(900, clock.nextLossMillis(6100));
        assertEquals(10, clock.peak());
        assertEquals(FULL, clock.accept(10, 7000));
        assertEquals(5000, clock.millisAtMax(8000));
        assertEquals(0, clock.nextLossMillis(12000));
        assertEquals(NONE, clock.accept(10, 12000));
        assertEquals(4000, clock.nextLossMillis(12000));
        assertEquals(EMPTY, clock.accept(0, 13000));
        assertEquals(0, clock.peak());
        clock.accept(5, 14000);
        clock.accept(4, 18000);
        assertEquals(1000, clock.nextLossMillis(18000));
    }
}
