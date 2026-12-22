package io.github.maltenn.skyblockultimate.features.world;

import io.github.maltenn.skyblockultimate.api.world.Vec3;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class TravelTimesTest {
    private final Vec3 a = new Vec3(0, 0, 0), b = new Vec3(100, 0, 0);
    private final TravelTimes times = new TravelTimes();

    @Test void defaultsAndSteps() {
        assertEquals(1.63, times.fly(a, b, true), 1e-9);
        assertEquals(.43, times.extra("hub"));
        assertEquals(.79, times.extra("castle"));
        assertEquals(1.43, times.extra("wizard_tower"));
        assertEquals(1, times.extra("unknown"));
        for (int i = 1; i <= 10; i++) {
            times.learnFly(10, a, b);
            times.learnWarp("castle", 10, a, b);
            assertEquals(.0061 * (1 + i * .1), times.rate(), 1e-9);
            assertEquals(.79 + i * .1, times.extra("castle"), 1e-9);
        }
        times.learnFly(100, a, b);
        times.learnWarp("castle", 100, a, b);
        assertEquals(.0061 * 2.02, times.rate(), 1e-9);
        assertEquals(1.84, times.extra("castle"), 1e-9);
        assertEquals(22, times.trips());
        assertEquals(times.encode(), TravelTimes.decode(times.encode()).encode());
    }

    @Test void boundsAndDamage() {
        for (int seconds : new int[]{20, 0}) {
            for (int i = 0; i < 200; i++) {
                times.learnFly(seconds, a, b);
                times.learnWarp("da", seconds, a, b);
            }
            assertEquals(.0061 * (seconds == 0 ? .5 : 3), times.rate());
            assertEquals(seconds == 0 ? 0 : 2.5, times.extra("da"));
        }
        assertEquals("fly 1.2 3;castle 0.3 8", TravelTimes.decode(
                "fly 1.2 3;da x 2;hub NaN 3;castle 0.3 8").encode());
        assertFalse(times.learnFly(3, a, new Vec3(39, 0, 0)));
    }
}
