package io.github.maltenn.skyblockultimate.features.everyday;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class BeachBallFlightTest {
    private static final double FLOOR = 70, TOUCH = 71.2, UP = 0.8, PULL = 0.04;
    /** Ticks from one touch to the next. */
    private static final double FLIGHT = 2 * UP / PULL;

    /** A ball that is hit straight on at every touch and drifts by 0.1 a tick along x. */
    private static Vec3 ball(double tick) {
        double t = tick % FLIGHT;
        return new Vec3(0.1 * tick, TOUCH + UP * t - PULL / 2 * t * t, 5);
    }

    private static BeachBallFlight fly(double until) {
        var flight = new BeachBallFlight();
        for (int tick = 0; tick <= until; tick += 4) flight.read(tick, ball(tick), FLOOR);
        return flight;
    }

    @Test
    void countsEachTouchOnce() {
        assertEquals(0, fly(36).bounces());
        assertEquals(1, fly(48).bounces());
        assertEquals(1, fly(76).bounces());
        assertEquals(12, fly(12 * FLIGHT + 8).bounces());
    }

    @Test
    void knowsTheSpotEarlyInTheFirstFlight() {
        assertTrue(fly(4).landing(FLOOR).isEmpty());
        for (int tick = 12; tick <= 36; tick += 4) {
            var spot = fly(tick).landing(FLOOR).orElseThrow();
            assertEquals(4, spot.x(), 0.15, "tick " + tick);
            assertEquals(5, spot.z(), 1e-6);
            assertEquals(FLOOR, spot.y());
        }
    }

    @Test
    void theBounceBeforeMakesTheNextGuessEarlier() {
        // Two reads into the second flight.
        var spot = fly(48).landing(FLOOR);
        for (int tick = 48; spot.isEmpty() && tick <= 52; tick += 4) spot = fly(tick).landing(FLOOR);
        assertEquals(8, spot.orElseThrow().x(), 0.2);
    }

    @Test
    void unevenReadsStillLandCloseBy() {
        var flight = new BeachBallFlight();
        for (int tick = 0; tick <= 28; tick += 4) {
            flight.read(tick, ball(tick).add(tick % 8 == 0 ? .04 : -.04, tick % 8 == 0 ? -.04 : .04, 0), FLOOR);
        }
        assertEquals(4, flight.landing(FLOOR).orElseThrow().x(), 0.4);
    }

    @Test
    void aStillBallIsNoFlight() {
        var flight = new BeachBallFlight();
        for (int tick = 0; tick < 200; tick += 4) {
            flight.read(tick, new Vec3(0, 71 + (tick % 8 == 0 ? .1 : 0), 0), FLOOR);
        }
        assertEquals(0, flight.bounces());
        flight = new BeachBallFlight();
        for (int tick = 0; tick < 40; tick += 4) flight.read(tick, new Vec3(0, 71, 0), FLOOR);
        assertTrue(flight.landing(FLOOR).isEmpty());
    }

    @Test
    void aReadTwiceCountsOnce() {
        var flight = fly(8);
        flight.read(8, new Vec3(50, 50, 50), FLOOR);
        assertEquals(ball(8), flight.last());
    }
}
