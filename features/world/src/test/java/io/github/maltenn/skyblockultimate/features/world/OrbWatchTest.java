package io.github.maltenn.skyblockultimate.features.world;

import static org.junit.jupiter.api.Assertions.*;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;

class OrbWatchTest {
    private final OrbWatch watch = new OrbWatch();
    private static final Vec3 FEET = new Vec3(0, 64, 0);

    private void send(double x, long start, int duration, int rate) {
        for (int i = 0; i * 1000 / rate < duration; i++) {
            watch.packet(FEET.add(x, 0, 0), FEET, false, start + i * 1000 / rate);
        }
    }

    private int active(long now) { return watch.candidates(now, FEET, 48).size(); }

    @Test
    void rateAndAge() {
        send(2, 0, 500, 75);
        assertEquals(0, active(499));
        assertEquals(1, active(500));
        for (int rate : new int[]{40, 150}) {
            watch.clear();
            for (int i = 0; i < 30; i++) {
                send(2, i * 100, 100, rate);
                assertEquals(0, active(i * 100 + 100));
            }
        }
    }

    @Test
    void motionAndMean() {
        for (int i = 0; i < 10; i++) send(i, i * 100, 100, 80);
        assertEquals(1, watch.size());
        assertEquals(FEET.add(8.5, 1, 0), watch.candidates(1000, FEET, 32).getFirst().center());
    }

    @Test
    void dipAndClosePair() {
        send(0, 0, 500, 75);
        send(5, 0, 500, 75);
        assertEquals(2, active(500));
        send(1, 500, 1000, 35);
        send(3, 500, 1000, 110);
        assertEquals(2, active(1500));
        assertEquals(2, watch.size());
    }

    @Test
    void silenceThenResumeThenExpiry() {
        send(2, 0, 1000, 75);
        assertEquals(1, active(1000));
        assertEquals(1, active(986 + 299));
        assertEquals(0, active(986 + 300));
        send(2, 1300, 1, 75);
        assertEquals(1, active(1300));
        assertEquals(0, active(3300));
        assertEquals(0, watch.size());
    }

    @Test
    void nearestPickupAndLatePackets() {
        send(5, 0, 500, 75);
        send(1, 0, 500, 75);
        assertEquals(2, active(500));
        watch.picked(FEET.add(20, 0, 0), 500);
        assertEquals(2, active(500));
        watch.picked(FEET, 500);
        assertEquals(5, watch.candidates(500, FEET, 32).getFirst().center().x());
        send(1, 500, 500, 75);
        assertEquals(1, watch.size());
        send(1, 1000, 1, 75);
        assertEquals(2, watch.size());
    }

    @Test
    void vanillaRange() {
        send(33, 0, 500, 75);
        assertEquals(0, watch.size());
        for (int i = 0; i < 500; i += 13) watch.packet(FEET.add(33, 0, 0), FEET, true, i);
        assertEquals(1, active(500));
    }

    @Test
    void oldestCandidateEvictedBeforeConfirmed() {
        send(0, 0, 500, 75);
        assertEquals(1, active(500));
        for (int i = 1; i <= 32; i++) watch.packet(FEET.add(5 * i, 0, 0), FEET, true, 500);
        assertEquals(32, watch.size());
        assertEquals(1, active(500));
        send(5, 600, 400, 80);
        assertEquals(0, active(1000));
    }
}
